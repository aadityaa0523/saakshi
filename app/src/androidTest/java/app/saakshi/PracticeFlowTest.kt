package app.saakshi

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import app.saakshi.core.*
import app.saakshi.handoff.PracticeScan
import app.saakshi.handoff.ScanVerdict
import app.saakshi.handoff.TraumaQr
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import app.saakshi.ui.screens.DemoScreen
import app.saakshi.ui.theme.SaakshiTheme
import java.io.File
import org.junit.Rule
import org.junit.Test

/** Only mount the isolated practice route. No intents, location, live ride or stored profile. */
class PracticeFlowTest {
    @get:Rule val phone = createComposeRule()

    private fun launch(language: AppLanguage = AppLanguage.ENGLISH) {
        phone.setContent {
            SaakshiTheme {
                DemoScreen(onBack = {}, initialLanguage = language)
            }
        }
    }

    private fun tap(label: String) {
        phone.onNodeWithText(label).performScrollTo().assertIsEnabled().performClick()
    }

    private fun waitFor(label: String) {
        phone.waitUntil(25_000) {
            phone.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()
        }
    }

    // Opt in only on a dedicated test device. Capture the isolated synthetic composable.
    private fun capturePractice(name: String) {
        if (InstrumentationRegistry.getArguments().getString("capturePractice") != "true") return
        val directory = requireNotNull(InstrumentationRegistry.getInstrumentation()
            .targetContext.getExternalFilesDir(null))
        phone.waitForIdle()
        val image = phone.onRoot().captureToImage().asAndroidBitmap()
        File(directory, "$name.png").outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    @Test fun blindFlyoverCheckKeepsAConflictUnknownUntilTwoNewAnswersAgree() {
        launch()
        tap("Flyover check")
        phone.onNodeWithText("Open 112 dialler").assertDoesNotExist()
        capturePractice("flyover-start")
        tap("On the flyover")
        phone.onNodeWithText("On the flyover").assertDoesNotExist()
        tap("I’m the second reader")
        phone.onNodeWithText("1   On the flyover").assertDoesNotExist()
        tap("Below the flyover")
        phone.onNodeWithText("Crash level unknown · reports differ").assertExists()
        capturePractice("flyover-conflict")
        tap("View updated card")
        phone.onAllNodesWithText("Crash level unknown · reports differ", substring = true).assertCountEquals(2)
        tap("Flyover check")
        tap("Clear and check again")
        tap("Below the flyover")
        tap("I’m the second reader")
        tap("Below the flyover")
        phone.onNodeWithText("Two entries agree · crash BELOW flyover").assertExists()
        capturePractice("flyover-match")
        tap("View updated card")
        phone.onNodeWithText("Crash level unknown · reports differ", substring = true).assertDoesNotExist()
        phone.onNodeWithText("Spoke to 112? Unsure", substring = true).assertExists()
        tap("Flyover check")
        tap("Clear and check again")
        tap("On the flyover")
        tap("Back to 112 card")
        phone.onNodeWithText("Two entries agree · crash BELOW flyover", substring = true).assertDoesNotExist()
        phone.onNodeWithText("Crash level unknown").assertExists()
    }

    @Test fun oneReaderCanBeUnsureInAnotherLanguage() {
        launch()
        tap("Flyover check")
        tap("हिन्दी")
        tap("फ्लाईओवर पर")
        tap("తెలుగు")
        tap("నేను రెండో వ్యక్తిని")
        tap("నాకు తెలియదు")
        phone.onNodeWithText("Crash level unknown").assertExists()
        tap("View updated card")
        phone.onNodeWithText("Spoke to 112? Unsure", substring = true).assertExists()
        phone.onNodeWithText("Two entries agree", substring = true).assertDoesNotExist()
    }

    @Test fun withdrawingAStoredContactNeedsExplicitConfirmation() {
        launch()
        tap("Face to face")
        phone.onNodeWithContentDescription("सहायक, English").performScrollTo().performClick()
        tap("I can call")
        tap("I spoke to 112")
        tap("Confirm contact")
        phone.onNodeWithText("Back to card").performClick()
        tap("Face to face  ·  Tap to reply")
        phone.onNodeWithContentDescription("सहायक, English").performScrollTo().performClick()
        tap("Change reply")
        phone.onNodeWithText("Keep report").performClick()
        phone.onNodeWithText("112 contact reported.").assertExists()
        tap("Change reply")
        phone.onNodeWithText("Mark unsure").performClick()
        phone.onNodeWithText("Show the other half.").assertExists()
        phone.onNodeWithText("Back to card").performClick()
        phone.onNodeWithText("Spoke to 112? Unsure", substring = true).assertExists()
        phone.onNodeWithText("Spoke to 112? Yes", substring = true).assertDoesNotExist()
    }

    @Test fun replayCanCancelThenHandOffWithoutLiveActions() {
        launch()
        tap("Run this drill")
        waitFor("I’m okay · Cancel")
        tap("I’m okay · Cancel")
        phone.onNodeWithText("Cancelled", substring = true).assertExists()
        tap("Run this drill")
        waitFor("Skip to practice handoff")
        tap("Skip to practice handoff")
        phone.onNodeWithText("PRACTICE  /  NO REAL CALLS").assertExists()
        phone.onNodeWithText("Open 112 dialler").assertDoesNotExist()
        phone.onNodeWithText("Private record").assertDoesNotExist()
        tap("Try offline sign reader")
        phone.onNodeWithText("Scan an English sign").assertDoesNotExist()
        tap("Read sample sign offline")
        waitFor("Lake Gate 7")
        tap("Lake Gate 7")
        tap("Confirm landmark")
        tap("Practise without GPS")
        phone.onNodeWithText("4223PCC624", substring = true).assertDoesNotExist()
        tap("Check road direction")
        tap("Use Bengaluru")
        tap("Try wrong landmark")
        phone.onNodeWithText("The landmarks differ.", substring = true).assertExists()
        tap("Try incorrect read-back")
        phone.onNodeWithText("The directions differ.", substring = true).assertExists()
        tap("Try corrected read-back")
        phone.onNodeWithText("Both entries match.", substring = true).assertExists()
        tap("Use this direction")
        tap("Show handoff QR")
        phone.waitUntil(15_000) {
            phone.onAllNodesWithContentDescription("Incident QR").fetchSemanticsNodes().isNotEmpty()
        }
        phone.onAllNodesWithText("PRACTICE", substring = true).assertCountEquals(2)
        phone.onNodeWithText("4223PCC624", substring = true).assertDoesNotExist()
        tap("Test this QR offline")
        phone.waitUntil(32_000) {
            phone.onAllNodesWithText(" px   ·", substring = true).fetchSemanticsNodes().size == 2
        }
        phone.onAllNodesWithText("Exact match", substring = true).onFirst()
            .performScrollTo().assertIsDisplayed()
        capturePractice("qrcheck")
        tap("Back to 112 card")
        tap("Finish practice")
        phone.onNodeWithText("Practice complete.").assertExists()
    }

    @Test fun aHelperCanDeclineRetryAndConfirmWithoutAnyRealCall() {
        launch()
        tap("Face to face")
        phone.onNodeWithText("Dial 112").assertDoesNotExist()
        phone.onNodeWithText("क्या आप 112 मिला सकते हैं?").assertExists()
        // Accessible by scrolling is insufficient here. With default type on a small portrait
        // phone, the first two replies must have a full touch target in view before any swipe.
        val viewport = phone.onRoot().fetchSemanticsNode().boundsInRoot
        val density = phone.density
        if (viewport.width >= 319f * density.density && viewport.height >= 520f * density.density &&
            viewport.height > viewport.width && density.fontScale <= 1f) {
            listOf("हाँ, मैं तैयार हूँ", "नहीं, असमर्थ हूँ").forEach { label ->
                val visible = phone.onNodeWithText(label).fetchSemanticsNode().boundsInRoot
                check(visible.height >= 48f * density.density - 1f) { "Clipped reply $label at $visible" }
            }
        }
        capturePractice("face")
        phone.onNodeWithContentDescription("सहायक, English").performClick()
        phone.onNodeWithText("Can you call 112?").assertExists()
        phone.onNodeWithText("Flip helper", substring = true).performClick()
        phone.onNodeWithText("Flip helper", substring = true).assertIsSelected()
        phone.onNodeWithText("I can’t").performClick()
        phone.onNodeWithText("They can’t call.").assertExists()
        phone.onNodeWithText("Ask another helper").performScrollTo().performClick()
        phone.onNodeWithText("I can call").performClick()
        phone.onNodeWithText("They offered to call.").assertExists()
        capturePractice("opposite")
        phone.onNodeWithText("No answer").performClick()
        phone.onNodeWithText("No answer.").assertExists()
        phone.onNodeWithText("Ask another helper").performScrollTo().performClick()
        phone.onNodeWithText("I can call").performClick()
        phone.onNodeWithText("I spoke to 112").performClick()
        phone.onNodeWithText("112 contact reported.").assertDoesNotExist()
        phone.onNodeWithText("Confirm contact").performClick()
        phone.onNodeWithText("112 contact reported.").assertExists()
        phone.onNodeWithText("Back to card").performClick()
        phone.onNodeWithText("Spoke to 112? Yes", substring = true).assertExists()
        phone.onNodeWithText("Open 112 dialler").assertDoesNotExist()
        tap("Finish practice")
        tap("Face to face")
        phone.onNodeWithText("Show the other half.").assertExists()
    }

    @Test fun aPromiseDoesNotMarkContactAndEachSideCanChangeLanguage() {
        launch()
        tap("Face to face")
        phone.onNodeWithContentDescription("WITNESS, తెలుగు (Telugu)").performClick()
        phone.onNodeWithText("మరో భాగం చూపండి.").assertExists()
        phone.onNodeWithText("क्या आप 112 मिला सकते हैं?").assertExists()
        phone.onNodeWithText("हाँ, मैं तैयार हूँ").performClick()
        phone.onNodeWithText("వారు కాల్ చేస్తామన్నారు.").assertExists()
        capturePractice("bilingual")
        phone.onNodeWithText("కార్డుకు").performClick()
        phone.onNodeWithText("112తో మాట్లాడారా? తెలియదు", substring = true).assertExists()
    }

    @Test fun aMissingHelperCannotConfirmForTheNextOneAndTheCardKeepsTheHistory() {
        launch()
        tap("Face to face")
        phone.onNodeWithContentDescription("सहायक, English").performScrollTo().performClick()
        tap("I can call")
        tap("I spoke to 112")
        tap("Helper left")
        phone.onNodeWithText("Lost touch with helper.").assertExists()
        phone.onNodeWithText("Confirm contact").assertDoesNotExist()
        tap("Ask another helper")
        tap("I can call")
        tap("No answer")
        tap("Ask another helper")
        tap("I can call")
        tap("I spoke to 112")
        tap("Confirm contact")
        phone.onNodeWithText("No answer × 1   ·   Helper left × 1").performScrollTo().assertIsDisplayed()
        capturePractice("history")
        phone.onNodeWithText("Back to card").performClick()
        phone.onNodeWithText("No answer × 1   ·   Helper left × 1").performScrollTo().assertIsDisplayed()
        phone.onNodeWithText("Spoke to 112? Yes", substring = true).assertExists()
        tap("Face to face  ·  Tap to reply")
        phone.onNodeWithText("112 contact reported.").assertExists()
        phone.onNodeWithText("Helper left").assertDoesNotExist()
        phone.onNodeWithText("Back to card").performClick()
        tap("Finish practice")
        tap("Face to face")
        phone.onNodeWithText("Earlier replies").assertDoesNotExist()
        phone.onNodeWithText("Show the other half.").assertExists()
    }

    @Test fun leavingManualConfirmationPendingNeverWritesYes() {
        launch()
        tap("Face to face")
        phone.onNodeWithText("Back to card").performClick()
        tap("Caller, people & hazards")
        phone.onNodeWithContentDescription("Spoke to 112? Yes").performScrollTo().performClick()
        phone.onNodeWithText("Confirm contact").performScrollTo().assertIsDisplayed()
        phone.onAllNodesWithText("Back to 112 card").onFirst().performScrollTo().performClick()
        phone.onNodeWithText("Spoke to 112? Unsure", substring = true).assertExists()
        tap("Caller, people & hazards")
        phone.onNodeWithText("Confirm contact").assertDoesNotExist()
        phone.onNodeWithContentDescription("Spoke to 112? Yes").performScrollTo().performClick()
        tap("Confirm contact")
        phone.onAllNodesWithText("Back to 112 card").onFirst().performScrollTo().performClick()
        phone.onNodeWithText("Spoke to 112? Yes", substring = true).assertExists()
        phone.onNodeWithText("Open 112 dialler").assertDoesNotExist()
    }

    @Test fun photoRequiresApprovalAndScriptChangesClearOldReadings() {
        launch()
        tap("Read a real sign")
        phone.waitUntil(10_000) {
            phone.onAllNodesWithContentDescription("Sign photo 1").fetchSemanticsNodes().isNotEmpty()
        }
        tap("Read on this phone")
        waitFor("Rajdhani Park")
        phone.onNodeWithText("Confirm for practice QR").assertIsNotEnabled()
        tap("Rajdhani Park")
        phone.onNodeWithText("Back to practice").performScrollTo()
        capturePractice("real-sign")
        tap("हिन्दी")
        phone.onNodeWithText("Rajdhani Park").assertDoesNotExist()
        tap("Read on this phone")
        waitFor("राजधानी पार्क")
        tap("राजधानी पार्क")
        phone.onNodeWithText("Confirm for practice QR").performScrollTo().assertIsEnabled()
        capturePractice("read-hindi")
        phone.onNode(hasSetTextAction()).performTextReplacement("Call 1234567890")
        phone.onNodeWithText("Confirm for practice QR").assertIsNotEnabled()
        phone.onNode(hasSetTextAction()).performTextReplacement("राजधानी पार्क गेट ७")
        tap("Confirm for practice QR")
        phone.onNodeWithText("राजधानी पार्क गेट ७").assertExists()
        phone.onNodeWithText("राजधानी पार्क").assertDoesNotExist()
        phone.waitUntil(15_000) {
            phone.onAllNodesWithContentDescription("Incident QR").fetchSemanticsNodes().isNotEmpty()
        }
        tap("Read another sign")
        phone.onNodeWithText("राजधानी पार्क गेट ७", substring = true).assertDoesNotExist()
        phone.onNodeWithText("Confirm for practice QR").assertDoesNotExist()
        tap("Back to practice")
        phone.onNodeWithText("Crash drill").assertExists()
    }

    @Test fun callerMustRepeatBothDetailsWithoutSeeingTheAnswers() {
        launch()
        tap("Face to face")
        phone.onNodeWithText("Back to card").performClick()
        tap("Check road direction")
        tap("Try corrected read-back")
        tap("Hide answers for caller")
        phone.onNodeWithText("Lake Gate 7", substring = true).assertDoesNotExist()
        phone.onNodeWithText("Bengaluru", substring = true).assertDoesNotExist()
        phone.onNodeWithText("Try corrected read-back").assertDoesNotExist()
        phone.onNodeWithText("Compare answers").assertIsNotEnabled()
        val inputs = phone.onAllNodes(hasSetTextAction())
        inputs.assertCountEquals(2)
        inputs[0].performTextReplacement("Lake Gate ७")
        inputs[1].performTextReplacement("Hyderabad")
        phone.onNodeWithText("The directions differ.", substring = true).assertDoesNotExist()
        tap("Compare answers")
        phone.onNodeWithText("The directions differ.", substring = true).performScrollTo().assertIsDisplayed()
        capturePractice("blind")
        inputs[1].performTextReplacement("Bengaluru")
        phone.onNodeWithText("The directions differ.", substring = true).assertDoesNotExist()
        phone.onNodeWithText("Both entries match.", substring = true).assertDoesNotExist()
        tap("Compare answers")
        phone.onNodeWithText("Both entries match.", substring = true).assertExists()
        tap("Cancel blind check")
        phone.onNodeWithText("Both entries match.", substring = true).assertDoesNotExist()
        tap("Use this direction")
        tap("Finish practice")
    }

    @Test fun blindLocationCodeWorksInHindiAndTeluguAndRejectsOneChangedCharacter() {
        val current = androidx.compose.runtime.mutableStateOf(AppLanguage.HINDI)
        phone.setContent {
            SaakshiTheme {
                androidx.compose.runtime.key(current.value) {
                    val lang = current.value
                    app.saakshi.ui.screens.PhonePage {
                        app.saakshi.ui.screens.RoadCheck(lang,
                            Relay(7L, RoadDrill.LAT, RoadDrill.LON, practice = true,
                                toward = lang.words("Bengaluru", "बेंगलुरु", "బెంగళూరు"))) {}
                    }
                }
            }
        }
        for (lang in listOf(AppLanguage.HINDI, AppLanguage.TELUGU)) {
            phone.runOnIdle { current.value = lang }
            val direction = lang.words("Bengaluru", "बेंगलुरु", "బెంగళూరు")
            val submit = lang.words("Compare answers", "जवाबों की तुलना करें", "జవాబులను పోల్చండి")
            tap(lang.words("Hide answers for caller", "कॉलर के लिए जवाब छिपाएँ", "కాల్ చేసే వారి కోసం జవాబులు దాచండి"))
            phone.onNodeWithText(RoadDrill.code, substring = true).assertDoesNotExist()
            phone.onNodeWithText(direction, substring = true).assertDoesNotExist()
            val inputs = phone.onAllNodes(hasSetTextAction())
            inputs[0].performTextReplacement(RoadDrill.code.dropLast(1) + "3")
            inputs[1].performTextReplacement(direction)
            tap(submit)
            phone.onNodeWithText(lang.words("Recheck the location code.", "स्थान का कोड फिर जाँचें।",
                "స్థలం కోడ్ మళ్లీ చూడండి.")).assertExists()
            inputs[0].performTextReplacement(RoadDrill.code)
            tap(submit)
            phone.onNodeWithText(lang.words("Both entries match.", "दोनों मेल खाते हैं।",
                "రెండూ సరిపోలాయి."), substring = true).assertExists()
        }
    }

    @Test fun scenarioPickerShowsTheSelectionAndClosesBeforeReplay() {
        launch()
        capturePractice("practice")
        phone.onNodeWithText("Pothole").assertDoesNotExist()
        tap("Possible crash")
        phone.onNodeWithText("Pothole").performScrollTo().assertIsEnabled()
        capturePractice("chooser")
        tap("Pothole")
        phone.onNodeWithText("Possible crash").assertDoesNotExist()
        phone.onNodeWithText("Pothole").assertIsDisplayed()
        tap("Pothole")
        tap("Hard braking")
        phone.onNodeWithText("Pothole").assertDoesNotExist()
        tap("Run this drill")
        phone.onNodeWithText("Hard braking").assertExists()
        tap("Stop drill")
        phone.onNodeWithText("Drill stopped.").assertExists()
        phone.onNodeWithText("Hard braking").assertExists()
    }

    @Test fun largeTextDoesNotTrapEitherParticipant() {
        phone.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.6f)) {
                SaakshiTheme { DemoScreen(onBack = {}) }
            }
        }
        tap("Face to face")
        phone.onNodeWithContentDescription("सहायक, English").performScrollTo().performClick()
        tap("I can call")
        tap("No answer")
        tap("Ask another helper")
        phone.onNodeWithText("Show the other half.").performScrollTo().assertIsDisplayed()
        phone.onNodeWithText("Back to card").assertIsDisplayed().performClick()
        tap("Finish practice")
    }

    @Test fun independentReaderChecksAllScriptsAndRejectsChangedText() = runBlocking {
        val report = mutableListOf("language,fix,width_px,verdict,elapsed_ms")
        for (lang in AppLanguage.entries) for (fix in listOf(false, true)) {
            val scene = Relay(1_798_000_000_000L, RoadDrill.LAT.takeIf { fix }, RoadDrill.LON.takeIf { fix },
                practice = true, confirmedLandmark = RoadDrill.LANDMARK, toward = RoadDrill.TOWARD,
                connected = Observation.NO, scene = Scene(caller = Caller.OTHER))
            val message = scene.summary(lang)
            val image = requireNotNull(TraumaQr.encodeBitmap(message, 960))
            for (size in listOf(640, 320)) {
                val result = PracticeScan.read(image, message, size)
                report.add("${lang.code},$fix,$size,${result.verdict},${result.elapsedMs}")
            }
            val changed = scene.copy(toward = RoadDrill.OTHER_SIDE).summary(lang)
            assertEquals(ScanVerdict.DIFFERENT, PracticeScan.read(image, changed, 640).verdict)
        }
        if (InstrumentationRegistry.getArguments().getString("capturePractice") == "true") {
            val directory = requireNotNull(InstrumentationRegistry.getInstrumentation()
                .targetContext.getExternalFilesDir(null))
            File(directory, "qr-matrix.csv").writeText(report.joinToString("\n", postfix = "\n"))
        }
        // Keep small-image misses visible in the report. Full-size matches are mandatory.
        assertEquals(report.joinToString("\n"), 6, report.count { ",640,EXACT," in it })
    }

    /** The optional pauses are for a recording of this isolated UI on the project emulator. */
    @Test fun twoHelpersThenWrongSideWithoutGps() {
        val rehearsal = InstrumentationRegistry.getArguments().getString("rehearsal") == "true"
        val beats = mutableListOf<String>()
        fun hold(title: String) {
            if (!rehearsal) return
            phone.waitForIdle()
            beats.add("${android.os.SystemClock.elapsedRealtime()},$title")
            android.os.SystemClock.sleep(3400)
        }
        launch()
        phone.onNodeWithText("Face to face").performScrollTo()
        hold("start")
        tap("Face to face")
        hold("ask")
        phone.onNodeWithContentDescription("WITNESS, తెలుగు (Telugu)").performClick()
        phone.onNodeWithText("हाँ, मैं तैयार हूँ").performClick()
        phone.onNodeWithText("వారు కాల్ చేస్తామన్నారు.").assertIsDisplayed()
        hold("offer")
        phone.onNodeWithText("जवाब नहीं मिला").performClick()
        phone.onNodeWithText("స్పందన లేదు.").assertIsDisplayed()
        hold("failed")
        phone.onNodeWithContentDescription("సాక్షి, English").performClick()
        phone.onNodeWithText("Ask another helper").performScrollTo().performClick()
        phone.onNodeWithContentDescription("सहायक, English").performClick()
        phone.onNodeWithText("Flip helper", substring = true).performClick()
        hold("flip")
        phone.onNodeWithText("I can call").performClick()
        phone.onNodeWithText("They offered to call.").assertIsDisplayed()
        hold("volunteer")
        phone.onNodeWithText("Flip helper", substring = true).performClick()
        phone.onNodeWithText("I spoke to 112").performClick()
        phone.onNodeWithText("Checking their reply…").assertIsDisplayed()
        hold("checking")
        phone.onNodeWithText("Confirm contact").performClick()
        phone.onNodeWithText("112 contact reported.").assertIsDisplayed()
        hold("reached")
        phone.onNodeWithText("Back to card").performClick()
        phone.onNodeWithText("Spoke to 112? Yes", substring = true).performScrollTo().assertIsDisplayed()
        phone.onNodeWithText("4223PCC624", substring = true).assertDoesNotExist()
        hold("card")
        tap("Check road direction")
        tap("Use Bengaluru")
        tap("Try incorrect read-back")
        phone.onNodeWithText("The directions differ.", substring = true).performScrollTo().assertIsDisplayed()
        hold("direction")
        tap("Try corrected read-back")
        phone.onNodeWithText("Both entries match.", substring = true).performScrollTo().assertIsDisplayed()
        hold("match")
        tap("Use this direction")
        tap("Show handoff QR")
        phone.waitUntil(10_000) {
            phone.onAllNodesWithContentDescription("Incident QR").fetchSemanticsNodes().isNotEmpty()
        }
        hold("qr")
        tap("Test this QR offline")
        phone.waitUntil(32_000) {
            phone.onAllNodesWithText(" px   ·", substring = true).fetchSemanticsNodes().size == 2
        }
        phone.onAllNodesWithText("Exact match", substring = true).onFirst().performScrollTo().assertIsDisplayed()
        hold("verify")
        if (rehearsal) {
            beats.add("${android.os.SystemClock.elapsedRealtime()},end")
            val directory = requireNotNull(InstrumentationRegistry.getInstrumentation()
                .targetContext.getExternalFilesDir(null))
            File(directory, "beats.csv").writeText(beats.joinToString("\n"))
        }
    }

    @Test fun challengeOpensInSavedLanguageAndCanSwitchToTelugu() {
        launch(AppLanguage.HINDI)
        tap("गलती पकड़ें  ·  3 रिपोर्ट")
        phone.onNodeWithText("क्या उन्होंने सही सुना?").assertExists()
        tap("दोनों मेल खाते हैं")
        tap("अगली रिपोर्ट")
        tap("अभ्यास पर लौटें")
        tap("తెలుగు")
        tap("తప్పు గుర్తించండి  ·  3 నివేదికలు")
        phone.onNodeWithText("వారు సరిగ్గా విన్నారా?").assertExists()
        tap("రెండూ సరిపోలాయి")
        tap("తదుపరి నివేదిక")
        tap("సాధనకు తిరిగి వెళ్లండి")
        phone.onNodeWithText("ప్రమాద సాధన").assertExists()
    }
}
