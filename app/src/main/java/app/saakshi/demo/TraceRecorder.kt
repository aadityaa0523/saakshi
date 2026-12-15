package app.saakshi.demo

import android.content.Context
import java.io.BufferedWriter
import java.io.File
import java.io.FileWriter
import java.util.Locale

/**
 * Records live accelerometer, gyroscope, barometer, and GPS speed samples to a local CSV file
 * for building additional real-world test traces.
 */
object TraceRecorder {
    private val lock = Any()
    private var writer: BufferedWriter? = null
    private var activeFile: File? = null
    private var lastSampleWrittenMs: Long = 0L

    val isRecording: Boolean
        get() = synchronized(lock) { writer != null }

    val currentFileName: String?
        get() = synchronized(lock) { activeFile?.name }

    fun start(context: Context): File? = synchronized(lock) {
        stop()
        val dir = File(context.filesDir, "traces").apply { mkdirs() }
        val file = File(dir, "trace_${System.currentTimeMillis()}.csv")
        return runCatching {
            val bw = BufferedWriter(FileWriter(file))
            bw.write("timestamp_ms,ax,ay,az,gx,gy,gz,speed_mps,pressure_hpa\n")
            bw.flush()
            writer = bw
            activeFile = file
            lastSampleWrittenMs = 0L
            file
        }.getOrNull()
    }

    fun recordIfActive(
        timestampMs: Long,
        ax: Double,
        ay: Double,
        az: Double,
        gx: Double,
        gy: Double,
        gz: Double,
        speedMps: Double,
        pressureHpa: Double?,
    ) {
        synchronized(lock) {
            val bw = writer ?: return
            // Cap disk writes at ~20 Hz so recordings stay compact while preserving peaks.
            if (timestampMs - lastSampleWrittenMs < 50L) return
            lastSampleWrittenMs = timestampMs
            runCatching {
                val p = pressureHpa?.let { String.format(Locale.US, "%.2f", it) } ?: ""
                bw.write(
                    String.format(
                        Locale.US,
                        "%d,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.2f,%s\n",
                        timestampMs,
                        ax,
                        ay,
                        az,
                        gx,
                        gy,
                        gz,
                        speedMps,
                        p,
                    ),
                )
            }
        }
    }

    fun stop(): File? = synchronized(lock) {
        val file = activeFile
        runCatching {
            writer?.flush()
            writer?.close()
        }
        writer = null
        activeFile = null
        return file
    }
}
