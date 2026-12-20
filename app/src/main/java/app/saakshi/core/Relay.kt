package app.saakshi.core

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil

/** All observations start unknown. A dialler launch and a completed call are different events. */
enum class Observation { UNKNOWN, YES, NO }

fun AppLanguage.words(en: String, hi: String, te: String): String = when (this) {
    AppLanguage.ENGLISH -> en
    AppLanguage.HINDI -> hi
    AppLanguage.TELUGU -> te
}

fun Observation.label(lang: AppLanguage) = when (this) {
    Observation.UNKNOWN -> lang.words("Unsure", "पता नहीं", "తెలియదు")
    Observation.YES -> lang.words("Yes", "हाँ", "అవును")
    Observation.NO -> lang.words("No", "नहीं", "కాదు")
}

/** A five-decimal readout can cross a DIGIPIN cell boundary. Retain more digits only as needed. */
internal fun formatCoordinates(lat: Double?, lon: Double?, separator: String = ", "): String? {
    if (lat == null || lon == null || lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
    val pin = DigiPin.encode(lat, lon)
    for (precision in 5..8) {
        val format = "%.${precision}f"
        val a = String.format(Locale.US, format, lat)
        val b = String.format(Locale.US, format, lon)
        if (DigiPin.encode(a.toDouble(), b.toDouble()) == pin) return a + separator + b
    }
    // At an exact boundary the shortest round-trippable decimal is unambiguous.
    return lat.toString() + separator + lon.toString()
}

/** No rider profile, phone number, model output or signed log can enter the bystander card. */
data class Relay(
    val incidentMs: Long,
    val lat: Double?,
    val lon: Double?,
    val responds: Observation = Observation.UNKNOWN,
    val breathing: Observation = Observation.UNKNOWN,
    val connected: Observation = Observation.UNKNOWN,
    val practice: Boolean = false,
    val confirmedLandmark: String? = null,
    val witness: Boolean = false,
    val toward: String? = null,
    val scene: Scene = Scene(),
    val witnessAccuracyMeters: Float? = null,
    val flyover: FlyoverReport = FlyoverReport.UNCHECKED,
) {
    val digiPin: String? get() = DigiPin.encode(lat, lon)
    val location: String? = formatCoordinates(lat, lon)

    fun summary(lang: AppLanguage): String = with(lang) {
        val time = if (incidentMs > 0L) IST.format(Instant.ofEpochMilli(incidentMs)) else "—"
        buildString {
            if (practice) appendLine(words("PRACTICE • DO NOT CALL", "अभ्यास • कॉल न करें", "సాధన • కాల్ చేయవద్దు"))
            appendLine(words("Possible two-wheeler crash", "संभावित दोपहिया दुर्घटना", "ద్విచక్ర వాహన ప్రమాదం జరిగి ఉండవచ్చు"))
            appendLine(if (witness) words("Report time", "सूचना का समय", "నివేదిక సమయం") + "  " + time else time)
            appendLine(location?.let { (if (witness) words("Helper GPS", "सहायक का GPS", "సహాయకుడి GPS")
                    else words("Incident GPS", "घटना का GPS", "ఘటన GPS")) + "  " + it + accuracyLabel(lang) }
                ?: words("No fix. Give a landmark.", "GPS नहीं है। पास की निशानी बताएँ।", "GPS లేదు. సమీప గుర్తు చెప్పండి."))
            digiPin?.let { appendLine("DIGIPIN  " + it) }
            flyover.line(lang)?.let { appendLine(it) }
            toward?.let(Landmark::clean)?.let {
                appendLine(words("Traffic toward", "यातायात की दिशा", "ట్రాఫిక్ దిశ") + "  " + it)
            }
            confirmedLandmark?.let(Landmark::clean)?.let {
                appendLine(words("Landmark", "निशानी", "గుర్తు") + "  " + it)
            }
            scene.facts(lang).takeIf { it.isNotEmpty() }?.let { appendLine(it) }
            if (scene.caller != Caller.UNKNOWN)
                appendLine(words("Caller", "कॉलर", "కాల్ చేసేవారు") + "  " + scene.caller.label(lang))
            appendLine(words("Rider · Bystander report", "सवार · प्रत्यक्षदर्शी रिपोर्ट", "రైడర్ · ప్రత్యక్ష సాక్షి సమాచారం"))
            appendLine(words("Responding?", "जवाब दे रहे हैं?", "స్పందిస్తున్నారా?") + " " + responds.label(lang))
            appendLine(words("Breathing normally?", "साँस सामान्य है?", "శ్వాస సాధారణంగా ఉందా?") + " " + breathing.label(lang))
            append(words("Spoke to 112?", "112 से बात हुई?", "112తో మాట్లాడారా?") + " " + connected.label(lang))
        }
    }

    internal fun accuracyLabel(lang: AppLanguage): String = witnessAccuracyMeters
        ?.takeIf { witness && location != null && it > 0f && it <= 50f }
        ?.let { value ->
            val metres = ceil(value.toDouble()).toInt()
            " · " + lang.words("±$metres m", "±$metres मीटर", "±$metres మీటర్లు")
        }.orEmpty()

    private companion object {
        val IST: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy · HH:mm 'IST'", Locale.ENGLISH)
            .withZone(ZoneId.of("Asia/Kolkata"))
    }
}
