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

    private var lastGyro = DoubleArray(3)
    private var lastPressureHpa: Double? = null
    private var started = false

    val hasBarometer: Boolean
        get() = barometer != null

    fun start() {
        if (started || sensorManager == null) return
        started = true
        runCatching {
            accelerometer?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }
            gyroscope?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }
            barometer?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
            }
        }
    }

    fun stop() {
        if (!started || sensorManager == null) return
        started = false
        runCatching { sensorManager.unregisterListener(this) }
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> {
                lastGyro[0] = event.values[0].toDouble()
                lastGyro[1] = event.values[1].toDouble()
                lastGyro[2] = event.values[2].toDouble()
            }
            Sensor.TYPE_PRESSURE -> {
                lastPressureHpa = event.values[0].toDouble()
            }
            Sensor.TYPE_ACCELEROMETER -> {
                val ax = event.values[0].toDouble()
                val ay = event.values[1].toDouble()
                val az = event.values[2].toDouble()
                val gx = lastGyro[0]
                val gy = lastGyro[1]
                val gz = lastGyro[2]
                val reading = RawMotionReading(
                    timestampMs = System.currentTimeMillis(),
                    ax = ax,
                    ay = ay,
                    az = az,
                    gx = gx,
                    gy = gy,
                    gz = gz,
                    accelG = CrashDetector.accelMps2ToG(ax, ay, az),
                    gyroRadS = sqrt(gx * gx + gy * gy + gz * gz),
                    pressureHpa = lastPressureHpa,
                )
                onReading(reading)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
