package app.saakshi.sensing

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import app.saakshi.core.CrashDetector
import kotlin.math.sqrt

data class RawMotionReading(
    val timestampMs: Long,
    val elapsedMs: Long,
    val ax: Double,
    val ay: Double,
    val az: Double,
    val gx: Double,
    val gy: Double,
    val gz: Double,
    val accelG: Double,
    val gyroRadS: Double,
    val pressureHpa: Double?,
)

/**
 * Samples accelerometer and gyroscope at SENSOR_DELAY_GAME, plus barometer if present.
 * Heavy work (camera, ML models) stays OFF during riding.
 */
class SensorAdapter(
    context: Context,
    private val onReading: (RawMotionReading) -> Unit,
) : SensorEventListener {

    private val sensorManager = context.getSystemService(SensorManager::class.java)
    private val accelerometer: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gyroscope: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val barometer: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_PRESSURE)

    private val bootWallMs = System.currentTimeMillis() - android.os.SystemClock.elapsedRealtime()
    private val lastGyro = DoubleArray(3)
    private var gyroNs = -1L
    private var pressureNs = -1L
    private var lastPressureHpa: Double? = null
    private var started = false

    val hasBarometer: Boolean
        get() = barometer != null

    fun start(): Boolean {
        if (started) return true
        if (sensorManager == null || accelerometer == null) return false
        started = runCatching {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME)
        }.getOrDefault(false)
        if (!started) return false
        runCatching {
            gyroscope?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }
            barometer?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
            }
        }
        return true
    }

    fun stop() {
        if (!started || sensorManager == null) return
        started = false
        runCatching { sensorManager.unregisterListener(this) }
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (!started) return
        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> {
                if (event.timestamp <= gyroNs) return
                gyroNs = event.timestamp
                lastGyro[0] = event.values[0].toDouble()
                lastGyro[1] = event.values[1].toDouble()
                lastGyro[2] = event.values[2].toDouble()
            }
            Sensor.TYPE_PRESSURE -> {
                if (event.timestamp <= pressureNs) return
                pressureNs = event.timestamp
                lastPressureHpa = event.values[0].toDouble()
            }
            Sensor.TYPE_ACCELEROMETER -> {
                val ax = event.values[0].toDouble()
                val ay = event.values[1].toDouble()
                val az = event.values[2].toDouble()
                // Gyroscope is supplementary. Never reuse old rotation or a future sample.
                val fresh = gyroNs >= 0 && event.timestamp - gyroNs in 0..250_000_000L
                val gx = if (fresh) lastGyro[0] else 0.0
                val gy = if (fresh) lastGyro[1] else 0.0
                val gz = if (fresh) lastGyro[2] else 0.0
                val reading = RawMotionReading(
                    timestampMs = bootWallMs + event.timestamp / 1_000_000L,
                    elapsedMs = event.timestamp / 1_000_000L,
                    ax = ax,
                    ay = ay,
                    az = az,
                    gx = gx,
                    gy = gy,
                    gz = gz,
                    accelG = CrashDetector.accelMps2ToG(ax, ay, az),
                    gyroRadS = sqrt(gx * gx + gy * gy + gz * gz),
                    pressureHpa = lastPressureHpa?.takeIf { event.timestamp - pressureNs in 0..2_000_000_000L },
                )
                onReading(reading)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
