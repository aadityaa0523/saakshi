# What happens if the volunteer walks away?

Saakshi 1.4.0 · Android 14 emulator · 20 December 2026

## Hand the judge the top half

1. In **Saakshi Drill**, tap **Face to face**. In the full app, start from **Try a crash drill**. Both halves carry a practice warning. Do not make a call.
2. Use English on both sides for this first pass. Let the helper tap **I can call** and then **I spoke to 112**. Stop before the second confirmation. Ask the witness what evidence they have.
3. On the witness side, choose **Helper left**. The pending confirmation disappears. The new status is unknown. It would be equally misleading to record a successful conversation or a failed call.
4. Select **Ask another helper**. This time, let the helper choose **I can call → No answer**. Ask a third helper to report and confirm a conversation. Return to the card. The witness can still see the two earlier setbacks. Nobody has confirmed dispatch.
5. Repeat with Hindi on one side and Telugu on the other. Flip the helper half if you are opposite each other. The scene facts stay the same when language changes.

| A shared screen | A later contact report with earlier setbacks |
| --- | --- |
| <img src="../android/bilingual-1.4.png" width="245" alt="A Hindi-speaking helper volunteers. The Telugu-speaking witness can report a missing helper."> | <img src="../android/history-1.4.png" width="245" alt="A reported conversation follows a lost helper and an unanswered call. Dispatch remains unconfirmed."> |

[The smaller screen](../android/small-bilingual-1.4.png) puts the recovery action above the explanation so it is immediately reachable.

The counters describe taps in this conversation. They never count automatically detected calls or unique people. They are scoped to the current handoff, clear after manual changes to caller or contact, and stay out of outgoing QR and SMS text. The manual report also requires a second confirmation for a new positive answer.

## What the laptop actually measured

[Normal display](android-ui-1.4.txt) · [Small offline display](small-offline.txt) · [QR matrix](small-qr-matrix.csv) · [Optical controls](small-optical-transfer.csv) · [Sign report](small-hardware-readiness.csv)

- The full app ran the same 11 tests twice. The first configuration used a 720 × 1560 display. The second used 600 × 1126 at 300 dpi, about 320 × 601 dp before system bars. Both used the same Android 14 emulator with arm64 translation. They do not represent two devices.
- In the second run, Android reported airplane mode on and no default network before and after. Camera, microphone, precise and approximate location and SMS grants were absent. The emulator display and connectivity were then restored.
- The sign test generated five English clues with variations in angle, colour or size. The bundled recognizer returned all five expected lines. A sixth sign containing a phone number produced no usable clue. These are synthetic samples with a small, fixed vocabulary. The in-app flow still requires a person to confirm any landmark.
- Twelve QR combinations cover three languages, two sizes and two GPS states. Six deliberate direction changes must disagree. The separate pixel test rotates and resamples the QR, reduces contrast, obscures two finder patterns and compares against the wrong direction. These checks do not measure a physical lens, glare, distance or another phone.
- An interrupted volunteering sequence, a manual report left unconfirmed and a fresh drill were exercised on the practice UI. The tests never place calls. Neither connected emergency services nor response times are measured here.

## Two installable builds

Use JDK 21 and Android SDK 36. Both targets use arm64 and Android 10 or newer. The commands below build debug packages for testing. The first build needs network access to download dependencies.

```powershell
.\gradlew.bat -PcompactApk=true :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug
.\gradlew.bat :drill:assembleDebug :drill:assembleDebugAndroidTest :drill:lintDebug
```

| Device | App APK | Matching test APK |
| --- | --- | --- |
| Full Android prototype | `app/build/outputs/apk/debug/app-debug.apk` | `app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk` |
| Shared training device | `drill/build/outputs/apk/debug/drill-debug.apk` | `drill/build/outputs/apk/androidTest/debug/drill-debug-androidTest.apk` |

The tested full APK is 86,831,666 bytes. The training APK is 27,317,395 bytes, **68.5% smaller** for transfer. These figures describe signed debug APKs, not installed footprints. The full version was built with compact JNI packaging. Both pairs passed signature and alignment checks. The smaller build requests **zero permissions** in Android’s installed package, including no internet, SMS, GPS, camera or microphone permission. This applies only to the Drill package.

[Training run](drill-ui-1.4.txt) · [Package checks and SHA-256 hashes](apk-verification-1.4.txt). The training run includes the same 11 shared tests plus one real activity launch and recreation test. Do not add those overlapping cases together.

The [training module](../../drill/build.gradle.kts) builds the actual practice screens from a fixed selection of the full app’s Kotlin and assets. It has a separate application ID and enters directly into practice. No live ride service, rider profile store, SMS sender, location adapter or model downloader is included. Its [entry-point test](../../drill/src/androidTest/java/app/saakshi/drill/DrillLaunchTest.kt) checks requested permissions and recreates the activity after the first helper is lost.

## Physical-device run still needed

Use an isolated project with confirmed free quota. [Firebase Test Lab](https://firebase.google.com/docs/test-lab/android/instrumentation-test) accepts the matching app and instrumentation APK. Choose **Instrumentation**, select the **Drill** pair and a physical arm64 phone running API 29 or higher. Leave the class filter empty to include the launch test. Use one locale and portrait orientation. Do not run a random crawl on the live app. Record the provider result, exact model, OS, APK hashes and failure logs. Check the [current allowance](https://firebase.google.com/docs/test-lab/usage-quotas-pricing) before trying a second model. Uploading a pair transfers both APKs to the provider.

A green device run would establish compatibility with that device and test configuration. It cannot replace a separate camera transfer or [consented observer exercise](../../tools/field-drill.html) with [the same bilingual prompts](../practice-card.md). No participant outcomes or commercial commitments are claimed.
