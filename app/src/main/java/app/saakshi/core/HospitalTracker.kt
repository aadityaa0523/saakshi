package app.saakshi.core

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class HospitalEntry(
    val name: String,
    val lat: Double,
    val lon: Double,
)

data class HospitalProximity(
    val hospital: HospitalEntry,
    val distanceMeters: Double,
)

data class HospitalArrival(
    val hospital: HospitalEntry,
    val distanceMeters: Double,
    val minutesSinceCrash: Long,
    val withinGoldenHour: Boolean,
)

/**
 * Pure Kotlin offline hospital proximity and 60-second arrival dwell detector.
 * Golden hour badge is shown only when arrival occurs < 60 minutes after crash.
 */
class HospitalTracker(
    private val hospitals: List<HospitalEntry>,
    private val arrivalRadiusMeters: Double = DEFAULT_RADIUS_METERS,
    private val requiredDwellMs: Long = DEFAULT_DWELL_MS,
) {
    private var dwellHospital: HospitalEntry? = null
    private var dwellStartTsMs: Long = 0L
    private var arrivedHospital: HospitalArrival? = null

    fun reset() {
        dwellHospital = null
        dwellStartTsMs = 0L
        arrivedHospital = null
    }

    fun nearestHospital(lat: Double, lon: Double): HospitalProximity? {
        if (hospitals.isEmpty() || lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        var best: HospitalEntry? = null
        var bestDist = Double.MAX_VALUE
        for (h in hospitals) {
            val d = haversineMeters(lat, lon, h.lat, h.lon)
            if (d < bestDist) {
                bestDist = d
                best = h
            }
        }
        return best?.let { HospitalProximity(it, bestDist) }
    }

    fun update(
        lat: Double,
        lon: Double,
        timestampMs: Long,
        crashTimestampMs: Long,
    ): HospitalArrival? {
        arrivedHospital?.let { return it }
        val nearest = nearestHospital(lat, lon) ?: return null
        if (nearest.distanceMeters <= arrivalRadiusMeters) {
            if (dwellHospital != nearest.hospital || timestampMs < dwellStartTsMs) {
                dwellHospital = nearest.hospital
                dwellStartTsMs = timestampMs
                return null
            }
            if (timestampMs - dwellStartTsMs >= requiredDwellMs) {
                val elapsedMinutes = ((timestampMs - crashTimestampMs).coerceAtLeast(0L)) / 60_000L
                val arrival = HospitalArrival(
                    hospital = nearest.hospital,
                    distanceMeters = nearest.distanceMeters,
                    minutesSinceCrash = elapsedMinutes,
                    withinGoldenHour = elapsedMinutes < 60L,
                )
                arrivedHospital = arrival
                return arrival
            }
        } else {
            dwellHospital = null
            dwellStartTsMs = 0L
        }
        return null
    }

    companion object {
        const val DEFAULT_RADIUS_METERS = 150.0
        const val DEFAULT_DWELL_MS = 60_000L
        private const val EARTH_RADIUS_M = 6_371_000.0

        fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return EARTH_RADIUS_M * c
        }

        @Suppress("UNCHECKED_CAST")
        fun parseHospitalsJson(json: String): List<HospitalEntry> {
            val list = MiniJsonParser.parse(json) as? List<Map<String, Any?>> ?: return emptyList()
            return list.mapNotNull { item ->
                val name = item["name"] as? String ?: return@mapNotNull null
                val lat = (item["lat"] as? Number)?.toDouble() ?: return@mapNotNull null
                val lon = (item["lon"] as? Number)?.toDouble() ?: return@mapNotNull null
                if (name.isBlank() || lat !in -90.0..90.0 || lon !in -180.0..180.0) return@mapNotNull null
                HospitalEntry(name, lat, lon)
            }
        }
    }
}
