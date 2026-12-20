package app.saakshi.core

/** Android sensor timestamps and location ages share elapsed realtime, independent of wall clock changes. */
data class RideFix(
    val elapsedMs: Long,
    val lat: Double,
    val lon: Double,
    val speedMps: Double?,
    val accuracyMeters: Float?,
    val speedAccuracyMps: Float? = null,
) {
    fun hasPosition(now: Long): Boolean =
        elapsedMs >= 0 && now - elapsedMs in 0..3_000 &&
            lat in -90.0..90.0 && lon in -180.0..180.0 &&
            accuracyMeters != null && accuracyMeters in 0f..50f

    fun reliableSpeed(now: Long): Double? =
        speedMps?.takeIf {
            hasPosition(now) && it in 0.0..100.0 &&
                speedAccuracyMps != null && speedAccuracyMps in 0f..2f
        }
}
