# What can a phone tell us about a fall?

Saakshi 1.6.0 · 20 December 2026 · JVM replay, JDK 21

**The phone can stop while its rider keeps going.** We assigned two stories to exactly the same sensor stream. In one, the rider fell with the phone. In the other, the phone slipped off the bike. Both started the countdown in every replay. These inputs alone cannot distinguish the stories. That is why the interface says “possible crash,” allows cancellation and gives a witness a separate way to start a report. A rider separated from their phone may be unable to cancel.

## Results

Each row below represents 50 possible alignments of GPS updates with motion samples. [All 16 rows in CSV](round2-detector.csv) include the number of suspected events, cancellations and countdowns. Each timing is the simulated interval from impact to the **start** of the countdown. It excludes the subsequent 30-second check-in and any attempt to reach a person.

| Synthetic input | Countdown starts | Time after impact |
| --- | ---: | ---: |
| Rider and phone stop together | 50/50 | 11.00–11.98 s |
| Only the phone stops, with identical motion | 50/50 | 11.00–11.98 s |
| Impact at 12 km/h followed by a stop | 0/50 | — |
| A bump with continued riding at 30 km/h | 0/50 | — |
| Hard braking without a large impact | 0/50 | — |
| Speed reaches zero 4.90 s after impact | 6/50 | 14.90–15.00 s |
| Speed reaches zero 5.02 s after impact | 0/50 | — |

**Why only six?** The detector needs a speed reading below 3 km/h within five seconds of impact. For a stop at 4.90 s, just six offsets produce a reading in time, from 4.90 through 5.00 s at 20 ms intervals. A slightly later GPS update misses the window. The 12 km/h impact also misses because the detector requires a prior speed above 15 km/h.

**What happens when evidence disappears?** A two-second motion gap, a frozen GPS reading and unavailable speed each cancelled all 50 pending suspicions. This guards against counting missing readings as stillness. It can also suppress an alert after a real crash. Continued rotation and resuming the ride each cancelled all 50 suspicions as well.

## How to reproduce

The [Java runner](../../tools/DetectorMatrix.java) invokes the [same Kotlin detector](../../app/src/main/java/app/saakshi/core/CrashDetector.kt) used by Android. From the repository root with JDK 21 and the Kotlin 2.3.20 command-line compiler on your path, run these two commands on Windows, macOS or Linux.

```sh
kotlinc app/src/main/java/app/saakshi/core/CrashDetector.kt app/src/main/java/app/saakshi/core/SeverityEstimator.kt -include-runtime -d detector-replay.jar
java -cp detector-replay.jar tools/DetectorMatrix.java
```

If you have already [built the laptop simulator](../../README.md#run-without-a-phone), use its compiled classes instead.

```sh
java -cp "laptop/.runtime/lib/*" tools/DetectorMatrix.java
```

The runner prints CSV and fails if the event counts or countdown timings change. Passing means the detector still exhibits the documented behavior, including the known misses and false alarms. We reproduced the CSV both from the laptop simulator's JAR and from a separate compilation of the two Kotlin source files.

## Scope of the test

The runner creates a fresh detector per replay. The reference stream starts at 30 km/h, delivers a single 7 g sample at time zero and steps down to zero speed one second later. The angular speed drops from 3 to 0.03 rad/s at the stop. Each scenario changes selected inputs. Motion samples arrive every 20 ms. Speed is measured once per second, and each motion sample carries the age of the last reading. We move the first post-stop GPS fix from 0 to 980 ms after the stop in 20 ms increments.

The 800 runs are deterministic variations of 16 scripted scenarios, including an intentionally identical pair. There were no riders, physical sensors, emergency calls or messages. These results do not measure crash accuracy, false alerts per kilometre, phone latency or emergency response time.
