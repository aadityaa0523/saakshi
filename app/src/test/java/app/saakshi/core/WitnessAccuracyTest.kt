package app.saakshi.core

import org.junit.Assert.*
import org.junit.Test

class WitnessAccuracyTest {
    private fun witness(accuracy: Float? = 12.1f) = Relay(
        incidentMs = 1L, lat = 17.4, lon = 78.3, witness = true,
        witnessAccuracyMeters = accuracy,
    )

    @Test fun validWitnessAccuracyIsRoundedUpInSummaryAndCallerBrief() {
        val relay = witness()
        for (language in AppLanguage.entries) {
            val label = when (language) {
                AppLanguage.ENGLISH -> "±13 m"
                AppLanguage.HINDI -> "±13 मीटर"
                AppLanguage.TELUGU -> "±13 మీటర్లు"
            }
            assertTrue(relay.summary(language).contains(label))
            assertTrue(relay.callBrief(language).contains(label))
        }
    }

    @Test fun accuracyIsOmittedWithoutUsableWitnessPositionOrForRiderGps() {
        val noAccuracy = witness(null)
        val removed = witness().copy(lat = null, lon = null)
        val invalidAccuracy = witness(Float.NaN)
        val rider = witness().copy(witness = false)
        for (relay in listOf(noAccuracy, removed, invalidAccuracy, rider)) {
            assertFalse(relay.summary(AppLanguage.ENGLISH).contains("±"))
            assertFalse(relay.callBrief(AppLanguage.ENGLISH).contains("±"))
        }
    }
}
