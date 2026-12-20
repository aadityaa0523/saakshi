# Same map pin, two different roads

Imagine a rider under a flyover. Someone looking down from the top calls for help. Both locations share the same map pin. Can two people describe the rider's road without copying each other's answer?

## Try it in a minute

1. Open **Try a crash drill** on Android, start the permission-free **Saakshi Drill** app or open the saved [offline practice file](../Saakshi-offline.html) in a browser. Use a fictional scene and stay in practice.
2. Open **Flyover check**. Choose **On the flyover** for the rider. Pass the phone. The second reader makes a choice with the first answer hidden.
3. Choose **Below the flyover**. The app leaves the road level unknown. Open the handoff QR and change the language. Check that the disagreement persists.
4. Repeat with **Below the flyover** twice. The card shows the two entries agree. Try **I can’t tell** or stop halfway. Neither can establish an agreement.
5. In the Android **Face to face** drill, report that a helper reached 112, then select **Change reply**. **Keep report** preserves the earlier answer. **Mark unsure** clears the reported contact and caller. A correction changes the card only. It cannot cancel a call.

| First choice | Different answers | Same answer |
| --- | --- | --- |
| <img width="215" alt="Road level choices" src="../android/flyover-start.png"> | <img width="215" alt="The road level stays unknown" src="../android/flyover-conflict.png"> | <img width="215" alt="Both entries indicate the lower road" src="../android/flyover-match.png"> |

The check is optional. The phone cannot verify the people, the road or a dispatch. It never derives a road level from GPS or sensors. Only the outcome appears in the handoff. One person can enter both answers. The exercise tests whether the software preserves uncertainty.

## What we measured

| Check | Result | How to repeat |
| --- | --- | --- |
| Road-level rule | All 16 pairs of above, below, unsure and missing covered. Only two equal, definite entries produce a level. | [Rule tests](../../app/src/test/java/app/saakshi/core/FlyoverTest.kt) |
| Android report text | 30 combinations across three languages, live and practice modes and five outcomes. | [QR tests](../../app/src/test/java/app/saakshi/handoff/RelayQrTest.kt) |
| Android software reader | ML Kit matched all 15 original reports. It flagged all 15 comparisons where only the **expected** road level changed. Each pair used the same 960-pixel QR. Median time across 30 reads was 205.5 ms, with a range of 164–918 ms. | [Raw observations](flyover-qr.csv) and [reader test](../../app/src/androidTest/java/app/saakshi/OpticalTransferTest.kt) |
| Offline browser drill | 63 bilingual screen states and 16 road-level pairs verified. A [separate reader](../../tools/VerifyPracticeCards.java) decodes all 60 saved PNGs and compares each to the corresponding report from the shared Kotlin logic. | Run `node tools/build-pocket.mjs --check` with the [build prerequisites](../../README.md#build). |
| Android builds | 93 JVM tests, 20 full-app emulator tests and the [complete 21-test Drill suite](bench-round2/drill-suite.txt) passed. Both apps and both test APKs passed signature and alignment checks. Drill requests zero permissions. | [Package identities, digests and run logs](round2-package.txt) and [phone checklist](../phone-checks.md) |
| Laptop trainer | 21 tests and 260 API and asset assertions passed. | Run `npm test --prefix laptop` after setup. |

The QR renderer checks decoded text against the original before display and can retry with another QR mask. If no image passes, the readable text remains available. As a negative control, we exchanged the first two valid PNGs in a copy of the offline file. The verifier rejected the first card. These checks catch rendering and packaging mistakes. They cannot authenticate a report. The detailed QR comparison counts here come from emulator images in memory. We also ran the [Drill suite on physical phones](physical-devices.md) using saved images. We have yet to measure second-camera reliability, glare, field latency or what readers remember.

See the [five emulator startup measurements](bench-round2/method.md) and the [browser recall checks](recall.md).

## How to test the idea with people

Use the [observer](../../tools/field-drill.html) to compare a printed card with the phone for the missing-helper scenario. Record premature contact reports and incomplete attempts, including timeouts. With consent, import the completed pairs and choose **Save shuffled observations**. Give only that export to an independent reviewer. **Save trainer key separately** links the random IDs to the trial methods. Keep the key and the original exports private. A new import generates new IDs. Clearing the page does not delete saved downloads.

The observer can see the method during the exercise. Only the later reviewer can be blinded. This is a proposed comparison with no participant results. Testing whether people choose the right road would require a separate exercise with a known correct level.
