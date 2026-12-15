package app.saakshi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ScriptEngineTest {

    private fun loadScript(): ScriptEngine {
        val file = listOf(
            File("src/main/assets/script/v1.json"),
            File("app/src/main/assets/script/v1.json"),
        ).firstOrNull { it.exists() } ?: error("v1.json not found")
        return ScriptEngine.fromJson(file.readText())
    }

    @Test
    fun `v1 script includes doctor review disclaimer and all 3 languages`() {
        val engine = loadScript()
        assertEquals("v1", engine.version)
        assertTrue(engine.disclaimer.contains("must be reviewed by a doctor"))

        for (id in engine.allIds()) {
            val line = engine.lineById(id)!!
            assertTrue("Missing en on $id", line.textFor(AppLanguage.ENGLISH).isNotBlank())
            assertTrue("Missing hi on $id", line.textFor(AppLanguage.HINDI).isNotBlank())
            assertTrue("Missing te on $id", line.textFor(AppLanguage.TELUGU).isNotBlank())
        }
    }

    @Test
    fun `guide steps branch cleanly on breathing question`() {
        val engine = loadScript()
        assertEquals("approach_safely", engine.currentLine().id)
        assertEquals("check_traffic", engine.next().id)
        assertEquals("keep_helmet", engine.next().id)
        assertEquals("dont_move_neck", engine.next().id)
        assertEquals("check_breathing", engine.next().id)

        // Branch NO -> CPR
        assertEquals("cpr_start", engine.answerNo().id)
        assertEquals("ambulance_coming", engine.next().id)
        assertEquals("good_samaritan_law", engine.next().id)
        assertTrue(engine.currentLine().textFor(AppLanguage.ENGLISH).contains("134A"))

        // Branch YES -> recovery
        engine.jumpTo("check_breathing")
        assertEquals("breathing_yes_recovery", engine.answerYes().id)
    }
}
