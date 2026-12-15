package app.saakshi.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.saakshi.MainActivity
import app.saakshi.SaakshiApp
import app.saakshi.core.CrashSample
import app.saakshi.demo.TraceRecorder
import app.saakshi.sensing.LocationAdapter
import app.saakshi.sensing.SensorAdapter

/**
 * Foreground location service active only while riding.
 * Keeps camera and AI models OFF while riding; runs accelerometer, gyroscope, and 1 Hz GPS.
 */
class RidingService : Service() {

    private var sensorAdapter: SensorAdapter? = null
    private var locationAdapter: LocationAdapter? = null
    private var wakeLock: PowerManager.WakeLock? = null

    @Volatile
    private var latestLat: Double? = null

    @Volatile
    private var latestLon: Double? = null

    @Volatile
    private var latestSpeedMps: Double = 0.0

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.onFailure {
            stopSelf()
            return START_NOT_STICKY
        }

        acquireWakeLock()
        startSensing()
        return START_STICKY
    }

    override fun onDestroy() {
        sensorAdapter?.stop()
        locationAdapter?.stop()
        sensorAdapter = null
        locationAdapter = null
        releaseWakeLock()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startSensing() {
        val app = application as SaakshiApp
        app.rescueController.startRide()

        if (locationAdapter == null) {
            locationAdapter = LocationAdapter(applicationContext) { sample ->
                latestLat = sample.lat
                latestLon = sample.lon
                latestSpeedMps = sample.speedMps
                app.rescueController.updateLocation(sample.lat, sample.lon, sample.speedMps)
            }.also { it.start() }
        }

        if (sensorAdapter == null) {
            sensorAdapter = SensorAdapter(applicationContext) { reading ->
                TraceRecorder.recordIfActive(
                    timestampMs = reading.timestampMs,
                    ax = reading.ax,
                    ay = reading.ay,
                    az = reading.az,
                    gx = reading.gx,
                    gy = reading.gy,
                    gz = reading.gz,
                    speedMps = latestSpeedMps,
                    pressureHpa = reading.pressureHpa,
                )
                app.rescueController.onCrashSample(
                    sample = CrashSample(
                        timestampMs = reading.timestampMs,
                        accelMagnitudeG = reading.accelG,
                        gyroMagnitudeRadS = reading.gyroRadS,
                        speedMps = latestSpeedMps,
                        pressureHpa = reading.pressureHpa,
                    ),
                    lat = latestLat,
                    lon = latestLon,
                )
            }.also { it.start() }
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
            .setContentText("Accelerometer, gyroscope & GPS active")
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
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, RidingService::class.java).apply { action = ACTION_STOP }
            runCatching { context.stopService(intent) }
        }
    }
}
