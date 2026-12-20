# SaakshiLab launch measurements

We tested `build/phone-first-1.6/Saakshi-Drill.apk` (app.saakshi.drill 1.6.0, build 7) on SaakshiLab, emulator-5580, x86_64. Installed with `adb install -r`. Boot completed before measurement. An initial cold launch (TotalTime 8586 ms, PSS 87898 KiB) preceded the recorded repetitions.

For each of five repetitions, `adb shell am force-stop app.saakshi.drill` preceded `adb shell am start -W -n app.saakshi.drill/.DrillActivity`; then `dumpsys meminfo app.saakshi.drill` captured total PSS immediately after launch. Home was pressed and the same start command brought the existing task forward. See [the raw measurements](raw.txt) for command output.

| Repetition | Cold TotalTime ms | PSS KiB | Return-to-task WaitTime ms |
|---|---:|---:|---:|
| 1 | 4484 | 88155 | 207 |
| 2 | 4056 | 89055 | 371 |
| 3 | 4359 | 88019 | 444 |
| 4 | 3261 | 88767 | 136 |
| 5 | 3083 | 89689 | 111 |

Across those five launches, median cold start time was 4,056 ms. Median PSS was 88,767 KiB (86.7 MiB), and median time to bring the existing task forward was 207 ms. Android reported UNKNOWN launch state and no TotalTime for the return-to-task measurements. They cannot establish warm startup latency. Force-stop produces a cold process start but does not clear OS caches or application data. Measurements are from one emulator on one host, without controlled host load or startup stabilization, and do not predict physical-device performance. The timing exercise used only launch and Home.


## Reproduce the separate 21-test run

With the matching Drill app and test APKs installed, run this on a dedicated Android test device.

    adb shell am instrument -w app.saakshi.drill.test/androidx.test.runner.AndroidJUnitRunner

The [complete run](drill-suite.txt) on SaakshiLab passed all 21 tests in 139.469 seconds. It used the default runner arguments. The sign and QR tests use bundled photos and in-memory images. No camera, phone line or participant took part.
