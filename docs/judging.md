# Saakshi | Open Innovation

## A 100-point evidence checklist for Round 2

Start with [two witnesses at the same map pin](validation/flyover.md). Ask the judge to enter a different road level, then switch languages and check what survived in the QR. The same page explains the limits of this test and how a separate reviewer can assess the missing-helper drill using shuffled observations.

The [iQOO Builders Cup rubric](https://iqoobuilderscup.reskilll.com/) sets the weights below. The organizers give the higher technical score priority in a tie. The checks are our test plan. Only the reviewers award points.

[View the recorded Android drill](validation/Saakshi-walkthrough.mp4) · [Inspect the measured results](validation/README.md) · [Rehearse the team presentation](team-video.md) · [Read the field story](field-story.md)

| Criterion | Weight | What a reviewer can verify now | What would close the gap |
| --- | ---: | --- | --- |
| Technical merit and feasibility | 35 | Run six motion cases, vary one threshold, [read a real sign in two scripts](validation/signs-1.5.md), inspect a miss, correct the draft, compare road directions offline, then decode the exact QR text. [Tests](phone-checks.md) include a missing fix, invalid codes, duplicate numbers, scene hazards and cancellation. | Test the full ride flow on physical hardware. Report cold and warm latency, scan failures, battery draw and false countdowns per monitored kilometre with a denominator. |
| Innovation | 20 | Hand the other half of the phone to a judge. Flip it and ask them to reply in a second language. Let a volunteer claim success, then tap **Helper left** before confirmation. Recover with another volunteer. Contrast that with an explicit unanswered call. Choose **Hide answers for caller**. Have them repeat the correct landmark with the wrong direction from memory. [Compare other projects](competitors.md). | Compare with a static bilingual card and record incorrect assumptions about contact, wrong-side errors and timeouts. |
| Business viability | 20 | The [pilot](builders-cup.md) identifies a fleet safety lead, a 24-person usability study, a proposed paid session and a stopping rule. The [observer tool](../tools/field-drill.html) compares paired rounds against a printed card. It separates false contact reports, missing observations and timeouts. It only compares times when both methods succeed. | Obtain a buyer interview, written budget feedback and a supervised pilot. No traction or partnership is implied. |
| Phone readiness | 15 | Read the [Firebase Test Lab results for Drill](validation/physical-devices.md). Install the Android APK and launch a rehearsal with no setup. Let two people use the same glass from opposite ends. Check the local sign reader without a camera and the location fallback without GPS. Test the witness shortcut separately. | [Check the offline run](validation/signs-1.5.md). Retest on a physical Android 16 phone and use a second camera for scans. Check lock screen behavior, large fonts, background process death and the target iQOO device. |
| Presentation on the team video | 10 | Show what each person owns. One member explains the moment the rider cannot answer, one demonstrates the mistake, and one explains how to measure correction. | A separate 60–120 second video with all team members is still required. This guide earns no presentation credit by itself. |
| **Available** | **100** | **Lead with a working phone and a judge making a decision.** | Keep limitations visible. |

## The first minute

Use [One phone, two strangers](field-story.md) for the spoken hook and the full demonstration. Give the judge the helper role. Keep both practice warnings visible.

| Time | What to show | What it establishes |
| --- | --- | --- |
| 0–10 s | Open **Try a crash drill → Face to face**. Give one person Hindi, the other Telugu. | No permission prompt or account. |
| 10–25 s | Turn the helper's half and let the judge volunteer. | Their reply reaches the witness in the other language. Contact is unknown. |
| 25–40 s | Simulate no answer. Ask someone else. | A failed call has a next step. |
| 40–55 s | Simulate an operator conversation. Confirm the report and return to the card. | A person must report contact. The app cannot verify dispatch. |
| 55–60 s | Point to Lake Gate 7 and Bengaluru. Ask what happens if only the direction is wrong. | Introduce the separate read-back check. |

These are rehearsal targets. Use the actual time the device needs. The separate prototype demo should also show the 8 g miss, no GPS and a physical second-phone receipt when possible.

## Let the judge challenge the app

Give the judge a choice of eight photos in **Read a real sign**. For a deliberate failure, open photo 3 in English. On the test emulator the draft added two letters to NEW DELHI. Tap the draft, compare it with the magnified text, correct it, and inspect the QR message. Try the Hindi reader on the same photo. The reader makes suggestions. A destination on a sign cannot establish the witness’s location.

For a second challenge, return from **Face to face** to **Check road direction**. Select **Hide answers for caller** before passing the phone. Say “Lake Gate seven, toward Bengaluru”. Ask the judge to reverse the city first. The mismatch must appear only after they press Compare. The result says nothing about whether a call went through.

## A buyer can test the idea before buying

For the first session, open **Training log → Paired pilot** in the laptop simulator. Compare [the volunteer and call outcome](field-story.md) with a [static bilingual card](practice-card.md). The browser assigns both attempts and exports [the paired worksheet](face-pilot.csv). Record the witness’s first and final answers separately. Keep this experiment separate from the location exercise below so practice on the same sign does not inflate the result.

For the separate missing-helper exercise, use the [observer tool](../tools/field-drill.html) for 12 consenting pairs. Keep exports from different sessions separate. Each file contains both rounds for one pair. **Compare completed pairs** accepts up to 12 files and rejects duplicate IDs or conflicting scores. A missing file remains absent. Keep withdrawals separate and honor requests to erase records. The observer sees the method, so this exercise is unblinded.

### A separate experiment for location accuracy

Start with 24 consenting adults in three languages at one Hyderabad hub. Each performs two role-play tasks, one using their usual approach and one with Saakshi. Rotate task order and scene assignment independently. Put an incorrect direction, a copied code error and a correctly repeated location into equal-sized groups. The three-item in-app challenge is a demonstration. Use separate scenarios for any actual comparison. Never recruit on a live roadside.

A trainer records one row per attempt using [the pilot sheet](pilot-template.csv). Use anonymous pairs and elapsed seconds. Mark incomplete at 90 seconds. Count first-pass errors and uncorrected errors separately. Publish the number of pairs, both completion rates, errors by type and paired times for completed attempts. Inspect every timeout before drawing conclusions. The log export cannot recover abandoned attempts. Keep a separate facilitator tally. Stop for an unsafe action or a disclosure.

At a **hypothetical** ₹10,000 per 50-person induction, the price is ₹200 per participant. Assumed trainer, travel and support costs of ₹6,000 leave ₹4,000 before overhead. At ₹8,000 cost this falls to ₹2,000. At ₹10,000 cost none remains. Test an actual quote with three budget owners. Do not equate fleet size with revenue.

## Submission control

The [portal](https://iqoobuilderscup.reskilll.com/portal/#signup) showed a 20 December 2026, 23:59 IST deadline. The lead submits a phone-accessible prototype, prototype demo, team video, accessible repository and pitch deck. The laptop runner is loopback-only. Submit a shareable APK link, never localhost. Check links signed out and verify installation on a clean phone. Keep release credentials, SDK caches, private data and unrelated projects out of the repository.

Final-stage weights differ. The iQOO 16 build, AI and phone use, and HackTracker account for 60 points together. Collect genuine on-device results if shortlisted. Laptop timings cannot stand in for them.
