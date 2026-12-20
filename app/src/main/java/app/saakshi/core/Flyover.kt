package app.saakshi.core

/** Report the rider's level, never the phone's altitude. Two unsure answers cannot agree. */
enum class RoadLevel { ON, BELOW, UNSURE }

enum class FlyoverReport {
    UNCHECKED, UNKNOWN, CONFLICT, ON, BELOW;

    fun line(language: AppLanguage): String? = with(language) {
        when (this@FlyoverReport) {
            UNCHECKED -> null
            UNKNOWN -> words("Crash level unknown", "दुर्घटना का स्तर पता नहीं", "ప్రమాదం ఏ స్థాయిలో జరిగిందో తెలియదు")
            CONFLICT -> words("Crash level unknown · reports differ", "स्तर पता नहीं · जवाब अलग हैं", "స్థాయి తెలియదు · జవాబులు వేరు")
            ON -> words("Two entries agree · crash ON flyover", "दो जवाब मिले · दुर्घटना फ्लाईओवर पर", "రెండు జవాబులు సరిపోయాయి · ప్రమాదం ఫ్లైఓవర్ పైన")
            BELOW -> words("Two entries agree · crash BELOW flyover", "दो जवाब मिले · दुर्घटना फ्लाईओवर के नीचे", "రెండు జవాబులు సరిపోయాయి · ప్రమాదం ఫ్లైఓవర్ కింద")
        }
    }

    companion object {
        fun compare(first: RoadLevel?, second: RoadLevel?): FlyoverReport = when {
            first == null && second == null -> UNCHECKED
            first == null || second == null || first == RoadLevel.UNSURE || second == RoadLevel.UNSURE -> UNKNOWN
            first != second -> CONFLICT
            first == RoadLevel.ON -> ON
            else -> BELOW
        }
    }
}
