package app.saakshi.core

import java.util.Locale

/**
 * Pure Kotlin builders for the 15-second spoken 112 summary, offline family SMS, and Trauma QR JSON.
 */
object SummaryBuilder {

    fun buildSpokenSummary(
        language: AppLanguage,
        profile: RiderProfile,
        lat: Double?,
        lon: Double?,
        placeLabel: String?,
        minutesSinceCrash: Long,
        severity: SeverityReport?,
        aiSceneDescription: String? = null,
    ): String {
        val place = when {
            !placeLabel.isNullOrBlank() -> placeLabel
            lat != null && lon != null -> String.format(Locale.US, "%.5f, %.5f", lat, lon)
            else -> "unknown location"
        }
        val mins = minutesSinceCrash.coerceAtLeast(0L)
        val riderName = profile.name.ifBlank { "Unknown rider" }
        val blood = profile.bloodGroup.label
        val peakG = String.format(Locale.US, "%.1f", severity?.peakG ?: 0.0)
        val fallM = String.format(Locale.US, "%.1f", severity?.estimatedFallHeightMeters ?: 0.0)
        val stillS = (severity?.noMovementSeconds ?: 0.0).toInt()
        val flags = severity?.flags?.joinToString(", ") { it.name }.orEmpty().ifBlank { "NONE" }
        val allergyNote = if (profile.allergies.isNotBlank()) " Allergies: ${profile.allergies}." else ""
        val aiNote = if (!aiSceneDescription.isNullOrBlank()) " AI description: $aiSceneDescription." else ""

        return when (language) {
            AppLanguage.ENGLISH ->
                "Road crash at $place, $mins minutes ago. Rider $riderName, blood group $blood.$allergyNote " +
                    "Impact $peakG g, estimated fall $fallM m, no movement for $stillS s. Flags: $flags.$aiNote"
            AppLanguage.HINDI ->
                "$place पर $mins मिनट पहले सड़क दुर्घटना हुई। राइडर $riderName, ब्लड ग्रुप $blood।$allergyNote " +
                    "झटका $peakG जी, अनुमानित गिरावट $fallM मीटर, $stillS सेकंड से कोई हलचल नहीं। फ्लैग्स: $flags।$aiNote"
            AppLanguage.TELUGU ->
                "$place వద్ద $mins నిమిషాల క్రితం రోడ్డు ప్రమాదం జరిగింది. రైడర్ $riderName, బ్లడ్ గ్రూప్ $blood.$allergyNote " +
                    "ఇంపాక్ట్ $peakG g, అంచనా పతనం $fallM మీటర్లు, $stillS సెకన్లుగా కదలిక లేదు. ఫ్లాగ్స్: $flags.$aiNote"
        }
    }

    fun buildFamilySms(
        profile: RiderProfile,
        lat: Double?,
        lon: Double?,
        severity: SeverityReport?,
    ): String {
        val rider = profile.name.ifBlank { "Rider" }
        val blood = profile.bloodGroup.label
        val coords = if (lat != null && lon != null) {
            val latStr = String.format(Locale.US, "%.5f", lat)
            val lonStr = String.format(Locale.US, "%.5f", lon)
            "$latStr,$lonStr https://maps.google.com/?q=$latStr,$lonStr"
        } else {
            "Location unavailable"
        }
        val impact = severity?.let { String.format(Locale.US, "%.1fg", it.peakG) } ?: "impact"
        return "SAAKSHI EMERGENCY: Possible two-wheeler crash for $rider (Blood: $blood, $impact). " +
            "Location: $coords. Responder guide & siren active."
    }

    fun buildTraumaQrJson(
        profile: RiderProfile,
        crashTimestampMs: Long,
        lat: Double?,
        lon: Double?,
        severity: SeverityReport?,
        proofHeadHash: String,
    ): String {
        val flagsJson = severity?.flags?.joinToString(",") { "\"${it.name}\"" }.orEmpty()
        val latJson = lat?.let { String.format(Locale.US, "%.6f", it) } ?: "null"
        val lonJson = lon?.let { String.format(Locale.US, "%.6f", it) } ?: "null"
        return buildString {
            append('{')
            append("\"v\":1,")
            append("\"rider\":").append(quote(profile.name.ifBlank { "Unknown" })).append(',')
            append("\"blood\":").append(quote(profile.bloodGroup.label)).append(',')
            append("\"allergies\":").append(quote(profile.allergies.ifBlank { "None" })).append(',')
            append("\"crashTs\":").append(crashTimestampMs).append(',')
            append("\"lat\":").append(latJson).append(',')
            append("\"lon\":").append(lonJson).append(',')
            append("\"flags\":[").append(flagsJson).append("],")
            append("\"proofHead\":").append(quote(proofHeadHash))
            append('}')
        }
    }

    private fun quote(value: String): String {
        val escaped = value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", " ")
            .replace("\r", " ")
        return "\"$escaped\""
    }
}
