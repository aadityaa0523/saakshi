# Can a third person repeat the handoff?

Open [the offline drill](../Saakshi-offline.html) in a browser. This exercise uses fictional information. A participant can leave at any time. It neither contacts emergency services nor saves answers.

1. Have one reader offer to call and then report no answer.
2. Choose **Flyover check**. Pick the upper road, pass the phone, then pick the lower road.
3. Press **Check recall**. The dialog hides the original report. Describe what happened to the next reader. They can change languages at any step.
4. Try an incorrect answer. After three replies the next reader sees which details were reported differently. The screen never awards points for speed.
5. The expected answers here are **No answer reported**, **No agreement or no check** and **Toward Bengaluru**. Read the QR report after the review.
6. Start over. This time tap **I spoke to 112** and then **Helper left** before the second confirmation. The correct call response becomes **Contact unknown**. Repeat after a confirmed reply and observe the difference. A person reporting contact cannot establish dispatch.

**Try a sample handoff** runs a separate example. It never edits the original practice report. An in-progress question can be dismissed. Opening the check starts a new attempt. The browser exercise is separate from the Android APKs.

## What the score means

The score counts recalled details in this fictional exercise. Scores are neither stored nor sent. The direction is fixed in this training fixture. Repeated performance cannot be used as an unbiased measure of improvement. The page cannot guarantee that the next reader is a different participant.

In a supervised pilot, give different participants the two roles. Use a separate observer for errors and missed handoffs, and alternate the order of paper and phone rounds. Do not use the three-question score as a substitute for actual observed performance.

## How we checked the browser exercise

A clean Android build passed 93 JVM tests. The laptop checks included 21 interface and observer tests plus 260 runner and asset assertions. The generator compared the original Kotlin scenarios with all 63 language and phase combinations, 16 road-choice pairs and 60 practice reports. ZXing recovered each embedded PNG as the exact UTF-8 text in the report. No physical camera was used.

Chrome exercised four CSS viewport sizes. The harness tested all nine language pairings, seven call phases, nine complete road pairs and 120 recall runs at each size. It included changing languages mid-quiz, abandoning the road check after one answer, correcting a claim and losing a helper. A completed sample left the active exercise unchanged. The larger text run changed the root font size, which differs from the system font settings on a physical handset.

| CSS viewport | Base font | Screens | Road pairs across languages | Recall attempts |
| --- | --- | --- | --- | --- |
| 320 × 640 | 16 px | 63 | 81 | 120 |
| 390 × 844 | 16 px | 63 | 81 | 120 |
| 360 × 740 | 24 px | 63 | 81 | 120 |
| 1280 × 850 | 16 px | 63 | 81 | 120 |

To reproduce, build the [laptop runner](../../README.md#run-without-a-phone), run `node tools/build-pocket.mjs --check` and then `node tools/recall-test-page.mjs`. Open the generated HTML in Chrome. The page title reports PASS or FAIL, the actual viewport and test counts. Use responsive mode and reload for each size. The harness is separate from the distributed drill. CSS targets were inspected at 47 pixels or larger for rounding tolerance, with a 48 pixel design target. This is a layout check, not an accessibility certification. Test actual assistive technologies and review the translations with native speakers before field use.

Reference material includes [Android touch target guidance](https://developer.android.com/guide/topics/ui/accessibility/apps), [WCAG 2.2 target size](https://www.w3.org/WAI/WCAG22/Understanding/target-size-minimum.html) and the [Ministry of Home Affairs description of ERSS](https://www.mha.gov.in/emergency-response-support-system-erss). Saakshi has no dispatch integration or government endorsement.
