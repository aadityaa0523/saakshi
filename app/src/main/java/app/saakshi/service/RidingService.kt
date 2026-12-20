package app.saakshi.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.saakshi.MainActivity
import app.saakshi.SaakshiApp
import app.saakshi.core.CrashSample
import app.saakshi.core.RideFix
import app.saakshi.core.RescueState
import android.os.SystemClock
import android.os.Handler
import android.os.Looper
import app.saakshi.sensing.LocationAdapter
import app.saakshi.sensing.SensorAdapter
import app.saakshi.ui.permissions.PermissionHelper

/**
 * Foreground location service active only while riding.
 * Keeps camera and AI models OFF while riding; runs accelerometer, gyroscope, and 1 Hz GPS.
 */
class RidingService : Service() {

    private var sensorAdapter: SensorAdapter? = null
    private var locationAdapter: LocationAdapter? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private var fix: RideFix? = null
    private val controller get() = (application as SaakshiApp).rescueController
    private val handler = Handler(Looper.getMainLooper())
    private var lastReading = 0L
    private val watchdog = object : Runnable {
        override fun run() {
            val now = SystemClock.elapsedRealtime()
            val current = fix
            if (now - lastReading !in 0L..1_500L || current?.reliableSpeed(now) == null) {
                controller.signalLost(positionLost = current?.hasPosition(now) != true)
            }
            handler.postDelayed(this, 1_000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action != ACTION_START) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (sensorAdapter != null) return START_NOT_STICKY

        runCatching {
            check(PermissionHelper.inspect(this).coreRideReady)
            startForeground(NOTIFICATION_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        }.onFailure {
            controller.rideFailed("Monitoring could not start. Check precise location and notifications.")
            stopSelf()
            return START_NOT_STICKY
        }

        acquireWakeLock()
        startSensing()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(watchdog)
        sensorAdapter?.stop()
        locationAdapter?.stop()
        sensorAdapter = null
        locationAdapter = null
        releaseWakeLock()
        if (controller.snapshot.value.state != RescueState.IDLE) {
            controller.rideFailed("Monitoring stopped. Start a new ride when safe.")
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startSensing() {
        if (sensorAdapter != null) return
        sensorAdapter = SensorAdapter(applicationContext) { reading ->
            val now = SystemClock.elapsedRealtime()
            if (now - reading.elapsedMs !in 0L..1_500L) {
                if (controller.snapshot.value.speedAvailable) {
                    controller.signalLost(positionLost = fix?.hasPosition(now) != true)
                }
                return@SensorAdapter
            }
            lastReading = reading.elapsedMs
            val current = fix ?: return@SensorAdapter
            // Ignore events queued before this fix rather than pairing them with a future speed.
            if (reading.elapsedMs < current.elapsedMs) return@SensorAdapter
            val speed = current.reliableSpeed(now)
            if (speed == null) {
                if (controller.snapshot.value.speedAvailable) {
                    controller.signalLost(positionLost = !current.hasPosition(now))
                }
                return@SensorAdapter
            }
            controller.onCrashSample(
                CrashSample(
                    // The record needs epoch time. Only differences use the elapsed clock.
                    timestampMs = reading.timestampMs,
                    accelMagnitudeG = reading.accelG,
                    gyroMagnitudeRadS = reading.gyroRadS,
                    speedMps = speed,
                    pressureHpa = reading.pressureHpa,
                    speedAgeMs = reading.elapsedMs - current.elapsedMs,
                ),
                current.lat, current.lon,
            )
        }
        if (sensorAdapter?.start() != true) {
            controller.rideFailed("No working accelerometer. Automatic detection is unavailable.")
            stopSelf()
            return
        }
        controller.startRide()
        locationAdapter = LocationAdapter(applicationContext) { sample ->
            if (sample.elapsedMs <= (fix?.elapsedMs ?: -1L)) return@LocationAdapter
            val now = SystemClock.elapsedRealtime()
            if (sample.elapsedMs > now) return@LocationAdapter
            fix = sample
            val speed = sample.reliableSpeed(now)
            val motionFresh = lastReading > 0 && now - lastReading in 0L..1_500L
            if (sample.hasPosition(now)) {
                controller.updateLocation(sample.lat, sample.lon, if (motionFresh && speed != null) speed else Double.NaN)
            } else controller.signalLost()
        }
        handler.postDelayed(watchdog, 1_000)
        locationAdapter?.start {
            controller.rideFailed("Could not connect to location services. Check GPS and start a new ride.")
            stopSelf()
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        runCatching {
            val pm = getSystemService(PowerManager::class.java)
            wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Saakshi::RidingWakeLock")
                ?.apply { acquire(MAX_WAKE_LOCK_MS) }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Saakshi Riding Monitor",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Persistent notification while Saakshi monitors ride sensors"
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("Saakshi is watching your ride")
            .setContentText("Open to check GPS and monitoring status")
            .setOngoing(true)
            .setContentIntent(pending)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "saakshi_riding_channel"
        private const val NOTIFICATION_ID = 1001
        private const val MAX_WAKE_LOCK_MS = 4 * 60 * 60 * 1000L
        const val ACTION_START = "app.saakshi.action.START_RIDE"
        const val ACTION_STOP = "app.saakshi.action.STOP_RIDE"

        fun start(context: Context) {
            val intent = Intent(context, RidingService::class.java).apply { action = ACTION_START }
            runCatching { ContextCompat.startForegroundService(context, intent) }.onFailure {
                (context.applicationContext as SaakshiApp).rescueController.rideFailed(
                    "Android blocked monitoring. Open the app and check ride access."
                )
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, RidingService::class.java).apply { action = ACTION_STOP }
            runCatching { context.stopService(intent) }
        }
    }
}
