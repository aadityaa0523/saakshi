package app.saakshi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LlmScriptSelectorTest {

    private val allowed = setOf(
        "approach_safely",
        "keep_helmet",
        "intent_give_water",
        "cpr_start",
    )

    @Test
    fun `accepts exact valid script id even with whitespace or quotes`() {
        assertEquals("intent_give_water", LlmScriptSelector.acceptValidLineId("intent_give_water", allowed))
        assertEquals("keep_helmet", LlmScriptSelector.acceptValidLineId("  `keep_helmet` \n", allowed))
    }

    @Test
    fun `rejects free-form medical advice or unknown ids`() {
        assertNull(LlmScriptSelector.acceptValidLineId("Give him some water slowly.", allowed))
        assertNull(LlmScriptSelector.acceptValidLineId("take_painkiller", allowed))
        assertNull(LlmScriptSelector.acceptValidLineId("", allowed))
        assertNull(LlmScriptSelector.acceptValidLineId(null, allowed))
    }
}
