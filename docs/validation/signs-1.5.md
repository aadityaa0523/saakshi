# When the phone reads the sign wrong

Saakshi 1.5.0 · 20 December 2026 · Android 14 emulator · SaakshiLab · arm64 translation on x86-64

**Try photo 3.** In Saakshi Drill select **Read a real sign**, then **Next photo** twice. Choose English and **Read on this phone**. Our run returned `NEW DELHI GS`. Compare it with the sign. Tap the suggestion to inspect the pixels, correct it to `NEW DELHI`, and check the resulting practice QR. The Hindi reader found `नई दिल्ली` on this photo. Switching scripts clears the old draft. Rejection, correction and human approval are part of the exercise.

| Choose a line | Inspect the letters | Try a wrong direction |
| :---: | :---: | :---: |
| <img src="../android/real-sign-1.5.png" width="230" alt="Selected Latin text on the original metro sign"> | <img src="../android/read-hindi-1.5.png" width="230" alt="The selected Hindi crop above the correction field"> | <img src="../android/blind-1.5.png" width="230" alt="The correct landmark with a reversed direction triggers a warning"> |

The two photo screenshots use [Ashish itct’s metro sign](https://commons.wikimedia.org/wiki/File:Rajdhani_Park_metro_st._sign_board.jpg) with a highlight or crop. These screenshots are available under [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). The app includes the [original credits](../../app/src/main/assets/licenses/Indian-signs.txt).

## How often was the expected line available?

Six bilingual photos each have one target per script. The Latin reader found **4 of 6** and the Devanagari reader found **5 of 6**. Of the 12 targets, eight appeared first and one appeared farther down the list. **Seven of the nine hits** also had other suggestions, some nonsensical. The two control photos produced no suggestion on four checks. No target or photo ID is supplied to the [reader](../../app/src/main/java/app/saakshi/ui/screens/SignReader.kt).

Each target appeared in at least one script on these six photos. A person has to select the other script and read the result. There is no automatic translation, verification of a location, or inference of the traffic direction.

| Commons source | Latin target and result | Devanagari target and result | Credit |
| --- | --- | --- | --- |
| 1 · [metro](https://commons.wikimedia.org/wiki/File:Rajdhani_Park_metro_st._sign_board.jpg) | Rajdhani Park · found · 1838 ms | राजधानी पार्क · found · 1179 ms | Ashish itct · [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/) |
| 2 · [highway](https://commons.wikimedia.org/wiki/File:Road_sign_in_Madhya_Pradesh_01.jpg) | INDORE · found · 892 ms | इन्दौर · **miss** · 902 ms | Bernard Gagnon · [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0/) |
| 3 · [station](https://commons.wikimedia.org/wiki/File:New_Delhi_railway_station_board.jpg) | NEW DELHI · **miss** · 892 ms | नई दिल्ली · found · 1123 ms | MikeLynch · [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0/) |
| 4 · [terminal](https://commons.wikimedia.org/wiki/File:Anand_Vihar_Terminal_-_Signboard.jpg) | ANAND VIHAR TERMINAL · found · 893 ms | आनन्द विहार टर्मिनल · found · 997 ms | Kool Nerd 123 · [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/) |
| 5 · [junction](https://commons.wikimedia.org/wiki/File:Delhi_Junction_railway_station_board.jpg) | DELHI JN · found · 805 ms | दिल्ली जंक्शन · found · 956 ms | Ravi Dwivedi · [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/) |
| 6 · [oblique](https://commons.wikimedia.org/wiki/File:New_Delhi_railway_station_board,_India.jpg) | NEW DELHI · **miss** · 1001 ms | नई दिल्ली · found · 1048 ms | Ravi Dwivedi · [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/) |
| 7 · [warning](https://commons.wikimedia.org/wiki/File:%27go_slow%27_Traffic_sign_-_Bangalore.jpg) | No place · none · 624 ms | No place · none · 589 ms | Pappinupappi1001 · [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) |
| 8 · [curve](https://commons.wikimedia.org/wiki/File:Road_signs_of_villages_in_India.jpg) | No place · none · 639 ms | No place · none · 465 ms | Billjones94 · [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/) |

[All suggestions from the offline run](small-photos-1.5.csv) · [Standard display run](photos-1.5.csv) · [Targets and measurement code](../../app/src/androidTest/java/app/saakshi/PhotoReadingTest.kt)

- The table reports the **600 × 1126 offline run**. Across all 16 reads the median was **897.5 ms** with a range of **465–1,838 ms**. Each measurement includes recognizer creation, processing and filtering after loading the image. The order was fixed, Latin first. Repeated checks can benefit from caching. The displayed timing in a screenshot is from a separate UI test.
- Targets were transcribed before the first measurement. “Found” means a whole line matched among at most four suggestions after cleaning, Unicode normalization, case folding and decimal digit normalization. The English output `NEW DELHI GS` and the angled `NEW DELR Js` both count as misses. On the highway photo, recognizing another town still misses the selected Indore target. We kept the initial Hindi transcription for that distant board.
- This is a small, selected photo exercise. Several images are station signs from Delhi. The [filter](../../app/src/main/java/app/saakshi/core/SignClue.kt) explicitly blocks “go slow” and other common warnings. The controls cannot establish a general false-positive rate. Real camera shake, night glare, new scripts and personal text require further testing. Telugu has manual entry and interface support only for this feature.
- The automated photo test checks that both readers run and produce at least one match each. Its pass status does **not** mean every sign matched. Read the CSV to see every incorrect line.

## Can a caller copy the answers?

From **Face to face**, return to the card and choose **Check road direction → Hide answers for caller**. The destination, landmark or DIGIPIN and shortcut answers disappear. Feedback waits for both entries and the Compare button. Editing either answer clears feedback. A match checks spelling only. Free translations, aliases and differently worded directions can still disagree.

The [UI tests](../../app/src/androidTest/java/app/saakshi/PracticeFlowTest.kt) entered Lake Gate ७ and Hyderabad, corrected the direction to Bengaluru, and repeated a DIGIPIN with one changed character in Hindi and Telugu. They also changed a sign draft, checked rejection of a phone number and confirmed that the next photo starts fresh. The [small screen](../android/small-blind-1.5.png) and [photo layout](../android/small-real-sign-1.5.png) were exercised with no network.

## Reproduce the run

1. Build both matching debug APK pairs with the [build commands](field-1.4.md#two-installable-builds). Use the [instrumentation commands](../phone-checks.md) on a dedicated test device. For the permission-free build use `app.saakshi.drill.test/androidx.test.runner.AndroidJUnitRunner` without a class filter.
2. Include `-e capturePractice true` before the runner name for local captures. Retrieve the CSV from `/sdcard/Android/data/app.saakshi/files/photos.csv` or the corresponding `app.saakshi.drill` directory. Keep each new run separate.
3. For a laptop review of this recorded run, execute `node tools/build-sign-review.mjs`. Open `build/phone-first-1.6/Saakshi-signs.html` offline. The [generator](../../tools/build-sign-review.mjs) embeds the same eight photos and reports every candidate. External credit links only open if selected.

## What the build passed

- [All 16 Drill checks](drill-ui-1.5.txt) passed. The 15 shared tests overlap with the full app. The extra case checks actual activity launch, requested permissions and activity recreation after losing touch with a helper. The [Drill photo output](drill-photos-1.5.csv) matched all candidate strings and outcomes in both full-app runs. Timings differed.

- [15 full-app practice tests](android-ui-1.5.txt) on the 720 × 1560 emulator and [the same 15 repeated offline](small-offline-1.5.txt) at 600 × 1126 with Wi-Fi off and no active network. Camera, microphone, SMS and both location permissions were denied before and after the offline run.
- [12 QR images matched](small-qr-matrix-1.5.csv) across three languages, two fix states and two widths. The [damaged image was unreadable](small-optical-transfer-1.5.csv) and the changed direction compared unequal. [Five generated sign targets matched](small-hardware-readiness-1.5.csv) and the phone-number control was rejected.
- The compact full app is **89,364,192 bytes**. Drill is **28,926,694 bytes** and requests zero permissions. Both APKs contain the Latin and Devanagari model files. All eight photos and the credit file were byte-checked in both APKs. [Signatures, alignment and hashes](apk-verification-1.5.txt) cover both apps and their matching instrumentation packages.
- 91 Android JVM tests passed, including an overlapping 86-test standalone Kotlin suite. Lint found zero errors, 11 warnings and one hint for the app, and one warning for Drill. The laptop checks passed 20 UI and observer tests plus 260 API and asset assertions. The observer tests use simulated records, never participant results.

## What remains unproven

No physical handset, optical camera transfer, real call, clinical decision or human outcome was tested. The [next device protocol](field-1.4.md#physical-device-run-still-needed) and [paired trainer exercise](../../tools/field-drill.html) address different questions. A handset run measures compatibility. A consented pilot could measure whether people make fewer mistakes.
