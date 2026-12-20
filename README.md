# Saakshi · Roadside rescue

**“I’ll call” is a promise. Did anyone reach 112?**

When a rider cannot answer, Saakshi helps two strangers use one Android phone to agree on who is calling and which side of the road to describe. Each can read their own language. The app works offline for the handoff. A real call still needs a connection.

**Round 2 · Open Innovation · CONGNIVISTA**

[Try the offline drill](docs/Saakshi-offline.html) · [Watch the Android walkthrough](docs/validation/Saakshi-walkthrough.mp4) · [Check the test evidence](docs/validation/flyover.md) · [Build both APKs](#build)

**No phone handy?** Download [Saakshi-offline.html](docs/Saakshi-offline.html) and open the saved file in a browser. The entire drill works in that file, including the QR codes. It never calls or sends messages.

**Can a third person repeat the handoff?** In the saved browser drill, choose **I can call → No answer**. Have two witnesses disagree in **Flyover check**. Tap **Check recall**, pass the phone and let the next reader choose English, Hindi or Telugu. The screen hides the answers until they finish. The review shows where a person assumed contact, guessed a road or reversed the direction. [See how this is tested](docs/validation/recall.md). This exercise is available in the offline HTML file. It does not change either Android build.

**Start here on Android 10+ (arm64).** Choose **Try a crash drill → Face to face**. This practice flow needs no account, permissions or network. For a shared training device, the smaller **Saakshi Drill** build contains only practice and requests zero permissions. Both builds are signed debug APKs for evaluation. Use fictional information throughout.

[Physical phone results](docs/validation/physical-devices.md) · [Android 16 emulator, 21/21](docs/validation/bench-round2/api36.txt) · [Drill startup measurements](docs/validation/bench-round2/method.md) · [All 21 emulator checks](docs/validation/bench-round2/drill-suite.txt)

### Same pin, two roads

The rider is under a flyover. A witness standing above can give the correct map pin and still describe the wrong road. Ask two people to try **Flyover check**. Have the first tap **On the flyover**, pass the phone, then have the second choose **Below the flyover**. Open the card. It keeps the level unknown. Show the QR in Telugu or Hindi and check that the disagreement survived the language change.

| Choose the rider’s road | Two entries disagree | Try again |
| --- | --- | --- |
| <img src="docs/android/flyover-start.png" width="212" alt="Three choices indicate above, below or unsure"> | <img src="docs/android/flyover-conflict.png" width="212" alt="The report leaves the road level unknown after conflicting entries"> | <img src="docs/android/flyover-match.png" width="212" alt="Both entries now indicate the lower road, with a warning that the phone cannot verify the road"> |

The second reader cannot see the first answer during selection. Only the result goes on the public card. A match establishes agreement between entries. It cannot prove who used the phone or which road the rider is on. In a live incident the check is optional and the dialler remains available.

In our fictional Hyderabad drill, a Deaf witness reads Telugu. A passer-by reads Hindi. Each can tap their own side of the same Android phone. The witness sees the difference between an offer, an unanswered call, a missing helper and a reported conversation with an operator. Only a person can confirm contact. The app never confirms dispatch.

| Help at a crash | Practise offline | Pick a scenario |
| :---: | :---: | :---: |
| <img src="docs/android/home-1.6.png" width="228" alt="The full app opens with a 112 call guide and a separate practice option"> | <img src="docs/android/drill-1.6.png" width="228" alt="Drill opens with a night ride illustration, the chosen scenario and three practice tools"> | <img src="docs/android/chooser-1.6.png" width="228" alt="Six possible events, with Possible crash selected"> |

**Try it now.** Open **Try a crash drill → Face to face** on Android or start the [offline drill](docs/Saakshi-offline.html). Select a language on each half. Tap **Flip helper**, volunteer, then choose **No answer**. Watch the other half change. Ask someone else and make the second attempt succeed. No calls, data connection, microphone or sign-in are needed for this exercise.

[Test 800 synthetic detector replays](docs/validation/round2-edge-cases.md) · [Check the sign reader and QR results](docs/validation/README.md) · [Build the APK](#build) · [Run without a phone](#run-without-a-phone)

**A dropped phone can look like a fallen rider.** Across 50 GPS timing offsets, the same motion trace started the countdown whether the rider fell with the phone or kept riding. A 12 km/h impact never started it. Ride monitoring can only flag a possible crash. A bystander can open the witness guide directly on an accessible device.

**Hand the phone to a judge.** Return from **Face to face** to the card. Tap **Check road direction → Hide answers for caller**. Ask them to repeat “Lake Gate 7, toward Bengaluru”. Try Hyderabad instead. The correct landmark still produces a warning for the reversed direction. Changing an answer clears the result until they compare again.

**Catch the AI making a mistake.** In the Android drill, choose **Read a real sign**. Try the third photo in English. Our test returned `NEW DELHI GS`. Tap the draft, look at the enlarged letters, then correct or reject it. Try हिन्दी on the same photo. A draft needs approval before it enters a practice QR. A sign alone cannot tell you where the crash occurred.

| Find the line | Check Hindi against the photo | Catch the wrong direction |
| :---: | :---: | :---: |
| <img src="docs/android/real-sign-1.6.png" width="228" alt="English text outlined on a bilingual station sign"> | <img src="docs/android/read-hindi-1.6.png" width="228" alt="A close-up of the Hindi line appears over the editable draft"> | <img src="docs/android/blind-1.6.png" width="228" alt="A caller gets a direction warning after comparing with the hidden answers"> |

[All eight photos, three misses and timings](docs/validation/signs-1.5.md) · Station photograph by [Ashish itct](https://commons.wikimedia.org/wiki/File:Rajdhani_Park_metro_st._sign_board.jpg), [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/), shown with an outline and detail crop.

**Interrupt the handoff.** Try **I can call → I spoke to 112**. Before the helper confirms, tap **Helper left** on the witness side. The confirmation disappears, the caller clears and contact stays unknown. Ask someone else. Earlier setbacks remain visible to the witness during this session. The app keeps them out of the QR and texts.

[See the handover and offline test evidence](docs/validation/field-1.4.md) · [Run a separate missing-helper comparison](tools/field-drill.html) · [Print the bilingual card](docs/practice-card.md)

**Try to break the handoff.** In the Android drill, return to the card and open **Show handoff QR → Test this QR offline**. A separate reader checks the entire text at two image widths. The [test report](docs/validation/README.md) shows how the reader responds when someone changes the direction. This is an image test. Physical camera checks remain open.

**For a trainer.** Read the [one-page fleet proposal](tools/fleet-pilot.html). In the laptop simulator open **Training log → Paired pilot**. Use the [printed comparison card](docs/practice-card.md) and the Android drill in the assigned order. The simulator tracks premature contact reports, corrections, timeouts and early stops separately from the practice history. The separate [offline missing-helper exercise](tools/field-drill.html) can compare up to 12 paired exports, flag duplicates and retain timeouts in the denominator. A trainer can [export shuffled observations for an independent reviewer](docs/validation/flyover.md#how-to-test-the-idea-with-people) and save the method key separately. No participant results are bundled.

## The caller can repeat the right location and still give the wrong approach

| Witness | Caller repeats |
| --- | --- |
| `4223PCC624` · Lake Gate 7 | `4223PCC624` · Lake Gate 7 |
| Toward **Bengaluru** | Toward **Hyderabad** |

This is a fictional drill. Both codes are identical. Saakshi asks the witness to check the direction separately. A caller can correct the mistake before passing the report on.

When a rider cannot answer, their Android phone can guide a stranger. The witness confirms a sign, reports a road direction and marks what is still unknown. A second person can read the report in English, Hindi or Telugu or scan a plain-text QR without installing Saakshi. Local recognition and the India Post DIGIPIN grid work without mobile data. Calling or texting still needs a working connection.

**Try it in 30 seconds.** Open **Try a crash drill → Catch the mistake** on Android or **Catch the mistake** in the laptop simulator. Judge three shuffled reports. One reverses direction, another changes one character, and one is correct. The score is for that practice set only.

**Then take GPS away.** In the practice handoff, confirm the sample sign and tap **Practise without GPS**. The coordinates and code disappear from the card and QR. In **Check road direction**, select **Use Bengaluru**. Try a wrong landmark, a wrong direction and then a correct repeat. The phone checks what the caller heard. It cannot confirm an ambulance is coming.

| 93 Android unit tests | 260 laptop assertions | 6 synthetic ride scenarios | 10,000 grid checks |
| --- | --- | --- | --- |
| JVM, plus Android emulator checks in the [validation report](docs/validation/flyover.md) | Local API and assets, plus 21 UI and observer tests | One trace with five variations | Seeded coordinate round trips inside the unit suite |

> Research prototype. Detection can miss crashes or trigger false alarms. The first-aid script and translations still need clinical and native-speaker review. In India, call **112** for emergency assistance. The app opens the dialler. A person must press Call and confirm the connection.

[100-point judging checklist](docs/judging.md) · [Competitor review](docs/competitors.md) · [Public services](docs/public-services.md) · [Research and pilot](docs/builders-cup.md) · [Phone checks](docs/phone-checks.md) · [Build checks](.github/workflows/verify.yml) · [Attribution](docs/components.md)

## Inside the Android build

| Choose a language on each side | A volunteer with contact still unknown | Sit opposite each other |
| :---: | :---: | :---: |
| <img src="docs/android/face-1.6.png" width="236" alt="The helper reads Hindi and the witness reads English on one phone"> | <img src="docs/android/bilingual-1.6.png" width="236" alt="The Hindi helper volunteers and the Telugu witness still sees contact as unknown"> | <img src="docs/android/opposite-1.6.png" width="236" alt="The top half is turned toward the helper while the witness keeps reading the bottom half"> |

These screenshots show Saakshi 1.6.0 on the Android 14 emulator. The yellow half belongs to the helper. The witness can follow the reply in a different language on the dark half. [See the narrow display and test logs](docs/validation/README.md) · [Rider artwork](docs/rider-artwork.md)

## What the phone does

| Moment | Phone behavior | Human decision |
| --- | --- | --- |
| Two strangers cannot communicate by voice | **Face to face** splits one screen into independently selectable English, Hindi and Telugu halves. The helper can turn their side 180°. A tap gives haptic feedback on supported devices. | One person asks, the other replies. The helper reports a connection in two steps. The witness can ask another helper after a refusal or a failed call. |
| A hard impact | Checks prior speed, rapid deceleration and stillness. A possible crash starts a cancellable countdown. | The rider can cancel. A witness can also open a report directly. |
| A confusing location | Reads a visible English or Hindi sign locally, calculates DIGIPIN from a valid position, preserves a manual fallback. | Confirm the text. Say which way traffic is going. Never step into traffic for a better view. |
| Several people stop | Records who is calling, reported contact, number involved and visible hazards separately from the rider’s condition. | Confirm that someone actually spoke to 112. Leave uncertain answers unknown. |
| The helper cannot speak | Shows a large, location-first briefing and a QR. The live Telangana path can open a reviewed SMS draft. | Show a second helper or check the draft and send manually. Practice has no sending path. |
| Care moves to the hospital | Keeps the private incident record apart from the public QR and explains the PM-RAHAT question for 112. | Operators and hospitals confirm destination and eligibility. |

## What you can verify

| Input or action | Android, live | Android, practice | Laptop, practice |
| --- | --- | --- | --- |
| Face to face | Opens from the witness or rescue card. Returning updates the reported caller and contact status. | A synthetic handoff with a landmark and no GPS, or the current practice card. | Same Kotlin phrases, outcomes and language pairings in a browser rehearsal. |
| Motion and position | Phone sensors during a ride. A witness can request one fix. | Six synthetic scenarios. Switch off the example GPS fix on the card. | Same scenarios and Kotlin detector. Adjust the threshold and test missing GPS. |
| Sign reading | Bundled English and Hindi text recognition on one camera frame, plus manual entry | The same reader on a fictional sign and eight Indian photos | Local Tesseract on the fictional sign |
| What the caller heard | Compare a code or confirmed landmark **and** direction, optionally hiding both | Same comparison, with editable answers and errors to try | Same Kotlin comparison through a local server |
| Sharing | Review the QR or open the dialler. Automatic family SMS requires a configured ride and permission. | Practice QR. No dialler, SMS or incident record. | Practice QR and local training log. No phone permissions. |

## Practice-only Android build

On the prepared laptop, double-click **Start Saakshi Drill.cmd**. For a shared training phone, build `:drill:assembleDebug`. **Saakshi Drill** opens directly in practice, in a separate Android package. The tested 31.0 MB compact training build requests zero permissions, including no network access. It uses the same Compose screens, local OCR, QR reader and simulated detector as the main app. There is no rider registration or live emergency entry point. Keep the full **Saakshi** app for the witness and ride features. See the [latest package checks](docs/validation/round2-package.txt) and [hardware protocol](docs/validation/field-1.4.md).

## Run without a phone

To inspect the recorded Android results offline, run `node tools/build-sign-review.mjs` from the project root. Open `build/phone-first-1.6/Saakshi-signs.html` to compare each photo with both sets of suggestions. On the prepared laptop, **Start Saakshi Drill.cmd** runs the interactive Android reader.

Double-click **Start Saakshi.cmd** to open [the local training app](http://127.0.0.1:18442/). **Stop Saakshi.cmd** closes its local Java server. These launchers do not add anything to Windows startup. **Start Android Saakshi.cmd** opens the installed SaakshiLab Android 14 virtual phone, checks its name and installs the debug build on that virtual device. Close the emulator to free its memory. The emulator launcher is specific to this prepared workspace. Audio and camera input are disabled there.

The browser exercise reuses the Android Kotlin detector, state machine, DIGIPIN, handoff and fixed guide. It runs local Tesseract English on a synthetic sign. Android uses bundled ML Kit. The exercise has no phone permissions, sensor feed, dispatch, SMS or contact access. Its **Training log** keeps up to 100 browser-local practice results. Export a CSV or clear the log before a new session. Never treat repeated synthetic runs as human participant data.

For a fresh checkout, install Node 22+ and JDK 21 on PATH. The first build needs internet access. The generated runtime, models, fonts and Java libraries stay in the ignored `laptop/.runtime` directory. Stop any running copy before rebuilding.

```powershell
npm ci --prefix laptop --ignore-scripts
.\gradlew.bat -p checks test laptop
npm run check --prefix laptop
npm test --prefix laptop
npm start --prefix laptop
```

On macOS or Linux replace the second command with `bash ./gradlew -p checks test laptop`. Open [127.0.0.1:18442](http://127.0.0.1:18442/) and press Ctrl+C in the terminal to stop the server. The server listens only on this computer. The test command starts and closes a separate instance on an automatically assigned loopback port.

## Try the safe demo first

1. Open **Try a crash drill**. No setup, permissions, SIM or mobile data are required. Use **Run this drill** with **Possible crash** selected. Motion readings drive the actual detector at accelerated playback speed.
2. Cancel once. Run it again and choose **Skip to practice handoff**. Practice has a separate controller with no dialler, contact, siren or record callbacks.
3. Tap **Try offline sign reader → Read sample sign offline**. The phone runs bundled ML Kit recognition on an in-memory image of a fictional road sign. Look at the observed processing time, check a suggestion against the sign and confirm or correct it. If recognition fails, type the landmark.
4. Choose **Check road direction → Use Bengaluru → Try incorrect read-back**. The location matches but the direction differs. Try the corrected read-back and save the direction. In a real emergency this check is optional. A person can use the dialler immediately.
5. Open the bystander guide, update observations, switch to Hindi or Telugu, and show the QR. Use a second phone's general QR reader. Check the practice warning, time, location and answers. The plain text can also be read aloud. Do not call emergency services to test.
6. Repeat with a pothole, dropped phone, hard braking, lost GPS or resumed movement. These are deliberately constructed variants of one synthetic trace. They test logic only.

## Three ways in

On a supported launcher, open the app once, then long-press its icon for **Witness help**. This shortcut opens the witness card from an idle home screen. It leaves an existing report, setup screen or ride in place. Nothing is sent. The home screen also has a witness button.

| Entry | What it does | What stays off |
| --- | --- | --- |
| **I witnessed a crash** | Opens the 112 card immediately. Optionally capture one fresh helper position, add a landmark and record what you observe. | Rider profile, ride sensing, automatic messages, siren and signing |
| **Start ride** | After consent and access checks, a foreground service combines motion and reliable speed. A possible crash starts a 30-second check-in. The rider can cancel or request help early. | Camera and speech recognition during routine riding |
| **Try a crash drill** | Rehearses detector, countdown, OCR, observations and QR on the phone. | Real contacts, calls, SMS, alarms, camera capture and incident files |

The live alert can sound a siren and attempt family SMS if permission is granted. Carrier service and a default SMS SIM are required. A queued message has no confirmed delivery. The phone never infers dispatch from the dialler opening. If Android limits lock-screen access, the user can tap the crash notification.

The **public card** contains a possible incident, time in IST, position if present, confirmed place clue and three observations. It excludes the rider profile, contacts, signed log and raw model output. Anyone who scans the displayed code can retain the text. The **private record** is a separate unlocked view. Verification checks entries against the included key. It cannot establish identity, clinical facts, admission or government eligibility.

## Build

Use JDK 17 or 21, Android SDK platform 36, build tools 36.0.0 and the checked-in Gradle wrapper. Set `ANDROID_HOME` or `sdk.dir` in an untracked `local.properties`. Run from the repository root. The first build needs network access.

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

For the smaller reviewer transfer, add `-PcompactApk=true` to the Gradle command. Android extracts native libraries at install time. This option changes file packaging only. On macOS or Linux use `bash ./gradlew`. Target an **arm64-v8a** phone with Android 10 or newer. A release keystore is optional for development. Do not distribute an unsigned release build. The lightweight JVM checks need only Java and the Gradle dependencies.

```powershell
.\gradlew.bat -p checks test
```

## Design and limits

- **Ride detection** uses an impact over 4 g by default, prior speed above 15 km/h, a drop below 3 km/h within five seconds and sustained stillness for ten seconds. Stale measurements, gaps and unreliable speed interrupt detection. Missing speed accuracy pauses monitoring. The phone can move independently of its rider.
- **AI** reads Latin or Devanagari text one visible frame at a time. For Telugu, type a landmark manually. A human must check each place clue. It does not establish the crash site or infer a direction of travel. Speech search is separately provisioned and can only suggest fixed text. No generated clinical advice is presented.
- **Languages** use fixed phrases in three languages. Free text and place names stay as entered. Face to face cannot interpret sign language, translate an open conversation or verify that a helper told the truth. It needs two people who can read and use the screen.
- **Phone limits** include permission denial, camera conflicts, poor GPS, missing offline voices, Do Not Disturb, carrier coverage and manufacturer power restrictions. A process kill ends monitoring. Restart the ride deliberately after interruption.
- **Scope** is a prototype. There is no live integration with government dispatch, an ambulance vendor, police or a hospital system. The bundled Hyderabad map indicates proximity only. Treat other cities, missing entries and hospital capabilities as unknown.

The Android app lives under `app/`. Pure Kotlin models and detector logic are under `core/`, the incident state machine under `service/`, and the public card and sign reader under `ui/screens/`. The independent JVM runner is under `checks/`.
