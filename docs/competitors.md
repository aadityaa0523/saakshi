# Saakshi Roadside · Competitive review

Public evidence refreshed 20 December 2026. **Keep Saakshi as the registered name.** Use “Saakshi | Roadside rescue” as the descriptor on every demo, repository and slide. [Team Horizon also uses Saakshi](https://github.com/Dijo-404/saakshi) for a gig worker income product. It has a different track and use case.

## What the search can support

The [organizer](https://iqoobuilderscup.reskilll.com/) announced a 100-team shortlist. The signed-in portal confirmed our team. It did not show a complete competing roster with working builds. A [public GitHub search](https://github.com/search?q=%22iqoo+builders+cup%22+in%3Aname%2Cdescription%2Creadme&type=repositories) returned 227 distinct repositories on 19 December and 229 when repeated on 20 December. The refresh examined 48 README files, including 44 nonempty repositories classified as Kotlin and four other relevant projects. That set includes idea-stage documents, multiple repos for one team and unrelated matches. Follow-up queries searched public READMEs for accident, rescue, ambulance, bystander, first aid, crash detection and road safety. The comparison uses authors’ descriptions. We did not install competitors' software, infer shortlist status from keywords, or treat an undocumented feature as absent.

## One map pin can describe two roads

[SayWhere](https://github.com/rehancodes-web/SayWhere) highlights a witness on a flyover and an incident below. That example inspired our road-level exercise. We implemented a [two-reader check](validation/flyover.md) for one shared phone. It hides the first answer until the second reader chooses and carries the resulting agreement or uncertainty into a multilingual QR. The location problem is shared. We have yet to measure how often the check helps a real caller.

## The bar set by working prototypes

These are measurements reported by the authors. Track and stage vary. The comparison focuses on what we can reproduce in a demonstration.

| Project | Specific evidence | What we learned |
| --- | --- | --- |
| [Sanket](https://github.com/Archittrivediii/Sanket#results-on-real-phones-19-december-2026) | The authors now report three physical phones, a two-hop SOS in 45–50 seconds, a rejected fake reply and a locked relay still operating after 30 minutes. | This is stronger hardware evidence than Saakshi has. Our two-sided interaction works when only one person has the app. A call still needs service. |
| [VaadaCheck](https://github.com/Fushiguro6286/VaadaCheck) | A vivo T4x in airplane mode, five complete runs, eight public documents and a candid 7.5-second miss on the optional model path. | Publish slow measurements too. See [all five launches](validation/launch.csv) with emulator hardware identified. |
| [PixelPeer](https://github.com/hell-cat-bot/PixelPeer) | The authors report 152 controlled emulator trials, including 27 shots without improvement. | Include every outcome. [Our QR run](validation/qr-matrix.csv) checks a second decoder. Our trainer includes timeouts and early stops in the denominator. |
| [Mistri](https://github.com/MozhiMukundhan/Mistri-the-pocket-machine-doctor) | The team measured a 409 Hz accelerometer rate on an iQOO Neo 10R and describes a limited washing-machine trial. | Test real sensor delivery on the target phone. Our timestamp tests are scripted. |
| [Thehro](https://github.com/Affan-cybersecuritist/thehro) | One Honor phone exercised the active call and QR paths. The authors report a drop from 98.5% to 77% on a different message set. | Avoid turning a curated synthetic test result into a field accuracy claim. |

## What a judge can now test in 1.5

Give two strangers one installed copy. Let a volunteer disappear mid-confirmation, ask a replacement, then hide the location while the caller repeats it. A correct landmark cannot hide a reversed approach. Separately, invite the judge to choose a real photograph, inspect the selected pixels and reject a wrong draft before it reaches a QR. [See the measured misses](validation/signs-1.5.md). Our comparison with a printed card is ready to run, with errors and timeouts counted. We have no human-effect estimate yet. Physical multi-phone evidence remains an advantage for Sanket.

## What is distinctive about Face to face

[Samsung Interpreter](https://www.samsung.com/in/support/mobile-devices/how-to-use-interpreter-on-the-galaxy-z-fold6-z-flip6/) already supports face-to-face conversation. [Sanoo](https://sanoo.app/) offers offline communication boards. A split screen or tapped phrase alone is familiar. Saakshi applies those interaction patterns to a specific failure in a roadside handoff. One helper can volunteer without ever reaching 112. The second person sees that distinction, can ask another helper and can bring the reported outcome back to a card that still works without GPS. This is a design claim that a judge can test. Its effect on real calls remains unmeasured.

## Three more projects worth studying

These public READMEs show how teams present evidence across tracks. They do not establish a final ranking or independently measured performance.

| Project | What the authors show | What to demonstrate in Saakshi |
| --- | --- | --- |
| [SAANS](https://github.com/Team-Chappal/saans) | A respiratory measurement proposal with a tested decision layer, a protocol for validation and a prominent example of a rejected reading. | Show the impact trace missing the threshold at 8 g. Then remove GPS from a practice report. The app drops the code and keeps the confirmed landmark. These are two different failure modes. |
| [Thehro](https://github.com/Affan-cybersecuritist/thehro) | An Android and web fraud-prevention tool with separate descriptions of simulated and live inputs, rules for both platforms and an automated walkthrough. | Show which parts use the same Kotlin code. Run a wrong-direction correction on the phone and in the browser. Explain why neither exercise sends a message. |
| [HomeAudit AI](https://github.com/aadi-b06/HomeAudit-AI) | A proposed inspection sequence from camera capture through a marked defect to a report. Its roadmap distinguishes the planned vision work. | Let a judge inspect the original sign, both OCR suggestions and the final public text. A helper can type a correction or leave the location unknown. |

## Event projects with identifiable overlap

| Project and public evidence | Where it overlaps or leads | What Saakshi should demonstrate |
| --- | --- | --- |
| [G1Care](https://github.com/AdityaTule/G1Care-AI-Healthcare) · HealthTech | The closest broad overlap. Describes countdown, user-controlled SMS and dialler, multilingual assistance, OSM care lookup, offline first aid and a medical ID. | Skip the feature inventory. Give the caller a correct code but wrong carriageway. Show a correction with and without GPS. |
| [Sanket](https://github.com/Archittrivediii/Sanket) · Round 2 | Signed responder replies and multi-hop Bluetooth relay tested on three phones, per the team. | Show what can be done without installing a second app. Saakshi’s contact report is self-reported and cannot establish dispatch. |
| [Artemis, BROS4HER](https://github.com/rizzlabs21-beep/artemis) · Open Innovation | Covert voice triggers, fall and distress features, and a responder workflow. Explicitly separates implemented, simulated and future functions. | Start with an unresponsive phone owner. The helper can point to the screen, choose a language and avoid recording speech or exposing the rider's profile. |
| [Sentri](https://github.com/ANSHUL-REAL/sentri) · Open Innovation | Android personal safety, journey reminders, optional alert actions, signed installable demo and captioned presentation. | Match their clarity on permissions and device testing. Demonstrate a live app launch, a rejected alert and an offline correction. |
| [AegisMesh](https://github.com/rohith350/AegisMesh) · disaster response | Proposes sensor-triggered SOS, audio detection and Bluetooth or Wi-Fi Direct relay under disaster conditions. The README includes a prototype roadmap. | Avoid a network coverage contest. Measure correctness of one human handoff under stress. |
| [Raksha, ARC Syndicate](https://github.com/tharanipathi18/Raksha) · Open Innovation, concept | Emergency assistance when a person cannot freely operate a phone. | Test the distinct case where the person holding the phone is a stranger, has no account and may be unable to speak. |
| [Four and a Half](https://github.com/jagadiswarambati/Four-and-half) · idea stage | Proposed voice-guided stroke check and time-sensitive escalation. Its focus on a single condition makes the story easy to follow. | Stay focused on one two-wheeler scene. Show time to a correct report and count errors. Avoid diagnostic claims. |
| [PulseMesh](https://github.com/karthikbhardal/pulsemesh) · proposed prototype | Crowd verification of urban flooding and road hazards, peer-to-peer communication. | Distinguish a witnessed hazard from an automated estimate and preserve unknowns. |
| [Ishaara, Tensor Titans](https://github.com/IsJn-227/ishaara) · adjacent | Camera-based Indian Sign Language to spoken Hindi. Raises the bar for accessible communication. | Provide a large, readable request for another person to call, a location-first draft for people unable to speak, and plain-language controls. No claim of sign-language recognition. |

## Comparable products and hackathon projects outside this verified set

| Public reference | Useful comparison |
| --- | --- |
| [RoadSos](https://github.com/guraoarnav-glitch/Orionities-RoadSos) | Mumbai-first road rescue proposal with bystander guidance, service discovery and Good Samaritan information. Those ideas alone are weak novelty claims. |
| [Crash Buddy, project report p. 11](https://road-safety-hackathon-3uh8.onrender.com/reports/event-report.pdf#page=11) | A helmet sticker opens a rider profile and contact actions. It can work when the rider’s screen is unusable. Saakshi's dynamic public QR contains current reported facts, omitting stored identity and the private record. |
| [AccidentGuard](https://devfolio.co/projects/accidentguard-affc) and [PulseAid](https://devfolio.co/projects/pulseaid-ba1c) | Detection and contact notification on one side, a bystander-first response on the other. Neither theme is a defensible first-ever claim. |
| [Tez Rakshak](https://tezrakshak.com/) and [REALRIDER SOS](https://realrider.com/) | Commercial detection and response arrangements. Saakshi has no dispatch contract and cannot claim comparable response reach. |
| [Eternal](https://www.eternal.com/investor-relations/impact/health-safety-and-wellbeing/) and [Swiggy](https://blog.swiggy.com/press-release/an-update-on-our-delivery-partner-emergency-support-services/) | Fleets already provide emergency support. Offer a refresher exercise for what a delivery partner says when they stop for someone else. A fleet would need a reason to buy another alert button. |

## What a judge can inspect

[SealWalk](https://github.com/Sandeep1108c/SealWalk) describes a concrete artifact for a dispute workflow. Saakshi gives a judge three ways to inspect one handoff. Compare the caller’s repeat with the sign, decode the QR and compare its text to the screen, then inspect the practice CSV for time and wrong attempts. The exported log omits the place text. Keep synthetic runs separate from any future participant study.

## The test competitors can also run

Give two people different roles. The observer sees the sign, traffic direction and number of people. The caller gets the report. Inject a wrong direction or a copied character, remove GPS on a second attempt and swap languages. Compare a normal phone call script, a plain GPS message and Saakshi on independently rotated fictional scenes. Capture the first repeat verbatim with consent or score it live without recording. Count first-pass accuracy, timeouts, omitted hazards, uncorrected wrong directions and unsafe actions. Have a blinded scorer compare the results if feasible. Never call real emergency lines.

A field advantage is still a hypothesis. The strongest defensible claim today is narrower. **The prototype makes a handoff error visible and lets two people correct it offline.** It cannot demonstrate faster arrival, clinical benefit or superiority over a competitor without testing.
