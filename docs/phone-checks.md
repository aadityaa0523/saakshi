# Phone validation

Use a stationary test bench, fictional data, a spare arm64 Android phone, and a second phone with a general QR reader. Do not stage crashes, drop a phone, make real emergency calls or send messages to uninvolved people. Do not grant SMS access during drills. The live ride and witness paths can leave the app through the dialler. Practice cannot.

## Local gates

Run `bash ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest`. On Windows use `.\gradlew.bat` in place of `bash ./gradlew`. Confirm the generated APK's signature with the Android SDK's `apksigner verify --verbose`. The `-p checks test` task runs the shared logic and ride lifecycle tests without an Android SDK. Its test count overlaps with Android.

Tests exercise synthetic trace decisions, the original measurement time of repeated GPS speeds, an earlier stop followed by impact, invalid fix ages, delayed drops, the accuracy shown on a witness card, timestamp continuity, stale and inaccurate GPS, cancellation and expiry races, duplicate numbers, multilingual card rendering, QR encode/decode, hospital proximity, incident export selection, record parsing, guide branches and model fallback logic. JVM tests cannot measure background survival or camera quality.

### Automated practice walkthrough

The [Compose tests](../app/src/androidTest/java/app/saakshi/PracticeFlowTest.kt) mount the isolated practice screen. They make no calls and request no permissions. Run them on a **dedicated test emulator** with arm64 support. Use the device serial reported by `adb devices`. The example targets the prepared Windows laptop.

```powershell
adb -s emulator-5580 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5580 install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s emulator-5580 shell am instrument -w -e class app.saakshi.PracticeFlowTest,app.saakshi.OpticalTransferTest,app.saakshi.HardwareReadinessTest,app.saakshi.PhotoReadingTest app.saakshi.test/androidx.test.runner.AndroidJUnitRunner
```

- Run both bundled recognizers on the same [eight Indian sign photos](validation/signs-1.5.md). On the first photo choose a line, switch scripts, try a blocked value, edit the Hindi draft and make a practice QR. Check that changing photos clears the prior approval. With capture enabled, pull `photos.csv` from the app’s external files directory.
- Hide the landmark or DIGIPIN and direction. Verify the practice shortcuts and reference text disappear. Enter an incorrect direction or change the last code digit. Compare, edit and verify the old feedback clears. Exercise Hindi and Telugu code entry too.
- Open the six scenarios. Select **Pothole**, check that the list closes, then start **Hard braking**, stop it and check the selected scenario stays on the button row.
- On a narrow portrait display at normal type size, check both Hindi reply buttons before scrolling. The test measures each button’s visible height. At least 48 dp must be available. Each half scrolls independently when the content is taller than its panel.
- At 160% font scale, volunteer, report no answer and reach **Ask another helper**. Close the card and finish practice.
- Use ML Kit to check English, Hindi and Telugu QR images with and without GPS at 640 and 320 px. Compare the full string and verify that six altered reference directions produce a mismatch. [Raw results and limitations](validation/README.md).
- Take the same report from a Hindi-speaking helper and Telugu-speaking witness through a failed attempt, another helper, a confirmed conversation, a reversed direction, the corrected read-back and the actual QR test. Pass `-e rehearsal true` to the test runner for intentional pauses while recording. The test code never starts a recorder.
- In **Face to face**, switch the helper to English and flip their side. Decline, try another helper, simulate no answer and retry. Check that a claim of contact requires a second confirmation before the card changes. Finish the drill and verify that the next one starts empty.
- Leave the helper in Hindi and change the witness to Telugu. Volunteer in Hindi. Return to the card and verify that the contact field in Telugu is still unknown.
- Cancel the first replay. Take the next one through the sample sign, confirm the recognized text and turn off simulated GPS. Check a wrong landmark, a reversed direction and a corrected repeat. Confirm that the old code is absent from the visible QR message. Finish practice.
- Start in Hindi, answer a challenge, go back, switch to Telugu and answer another challenge. The test uses the visible labels, so a missing translation or unreachable button fails the run.

Add `-e capturePractice true` before `-e class` to save the sample screens and QR results in the test app’s external files directory. This option captures the isolated practice screen on the dedicated emulator. Leave it off for routine tests.

The [workflow](../.github/workflows/verify.yml) builds both APKs and runs unit, lint, signature, alignment and laptop checks. The emulator walkthrough is a separate device check. Its results do not establish real-world accuracy.

## Device matrix

Record phone model, Android build, package version, date, language, data state, thermal status, orientation and outcome per case. Start with the actual prototype phone and repeat on iQOO 16 if selected. Try a small display and large system type. **All device cases below need a physical run.**

| Case | Action | Expected result |
| --- | --- | --- |
| Fresh install | Open with Wi-Fi and mobile data off. Decline all optional access. | Practice and witness entry work before onboarding. No call, message or microphone prompt on launch. |
| Face to face | Have each person select a language. Flip one side, increase system type size and test TalkBack. Refuse, retry, volunteer and change a mistaken answer before confirming. | Both users can reach the controls. Neither a volunteer nor a single tap indicates contact. No dispatch status is inferred. |
| Launcher shortcut | Long-press the app icon on a supported launcher and open the witness shortcut on an unlocked test phone. Repeat with the screen locked. | It never bypasses device security, places a call or requests permission on entry. Record any launcher that hides the shortcut. |
| Direction read-back | In practice select Bengaluru. Try an incorrect read-back, fix the direction, change one code character, then choose the correct read-back. | A valid code with the wrong direction is rejected. A different code is rejected separately. An exact repeat never confirms dispatch. |
| GPS loss | With no location available, use witness entry. Skip the fix. Add a landmark and an optional direction. | No coordinates or DIGIPIN. The place clue and direction remain readable and the QR contains no prior coordinates. |
| Lost fix during a handoff | Confirm a practice sign, tap **Practise without GPS**, then choose a destination. Try a different landmark and reverse the direction separately. Restore the practice GPS. | A matching destination cannot hide a changed landmark. A matching landmark cannot hide a wrong direction. Restoring GPS brings back code comparison without carrying over previous answers. |
| Witness guide | Switch between English, Hindi and Telugu, choose a question, return and edit observations. | Fixed text in the chosen language. No request for model download, microphone, name, contact or sign-in. |
| Signal order | Replay all six synthetic scenarios. Try Stop, Back, cancel, skip and repeat. | Only the possible-crash trace enters countdown. No real siren, real dialing, SMS or persistent practice record. |
| Sign recognition | Use the fictional sign cold, then five warm runs. Tap a wrong suggestion, correct it, then try Cancel. | Measure each time. Only confirmed text enters the card. A failed read leaves manual entry available. |
| Witness entry | Decline GPS. Repeat with location off, coarse only, then precise. Test camera denial, a busy camera, glare and a blank wall. | Calling stays available. A fresh position is labeled as the helper’s. An unavailable position stays unknown. Camera closes after one frame or cancellation. |
| Shared phone | Confirm a landmark and change language and all answers. Rotate. Use Back and reopen the QR. | Answers stay consistent within the card. No prior card appears after exit. No contacts, health profile, transcript or record key in the public QR. |
| Two phones | Scan in English, Hindi and Telugu without data using a general QR reader. Try low brightness, poor focus and a reader without UTF-8 support. | Data matches the on-screen text where supported. Read aloud if scanning fails. Practice warning remains visible. |
| Poor access | Deny notifications, disable the crash channel or allow approximate location only. Return from settings after changing access. | Monitoring stays blocked until required access is available. The user can still rehearse. |
| Motion interruption | On an instrumented bench, inject a late fix, motion gap and loss of speed accuracy. Resume valid input. | The previous stillness interval cannot finish an alert. No location becomes zero speed by default. |
| Alarm | In a controlled build with contact dispatch stubbed, test screen lock, notification-only access, silent mode, Do Not Disturb and a blocked dialler. | Check countdown visibility, vibration, fallback text and cancellation. Dialler launch must never imply someone answered. Do not press Call. |
| Language and access | Enable TalkBack and 200% font scaling. Try Hindi and Telugu on a narrow device and in landscape. | Read the primary actions, check answer labels and selected states, and verify scrolling reaches every control. Log untranslated settings and any clipping. |
| Voice | Test with no model files, denied mic and an interrupted download. Provision the optional files separately and repeat with noise and silence. | No voice command sends, cancels or supplies free-form treatment. Use the buttons if recognition fails. |
| Private data | Lock during a private record view, switch tasks, unlock, reopen, scan an unrelated QR, then use a deliberately edited test copy. | No private fields shown on lock. Scanner releases on exit. Verification failure is visible. Original record stays intact. |
| Transport | Test outside Hyderabad, a pass-by, a long fix gap and continuous proximity during explicit transport. | No proximity claim outside the distance and time checks. Never infer admission or treatment. |
| Interruption | Stop the process and reopen. Switch orientation during practice and while the sign reader is busy. | A stopped service is never presented as active. Rehearsal may need a restart. No late result can silently confirm a landmark. |
| SIM | In a test harness, compare no SIM, missing default, denied SMS and a simulated carrier rejection. | No automatic retry or delivery claim. No contact details in lock-screen errors. |
| Power | Compare matched idle, monitoring and drill intervals on the same phone, brightness and route conditions. | Report duration, temperature, battery delta, CPU, frame timing, peak memory and observed failures. State measurement uncertainty. |

## Collect measurements responsibly

Use Android Studio Profiler or the following read-only queries on a consenting test phone. Use only a test account and synthetic records. Do not publish raw logs with identifiers or locations.

```sh
adb shell dumpsys meminfo app.saakshi
adb shell dumpsys gfxinfo app.saakshi framestats
adb shell dumpsys battery
adb shell dumpsys thermalservice
adb shell dumpsys activity services app.saakshi
```

Cold and warm OCR latency, manually corrected words, time to an accurate handoff and battery drain require observations. Leave them unreported until measured. A synthetic detector pass rate cannot be converted to sensitivity or lives saved.

## Local validation on 20 December 2026

See the [1.6.0 layouts and test logs](validation/README.md) and the [1.5.0 results](validation/signs-1.5.md) for recognition, package and read-back checks. The original 1.4.0 runs below remain a historical baseline.

The 1.4.0 Android debug build passed 89 unit tests. The 84 tests in the standalone Kotlin suite overlap with these. The grid tests include two reference examples, grid boundaries, displayed-coordinate rounding, invalid input and 10,000 seeded coordinate-to-centre round trips. Lint reported 0 errors and 11 warnings. Ten concern available dependency updates and one concerns ChromeOS ABI coverage. One additional hint suggests reporting shortcut usage. The build does not add that usage report. The debug APK passed signature verification and the 16 KiB alignment check.

[All eleven instrumented tests](validation/field-1.4.md) passed on build 1.4.0 on SaakshiLab, an Android 14 virtual phone with arm64 translation and a 720 × 1560 display. They covered a refusal, an unanswered call, independent language selection, flipping the helper side, protecting the contact status, clearing practice, cancellation and replay, ML Kit on the sample sign, direction correction without GPS, practice QR rendering and Hindi and Telugu challenge controls. A separate emulator check verified shortcut registration and opened the witness screen directly with its intent. The shortcut did not place a call or request location on entry. Launcher behavior on iQOO hardware still needs a device test.

In an earlier manual run on the same emulator, practice opened with no profile or permissions. The three-report exercise accepted a correct pair, flagged character 6 changing from C to 9, then caught the opposite direction. ML Kit returned both Lake Gate 7 and Exit 24 in 4,251 ms on first use and 815 ms on the next read. The landmark stayed unconfirmed until selection. These are single observations on a laptop emulator with the camera and audio disabled. They do not measure performance on iQOO hardware.

Run `npm test --prefix laptop` after building the laptop runtime. Seventeen UI and observer tests cover the paired pilot schedule, invalid rows, a timeout across reload, corrected false reports, early stops, correct paired outcomes, the two-person conversation, response ordering, edits during OCR, a failed confirmation, stale coordinates, a second guess, malformed log data and a correction without GPS. The suite then starts its own loopback server. Its 260 assertions cover all nine witness and helper language combinations, local assets, request restrictions, missing speed, a missed impact with the threshold raised, invalid place clues, caller roles, hazards, read-back outcomes and QR content in three languages with and without a fix. The six default synthetic detector cases matched their specified outcomes. ZXing checks digital equality. Camera scans require a separate check. Use `node laptop/verify.mjs` to repeat the API and asset checks against the running demo.

In the laptop browser, volunteering in Hindi left contact unconfirmed in English. An unanswered attempt prompted the witness to ask another helper. The fresh attempt reset the conversation. Flipping the helper side kept the witness text upright.

In the laptop browser, we confirmed **Exit 24 toward Bengaluru** with GPS off. The report contained neither a grid code nor coordinates. The simulated caller repeated Hyderabad. After we corrected the direction, entering Exit 25 failed the second check. Replacing it with Exit 24 completed the exercise and recorded one wrong attempt. This synthetic log entry is not participant data.

Browser walkthroughs exercised the Telugu card with GPS and the Hindi fallback with a manually entered exit. One initial English sign read took 939 ms including worker startup on the laptop. This is a software check on a synthetic image. Mobile ML Kit performance and field legibility require separate tests. The training log contains test runs if the simulator has been exercised.
