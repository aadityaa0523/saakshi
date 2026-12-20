package app.saakshi.core

import org.junit.Assert.*
import org.junit.Test

class RepeatDrillTest {
    @Test fun eachFictionalSceneHasThreeUnambiguousOutcomes() {
        for (scene in 0..2) {
            val trials = (0..2).map { RepeatDrill.round(scene, it) }
            assertEquals(listOf(Readback.DIFFERENT_DIRECTION, Readback.DIFFERENT_CODE, Readback.MATCH),
                trials.map { it.result })
            assertEquals(1, trials[1].code.zip(trials[1].heardCode).count { it.first != it.second })
            assertNotNull(DigiPin.center(trials[1].heardCode))
        }
    }
}
