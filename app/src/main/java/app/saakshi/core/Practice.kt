package app.saakshi.core

/** Reproducible counterfactuals on the same motion trace, with no reference to Android services. */
enum class Practice(val label: String, val explanation: String) {
    IMPACT("Possible crash", "Riding speed, an impact, a rapid stop and 10 seconds of stillness."),
    POTHOLE("Pothole", "A sharp impact while the rider keeps moving."),
    DROP("Dropped phone", "The phone hits the ground at walking speed."),
    BRAKE("Hard braking", "The rider stops abruptly without an impact."),
    LOSS("GPS lost", "Speed becomes unavailable. Missing speed cannot confirm a stop."),
    MOVEMENT("Rider moves again", "Movement resumes before the stillness check completes.");

    fun samples(trace: List<CrashSample>): List<CrashSample> {
        val impact = trace.firstOrNull { it.accelMagnitudeG > CrashDetector.DEFAULT_IMPACT_THRESHOLD_G }
            ?.timestampMs ?: return emptyList()
        return trace.map { sample ->
            when (this) {
                IMPACT -> sample
                POTHOLE -> sample.copy(speedMps = 8.2)
                DROP -> sample.copy(speedMps = sample.speedMps.coerceAtMost(1.2))
                BRAKE -> sample.copy(accelMagnitudeG = sample.accelMagnitudeG.coerceIn(0.9, 1.7))
                LOSS -> if (sample.timestampMs > impact) sample.copy(speedMps = Double.NaN) else sample
                MOVEMENT -> if (sample.timestampMs >= impact + 3000) sample.copy(speedMps = 6.0) else sample
            }
        }
    }
}
