# Saakshi Drill on physical Android phones

On 20 December 2026, we sent the **permission-free practice build** to Firebase Test Lab. Two phones completed all 21 checks. The Pixel 9 exposed a failure while Espresso was setting up the screen tests. Only the four image-processing tests passed there. Firebase showed the OnePlus run as queued when last checked. It contributes no checks to the result.

| Physical phone | Android | Checks passed | Duration reported by Firebase |
| --- | --- | ---: | ---: |
| Pixel 5 | 11 · API 30 | 21 / 21 | 45 s |
| Galaxy A14 5G | 15 · API 35 | 21 / 21 | 61 s |
| Pixel 9 | 16 · API 36 | 4 / 21 | 17 s |
| OnePlus 11 5G | 14 · API 34 | Queued | — |

The [CSV](device-results.csv) transcribes the console results. Each row is one execution in portrait with the US English device locale. The times cover the tests, including any failures. They do not measure app launch time or how quickly a person can get help. The separate Robo exploration passed on a Pixel 5. It used a different procedure and is excluded from the 21-check totals.

## What ran

The [practice tests](../../app/src/androidTest/java/app/saakshi/PracticeFlowTest.kt) exercise a helper who leaves, an offer without confirmation, mismatched roads, switching languages and large text. The suite also checks the Drill entry point and uses images to exercise sign recognition and QR decoding. A test can pass when a sign reader misses a target if it recorded that result as expected. See the [measurements and limitations](README.md).

The cloud runs used synthetic scenarios and bundled images. We did not test an iQOO handset, the full ride app, emergency calls, live GPS or motion, a second phone camera, outdoor use, or participant comprehension in these runs. For the full app see [the separate Android emulator run](round2-package.txt). For a supervised drill see [the trial worksheet](../../tools/fleet-pilot.html).

## Android 16

Firebase reported 17 failures in the 16 practice screen tests and one Drill launch test on the Pixel 9. In `aHelperCanDeclineRetryAndConfirmWithoutAnyRealCall`, Espresso reported `NoSuchMethodException: android.hardware.input.InputManager.getInstance []` through `Espresso.onIdle`. It failed before the intended UI behavior could be checked. A failure at this point cannot establish whether those screens work on that phone.

[AndroidX Test release notes](https://developer.android.com/jetpack/androidx/releases/test) document Espresso 3.7.0’s switch from reflective input-manager access to a system service. The [updated test packages](bench-round2/instrumentation-refresh.md) use Espresso 3.7.0 and AndroidX Test runner 1.7.0. With the original Drill app installed, all 21 tests passed on an Android 14 emulator in 154.141 seconds. Only the instrumentation dependencies changed. The [Android 16 emulator run](bench-round2/api36.txt) also passed 21/21 in 166.611 seconds with the same app and refreshed test package. A separate launch check with the original test package passed on this emulator too. This comparison cannot establish what caused the difference between the emulator and the Pixel 9. The original physical results above remain unchanged. A physical Android 16 rerun with updated test dependencies is still needed.

## Provenance

- The [instrumentation matrix](https://console.firebase.google.com/project/saakshi-drill/testlab/histories/bh.3ca3faaa609fcf3e/matrices/7448338267606857736) started at 20:57 IST. The [Robo matrix](https://console.firebase.google.com/project/saakshi-drill/testlab/histories/bh.3ca3faaa609fcf3e/matrices/5481273088336259591) started at 20:47 IST. The console requires project access. The CSV and summary can be read without signing in.
- The [original signed builds](round2-package.txt) were Saakshi Drill 1.6.0 (7) and its matching instrumentation APK. The hashes below identify what ran on Firebase, before any change to the test dependencies.
- `Saakshi-Drill.apk` SHA-256 `b6111ac05860c25f7655e72f7015e4174cd100563fb9bd9da42e3f678f11b924`
- `Saakshi-Drill-test.apk` SHA-256 `b78529d9296be257a19db45832bf2253c1647100cd59d1b6830bfdb242d2294a`

To repeat with the current test code, build both APKs together with `gradlew.bat :drill:assembleDebug :drill:assembleDebugAndroidTest`. Use the [local test procedure](bench-round2/method.md) on a dedicated Android device. Record both hashes and keep the new run separate.
