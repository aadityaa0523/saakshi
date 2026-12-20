# Android evidence

**Latest Round 2 build** · [Read the Firebase physical phone results](physical-devices.md) · [Check all 21 Android 16 emulator tests](bench-round2/api36.txt) · [Test the flyover disagreement and review the QR measurements](flyover.md) · [Verify APK hashes and test counts](round2-package.txt)

The sections below preserve earlier runs, screen sizes and package hashes for comparison.

## Saakshi 1.6.0 on a phone-sized screen

**What happens if the phone falls but the rider stays upright?** The [detector replay report](round2-edge-cases.md) tests 16 synthetic scenarios at 50 GPS timings each. It documents a false alert, a low-speed miss and a stop near the detector's timing limit. These tests cannot measure real crash sensitivity.

### Reproduce the Android results

The following files come from the [full Android test run](android-ui-1.6.txt) on 20 December 2026. They use a virtual Android 14 phone. The speed figures in the detector report are simulated. The recognition times here are emulator measurements.

| Question | What happened | Evidence |
| --- | --- | --- |
| Did the sign reader suggest the expected place? | On six bilingual photos, 4 of 6 Latin and 5 of 6 Devanagari targets appeared somewhere in the suggestions. Across two control photos the reader returned no suggestions in four attempts. | [16 readings](photos-1.6.csv) and [test method](../../app/src/androidTest/java/app/saakshi/PhotoReadingTest.kt) |
| Can the camera model mislead someone? | The station photo returned NEW DELHI GS. Try photo 3, inspect the crop, then reject or correct the draft. A warning and a synthetic phone number also test how the app handles irrelevant text. | [Synthetic sign checks](hardware-readiness-1.6.csv) and [photo credits](../../app/src/main/assets/licenses/Indian-signs.txt) |
| Did a second software reader recover the full report? | All 12 generated QR images matched across three languages, two image widths and two GPS conditions. No camera or second handset took part. | [QR image results](qr-matrix-1.6.csv) |
| What if the image is damaged? | The reader recovered the tilted and low-contrast images, flagged the damaged example as unreadable and rejected a changed direction. | [Four stress cases](optical-transfer-1.6.csv) and [test method](../../app/src/androidTest/java/app/saakshi/OpticalTransferTest.kt) |

To repeat these tests, use the [phone checklist](../phone-checks.md) with synthetic data. Run the test APK with `-e capturePractice true` on a dedicated test device to export CSVs. The exercise never needs an emergency call.

[Browse all 12 Android screenshots offline](../android/preview.html) by opening the gallery from a local checkout. The [earlier rider illustration](../android/saakshi-road-1.5.png) is archived here and excluded from the current APK.

| Full app | Practice only | Small display |
| :---: | :---: | :---: |
| <img src="../android/home-1.6.png" width="205" alt="The 112 call guide and practice entry are separate"> | <img src="../android/drill-1.6.png" width="205" alt="The selected scenario and Run this drill are visible together"> | <img src="../android/small-face-1.6.png" width="205" alt="The helper can see both Hindi replies without scrolling on the narrow phone"> |

On SaakshiLab, an Android 14 emulator at 300 dpi, the first compact layout cut off the lower edge of the Hindi replies. The revised layout adapts the heading and spacing to the height of each half. Both choices now fit before scrolling. Each half has its own scroll indicator when more information is available. The [regression test](../../app/src/androidTest/java/app/saakshi/PracticeFlowTest.kt) measures at least 48 dp of visible height for each reply at standard type size. The suite also checks recovery with text at 160%.

| Run | Result |
| --- | --- |
| [Full app at 720 × 1560](android-ui-1.6.txt) | 16 practice, reading and handoff checks passed. The [scenario selector](../android/chooser-1.6.png) keeps the selected simulation after stopping. |
| [Drill at 600 × 1126](drill-ui-1.6.txt) | The same 16 checks and one additional launch, permission and recreation test passed. See [practice](../android/small-practice-1.6.png) and the [two-language handoff](../android/small-bilingual-1.6.png) at 320 dp wide. |
| [Package verification](apk-verification-1.6.txt) | Both apps and both test APKs passed signature and alignment checks. Both apps contain the artwork, eight photos, credits and both offline readers. Drill requests zero permissions. |
| [Laptop simulator](laptop-1.6.txt) | 20 UI and observer tests plus 260 API and asset assertions passed. The responsive screens were inspected at 360 × 800 and 1366 × 900. |

The two Android runs share tests. The screenshots show a virtual device and synthetic practice data. The handoff checks used no real calls or messages. Physical iQOO hardware, outdoor readability and participant outcomes remain untested.

## Earlier Android builds

[Open the 1.5.0 sign photo results, hidden-answer checks and build measurements](signs-1.5.md)

[Open the 1.4.0 handoff, offline and display checks](field-1.4.md)

## Original walkthrough and launch baseline · 1.3.0

20 December 2026 · SaakshiLab · Android 14 emulator · 720 × 1560 · arm64 translation · Windows laptop

[Watch the 60-second Android recording](Saakshi-walkthrough.mp4) · [See the original screen](../android/qrcheck.png) · [Run the checks](../phone-checks.md)

The footage shows a scripted Compose test of the actual practice route. The pauses, English captions and crop are for legibility. It contains no emergency calls, live GPS fixes or participant results. The footage is silent. The team presentation is separate.

## Did the report survive a change of reader?

ZXing wrote an image of the practice report. ML Kit independently read that image at 640 and 320 pixels. The test compared every character with the full expected message, including line breaks, non-Latin text and the warning. It repeated this for English, Hindi and Telugu with a fictional position and with no position.

- All **12 of 12** combinations matched on the default build. [Every observation and elapsed time](qr-matrix.csv).
- For each of the six 640-pixel images, the test changed the expected road direction. All **six** comparisons returned a different-text result. This checks mismatch handling. The reader cannot determine which road direction is true.
- [The test code](../../app/src/androidTest/java/app/saakshi/PracticeFlowTest.kt) also runs the in-app **Test this QR offline** button. This uses the display width and half that width, so its pixel counts vary with layout. It appears only in practice.
- Each timing includes bitmap resizing and reader preparation in a single run. No camera, glare or second handset was involved. Timing on a physical phone is unknown.

## Can a reviewer reproduce it?

Use a dedicated test device and follow the [install and test commands](../phone-checks.md). Add `-e capturePractice true` before `-e class` for the optional report. Pull it with `adb -s emulator-5580 pull /sdcard/Android/data/app.saakshi/files/qr-matrix.csv`. Substitute the serial from `adb devices` if different.

[Seven tests passed](android-ui.txt) on the default debug build. These include independently selectable scripts, a rejected call, a second helper, no GPS, the reversed direction, a QR handoff and 160% font scaling. They reuse some steps. Their elapsed time is automation runtime. It cannot measure how quickly a person understands the screen.

## What did startup cost?

[Five process-cold launches](launch.csv) on the default debug build took **2,065–3,997 ms** with a median Android `TotalTime` of **3,701 ms**. Three seconds after launch, median proportional set size was **110,707 KiB**. These are observations from the test laptop. The OS caches were retained between runs. Background activity and hardware translation affect these numbers.

To repeat on an idle dedicated emulator, run the following five times. The first command stops the existing app process. Never use it during a ride. Record Android’s launch state, TotalTime, WaitTime and the TOTAL PSS value.

```powershell
adb -s emulator-5580 shell am start -S -W -n app.saakshi/.MainActivity
Start-Sleep -Seconds 3
adb -s emulator-5580 shell dumpsys meminfo app.saakshi
```

## Smaller transfer for reviewers

The same debug code was built with `-PcompactApk=true`. This compresses native libraries for transport. Android extracts them on install. The APK decreased from 125,739,126 to 85,938,509 bytes, a 31.7% reduction. Both packages passed signature verification and the SDK alignment check. Only arm64 is included.

The compact APK passed [the same seven tests](compact-android-ui.txt), including all six wrong-direction comparisons. The [12 image comparisons](compact-qr-matrix.csv) all matched. [Five cold starts](compact-launch.csv) ranged from 3,452 to 4,521 ms with a median of 3,998 ms. Median proportional set size was 111,402 KiB. The two runs used different host loads and were collected sequentially. They cannot isolate a packaging effect. The recording above used the original package.

## What remains unmeasured?

A companion handset must scan the QR under real conditions. A field reviewer should check physical motion sampling and false countdowns per monitored kilometre, vibration, sunlight, battery, OEM power restrictions and TalkBack. A facilitator can use **Training log → Paired pilot** with the [card](../practice-card.md) to test what people understood. No adoption, clinical result or response-time benefit has been established.
