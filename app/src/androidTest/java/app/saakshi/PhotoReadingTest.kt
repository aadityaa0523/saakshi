package app.saakshi

import android.graphics.BitmapFactory
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import app.saakshi.core.Landmark
import app.saakshi.ui.screens.SignScript
import app.saakshi.ui.screens.readSign
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Fixed targets transcribed from public photos. They are never passed to the reader. */
class PhotoReadingTest {
    @Test fun measureEveryPhotoAndKeepTheMisses() = runBlocking {
        val targets = linkedMapOf<String, Pair<String?, String?>>(
            "metro" to ("Rajdhani Park" to "राजधानी पार्क"),
            "highway" to ("INDORE" to "इन्दौर"),
            "station" to ("NEW DELHI" to "नई दिल्ली"),
            "terminal" to ("ANAND VIHAR TERMINAL" to "आनन्द विहार टर्मिनल"),
            "junction" to ("DELHI JN" to "दिल्ली जंक्शन"),
            "oblique" to ("NEW DELHI" to "नई दिल्ली"),
            "warning" to (null to null),
            "curve" to (null to null),
        )
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val rows = mutableListOf("photo,script,expected,suggestions,outcome,elapsed_ms")
        val hits = mutableMapOf<SignScript, Int>()
        var unavailable = 0
        for ((id, expected) in targets) {
            val image = context.assets.open("signs/$id.jpg").use { requireNotNull(BitmapFactory.decodeStream(it)) }
            for (script in SignScript.entries) {
                val result = readSign(image, script)
                val target = if (script == SignScript.LATIN) expected.first else expected.second
                val labels = result.lines.map { it.label }
                val outcome = when {
                    result.unavailable -> "UNAVAILABLE"
                    target == null -> if (labels.isEmpty()) "ABSTAIN" else "STRAY"
                    labels.any { Landmark.sameSpelling(target, it) } -> "FOUND"
                    else -> "MISS"
                }
                if (outcome == "FOUND") hits[script] = (hits[script] ?: 0) + 1
                if (result.unavailable) unavailable++
                rows += listOf(id,script.name,target.orEmpty(), labels.joinToString(" | "),outcome,result.elapsedMs.toString())
                    .joinToString(",") { "\"${it.replace("\"", "\"\"")}\"" }
                Log.i("SaakshiPhotos", "$id $script $outcome ${result.elapsedMs} ms")
            }
        }
        if (InstrumentationRegistry.getArguments().getString("capturePractice") == "true") {
            File(requireNotNull(context.getExternalFilesDir(null)), "photos.csv").writeText(rows.joinToString("\n", postfix = "\n"))
        }
        assertEquals(17, rows.size)
        assertEquals("A reader did not run", 0, unavailable)
        for (script in SignScript.entries) assertTrue("$script returned no expected lines", (hits[script] ?: 0) > 0)
    }
}
