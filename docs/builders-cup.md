# Saakshi for the iQOO Builders Cup

**Registered track — Open Innovation.** Saakshi turns a crashed rider’s phone into a guide for the stranger who stops. The rider can be unable to speak. The next person can read a sign, tell a caller where traffic is heading and catch a wrong direction before information passes on. The caller needs no account, data connection or copy of Saakshi to read a text QR.

The signed-in organizer portal confirmed Round 2 and the locked track on 19 December 2026. The Round 1 idea centred on assisting a stranger after a possible two-wheeler crash. Lead with that moment. The new demonstration tests a failure that sending coordinates alone leaves open.

## The test that makes the decision visible

In a fictional divided-road scene, the helper sees **Lake Gate 7** and traffic toward **Bengaluru**. A second person repeats the exact DIGIPIN but says **Hyderabad**. The directions disagree. Correct them, switch languages and show that the confirmed details travel in the QR. Repeat without GPS on the laptop. The witness now needs a landmark. The app cannot determine the correct carriageway automatically. In a live incident, call from safety first and leave anything unknown blank.

The project implements the [India Post DIGIPIN](https://www.indiapost.gov.in/digipin) grid offline in Kotlin. It works with coordinates on both Android and the laptop. The grid is an open standard developed with NRSC, ISRO and IIT Hyderabad. Its roughly four-metre cells describe the supplied fix. The position itself could be much less accurate. Keep the coordinates, landmark and spoken direction available. There is no assumption that a 112 or 1033 operator can decode it.

## Why start with a Hyderabad delivery fleet?

| Evidence | How to use it |
| --- | --- |
| [MoRTH, Road Accidents in India 2025, Table 4.4](https://morth.gov.in/backend/documents/uploaded/Road%20Accidents%20in%20India%202025.pdf#page=105) reports 88,070 two-wheeler users killed out of 184,769 road deaths, or 47.7%. The 2024 count was 81,780. | A 7.7% year-on-year increase makes this group important to study. None of these counts estimates preventable deaths. |
| [MoRTH, Tables 2.11 and 6.4](https://morth.gov.in/backend/documents/uploaded/Road%20Accidents%20in%20India%202025.pdf) reports 30,255 two-wheeler deaths among 67,644 national-highway deaths and 3,367 reported accidents of all types in Hyderabad in 2025. | The highway figure is a subset of the national count. The city figure is accidents across modes. Neither measures wrong-side dispatches. Test that hypothesis with trainers. |
| [MoRTH on the 1033 helpline](https://www.pib.gov.in/PressReleasePage.aspx?PRID=2310140&lang=1&reg=19) reports about 15,000 calls a day across categories and discusses multilingual response and location capture. | Ask a corridor operator to review the order of location, marker and direction. Do not call public lines for a demonstration. |
| [Eternal’s safety reporting](https://www.eternal.com/investor-relations/impact/health-safety-and-wellbeing/) says 52,140 delivery partners were trained as emergency first responders by January 2025. | Propose a short refresher exercise to an Eternal or Zomato fleet safety lead. Their training reach is evidence of a relevant audience. It is neither demand for Saakshi nor an agreed pilot. |

## What the submission actually needs

The public [registration and Round 2 form](https://iqoobuilderscup.reskilll.com/portal/#signup) lists **20 December 2026 at 23:59 IST** for the lead to submit five links. Registration closed on 15 December. Check the signed-in dashboard and organizer messages for changes. Test access in a signed-out browser. Do not expose keys, real incidents, personal contact data or unrelated projects.

| Required link | Acceptance check |
| --- | --- |
| Prototype | An arm64 Android phone can install and open the APK. No sign-in or download is needed for practice. |
| Demo video | Use a YouTube, Loom or Drive link to show the working prototype. The 102-second walkthrough records Android emulator screens. It shows call outcomes and a flyover disagreement. Never place a test call to 112. |
| Team video | A distinct 60–120 second video with every member. Explain who you are and why you chose this problem. |
| Code repository | GitHub or GitLab, public or accessible to organizers by the deadline. Check a fresh build against the same code as the APK. |
| Pitch deck | Viewable slides or a hosted PDF. Label the prototype, measured outcomes and proposed pilots separately. |

The form also allows an optional note of up to 1,000 characters on setup and limitations. Links should be viewable as requested by the form. No links have been submitted here. The product demonstration and the team introduction are separate deliverables.

The [terms, sections 4–6](https://iqoobuilderscup.reskilll.com/terms/) require original work within the event window, licensed and attributed third-party components, and a build presented on iQOO 16 at the final. The fetched Git history begins December 15. Preserve that history, credit all contributors and distinguish the initial prototype from Round 2 changes. Commit dates alone cannot establish eligibility. Confirm any ambiguity with the organizer. The final is a 30-hour event in Bengaluru on December 26–27, with a build freeze.

## Design against the [published scoring](https://iqoobuilderscup.reskilll.com/)

| Prototype criterion | Points | Evidence to put in front of judges |
| --- | ---: | --- |
| Technical merit and feasibility | 35 | Run all six motion cases through the shared detector. Increase the threshold to 8 g to show the missed positive. Show offline OCR, explicit confirmation, missing GPS, grid checks and QR decode results. |
| Innovation | 20 | Give a second helper the right code and wrong direction. Demonstrate why a witness must check both. Repeat with a landmark alone. The phone supplies offline sign recognition and a guide in three languages. |
| Business viability | 20 | One delivery hub, a named budget owner, a costed pilot and an explicit decision rule below. |
| Phone readiness | 15 | Review [physical Drill results](validation/physical-devices.md). Repeat on the full app with mobile data disabled and offline voices missing. Use the card with a second phone and denied permissions. |
| Team video | 10 | Use 60–120 seconds. All three members appear. One explains why a stranger hesitates, one shows the phone’s decision and one proposes how to measure handoff errors. |

Round 1 weights innovation, mobile relevance, feasibility and impact at 25 each. The final gives 30 to the working iQOO 16 build, 20 to AI and phone use, 10 to HackTracker performance and integrity, 15 to innovation and track fit, 15 to business viability and 10 to pitch. Any Android phone is allowed for the prototype. Finalists use the provided phone. Measure battery, thermal state, CPU, memory, GPU, frame behavior and model activity honestly. No inspection or manipulation of HackTracker is needed.

## What similar products change about the idea

| Reference | What it already offers | Decision for Saakshi |
| --- | --- | --- |
| [REALRIDER SOS](https://realrider.com/) | Validates a possible motorcycle crash and relays information to emergency services in supported markets. | A countdown or GPS link alone is weak differentiation. Make the next human action visible and leave dispatch unconfirmed. |
| [Tez Rakshak](https://tezrakshak.com/) | Markets accident detection and alerts to a connected ambulance network in India. | Demonstrate the part that works when the caller has no mobile data, no account and no connected ambulance contract. |
| [112 India](https://play.google.com/store/apps/details?id=in.cdac.ners.psa.mobile.android.national) | A national emergency app with existing public response pathways. | Use a normal, user-controlled call. The helper can read the card to the operator even when a second phone makes the call. |
| [Google Personal Safety](https://support.google.com/pixelphone/answer/7055029?hl=en-in) | Combines phone-based emergency features and supported-device crash detection. | Show the two-wheeler context, bystander-only entry, three-language handoff and failure behavior. Avoid claims of being first. |

These are public product descriptions. They do not establish comparative outcomes, exclusivity or competitor performance.

## Integration options, in order of value

1. **Use 112 today.** A [Ministry of Road Transport and Highways briefing](https://www.pib.gov.in/PressReleasePage.aspx?PRID=2238637) describes how the public can request an ambulance and information on designated hospitals through ERSS. The app can open the dialler and show a readout. No dispatch API access was verified. A call, SMS submission or nearby map entry cannot confirm dispatch, hospital admission or cashless coverage.
2. **Run a supervised drill with a trainer.** [SaveLIFE Foundation](https://savelifefoundation.org/our-work/partner-with-us/) is a potential review and training partner. Ask a qualified trauma clinician and Hindi and Telugu speakers to review the wording separately. The [Red Cross first-aid overview](https://www.redcross.org/take-a-class/first-aid/performing-first-aid/first-aid-steps) and [head and spinal injury guidance](https://www.redcross.org/take-a-class/resources/learn-first-aid/head-neck-spinal-injury) informed conservative prompts. They do not constitute clinical review or endorsement.
3. **Explore an enterprise handoff.** [RED.Health](https://www.red.health/solutions/enterprise) advertises integration of enterprise SOS triggers and reporting, including delivery fleet support. Request a sandbox, an approved test recipient, prior consent rules and written response semantics. First test a dispatcher reading a synthetic card. Later, with a contract, test a minimum payload of report time, location source, confirmed landmark, observations and a deduplication ID. Keep retry and acknowledgement distinct from dispatch. No partner endpoints, tokens or live transmissions are in this build.
4. **Review highway workflows with an operator.** The [MoRTH highway incident management SOP](https://www.morth.gov.in/sites/default/files/circulars_document/SOP%20for%20IMS%20on%20NHs%20entrusted%20with%20State%20Govts_UTs_090221%20%281%29.pdf) describes 1033 and control-room escalation. Ask a corridor operator how it identifies carriageway, direction and kilometer markers. Test the wording with staff on a closed course before considering an additional route. Preserve one clear 112 action.
5. **Keep administrative evidence separate.** The [Rah-Veer scheme](https://morth.nic.in/sites/default/files/Scheme-Guidelines-on-RahVeer.pdf) has an official eligibility and verification process. A personal signed timeline cannot replace police or hospital records. No government enrollment, payment, reporting or proof of award is implied.

No partnership has been arranged. No one has been contacted.

## A pilot that can disprove the value proposition

[Open the printable fleet trial proposal](../tools/fleet-pilot.html).

A delivery fleet safety lead in Hyderabad is the proposed buyer. The rider and witness features remain free in this hypothesis. Offer instructor-led drills, staff training and aggregated completion reports. Exclude live rider tracking, contact lists and individual risk scores.

- Recruit 24 consenting adults in 12 pairs across English, Hindi and Telugu. Each pair tries a printed bilingual card and Saakshi in randomized order, with matched fictional scenes swapped between groups. Use a mock operator; never call public lines or use real contact lists.
- Start timing when the scene is shown. Stop when the mock operator correctly repeats location, landmark and direction and distinguishes known from unknown observations; stop at 90 seconds otherwise. Record premature contact reports even if corrected later. Use the [observer exercise](../tools/field-drill.html) for coded observations, and the manual worksheet in the [trial proposal](../tools/fleet-pilot.html) for road, direction and level. A second reviewer may score shuffled coded observations without the method key; these are observer entries, not transcripts. The original observer knows the method. Keep the key separate.
- Count a wrong location when the first repeat gives an incorrect road, direction or level; unknown or omitted details are incomplete, not automatically wrong. Count every timeout and every attempt, including failures, in each method's denominator. Compare false-contact, wrong-location and timeout counts out of all attempted pairs per method. Compare median times only among pairs completing both rounds correctly within 90 seconds. Continue only if fewer pairs report contact prematurely, wrong locations and timeouts do not increase, and the paired-completer median time falls by at least 20%. If there are no paired completers, timing is inconclusive. Stop for unsafe instruction, unintended external action or privacy disclosure. These are proposed thresholds, not results.
- For the speed threshold, use the same pairs who completed both rounds correctly. Calculate a median for each method. Divide the difference between the paper median and the app median by the paper median. If the paper median is zero, the percentage is undefined. The observer tool’s median of individual differences is a separate statistic.
- Test willingness to pay for a 50-rider induction session. A sample quote of ₹10,000 against a hypothetical ₹6,000 trainer, travel and support cost leaves ₹4,000 before overhead. Ask three safety leads for budget, procurement owner and a paid follow-up. Revise or reject the price if no one commits. Do not present these numbers as revenue, market size or validated demand.

A successful drill would support a usability claim only. Crash sensitivity, care outcomes and time to clinical intervention require different studies.

### What to measure after the drill

Use a separate consented, non-alerting ride study for the Round 1 false-alarm target. Record total monitored kilometres, unknown-speed gaps and independently reviewed false countdowns. Report 1,000 × false countdowns / monitored kilometres with the actual numerator and denominator. A cancelled countdown by itself does not establish a false positive. Measure time to first help only with an agreed definition and independent observation. The laptop training log measures corrected role-play handoffs and excludes abandoned attempts. The facilitator must tally those separately.

### Claims to keep precise

The offline sign reader needs human confirmation. The language buttons and fixed-script questions work without speech models. Optional speech models require prior provisioning. Android may require a notification tap on the lock screen. The signed private event log can demonstrate integrity under its included key. A nearby hospital marker alone cannot prove admission or treatment. The [ministry’s Rah-Veer explanation, section 6.4](https://www.pib.gov.in/PressReleasePage.aspx?PRID=2209837&lang=1&reg=1) describes a ₹25,000 incentive with eligibility and verification requirements. Saakshi cannot approve an award, validate a claim or certify a rescuer. Avoid unverified claims of fraud prevention, exclusive features, OEM preinstallation or lives saved.
