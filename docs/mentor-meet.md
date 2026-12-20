# Saakshi | Did anyone answer?

**One presenter · 10 minutes including the live demo · mentor discussion afterwards**

Rehearse at about 120 words a minute. Use the remaining time to tap, point and let the mentor answer. The lines in italics are stage directions. Use **Saakshi Drill 1.6**, the separate practice app. Keep real emergency services out of the demo.

## Set up before the meeting

1. Open Start Saakshi Drill.cmd on this laptop. Enlarge the emulator, choose English and check PRACTICE / OFFLINE. Keep the laptop connected to Meet. Use only the practice app. Never dial 112 or send a message for a demo.
2. In Google Meet select Present now › A window › the Android emulator › Share. Keep these notes private. Ask the mentor to say answers aloud while you tap. No remote control or second phone is needed.
3. Keep the Android screenshot gallery open in another window. If the emulator stalls for ten seconds, stop sharing it, share the gallery and say “These are saved screenshots from our Android test.” Never send the mentor a localhost link.

[Open the screenshot gallery](android/preview.html) · [Check the prototype measurements](validation/README.md) · [Inspect the sign results](validation/signs-1.5.md)

## Speak and demonstrate

### 0:00 to 1:00 | Did anyone get through?

*Share Saakshi Drill only. Open on Crash drill. Do not tap Run yet. Pause after the first question.*

You arrive at a crash. The rider can’t speak. A man beside you puts his phone down and says, “I called.” Would you keep looking for help?

I’d want to ask him one more question. “Did anyone answer?”

In Kolkata in 2021, two delivery workers stopped after a motorcycle crash. One of them, Dipak Lal Gupta, told The Times of India that he tried the 102 ambulance line, got no response and went to a police station for help.

To the next person arriving, “someone called” would leave out the most important detail. We built Saakshi, an Android app that helps strangers at a crash check who reached help and what location the caller heard.

*Let the silence after “I called” do the work.*

### 1:00 to 2:00 | Give the witness a voice

*Tap Face to face. Keep the top half in Hindi and select Telugu on the dark bottom half. Point to both roles.*

India’s road ministry recorded 88,070 two-wheeler deaths in 2025. That’s nearly half of all road deaths. Those numbers can’t tell us how often a message went wrong.

Let’s move to a fictional scene outside Hyderabad. A delivery rider has fallen near Lake Gate 7. Meena, a Deaf witness who reads Telugu, has Saakshi on her phone. Imran stops. He reads Hindi and can make a call.

They’re looking at the same rider. They need a way to ask for help and understand the answer. I’m showing our practice app on an Android emulator. Every call in this demo is simulated.

*This is an Android emulator. The practice app cannot call or text.*

### 2:00 to 3:00 | The first yes

*Tap the black Hindi offer at top left. Switch the dark half to English. Point to Unsure. Switch the yellow half to English. Flip helper twice, then tap No answer.*

The yellow half belongs to Imran. The dark half belongs to Meena. Each person chooses their language. We’ve written the replies in advance, so neither person needs to speak into the phone.

I’ll tap Imran’s answer in Hindi. He’s saying “I can call.” Meena sees the offer in Telugu. I’ll switch her side to English so we can read it together.

What would you put under “Spoke to 112?” Yes, or unsure?

All we know is that he offered. I can turn just his half of the screen toward him. Now imagine he tries, and nobody answers. Watch Meena’s half when I tap that outcome.

*Give the mentor three seconds. If they say yes, ask what evidence they have.*

### 3:00 to 4:00 | When a helper walks away

*Ask another helper › I can call › I spoke to 112. Wait. Tap Helper left below. Ask another helper › I can call › I spoke to 112 › Confirm contact. Back to card.*

Meena can ask someone else. Let’s make the next attempt harder. A second helper taps “I spoke to 112” and walks away before confirming. What should the next person inherit?

I’ll choose “Helper left.” The unfinished confirmation disappears. We keep the earlier replies on this screen, and the next person starts fresh.

Now a third helper reports that an operator answered and confirms it. Meena can finally read “112 contact reported.”

That wording matters. A person reported a conversation. We have no connection to an emergency control room, and no evidence that an ambulance has been sent.

*Hold on the confirmation prompt before interrupting it. Show the final status.*

### 4:00 to 5:00 | Right gate, wrong road

*Check road direction › Hide answers for caller. Enter Lake Gate 7 and Hyderabad › Compare answers. Replace Hyderabad with Bengaluru › Compare answers. Cancel blind check › Use this direction.*

There’s a second problem. Listen to Meena’s location once. “Lake Gate seven, traffic toward Bengaluru.”

I’m hiding her answers. Here’s what the caller repeats. “Lake Gate seven, toward Hyderabad.” Which word would you challenge?

The gate is exactly right. The direction is reversed. On a divided highway those can be two very different approaches.

I’ll change just the city. The phone now says both entries match. We’ve checked what somebody heard. Two people could still agree on the wrong place, so this can never verify the scene itself.

*Skip typing outside blind mode. Use Try incorrect read-back, then Try corrected read-back.*

### 5:00 to 6:00 | What leaves the phone?

*Show handoff QR › Test this QR offline. Point to each result. Back to 112 card › Finish practice. Scroll if needed.*

Notice there’s no GPS fix in this exercise. We still have a landmark and direction. When there is a valid position, Saakshi can also calculate India Post’s DIGIPIN locally.

Here’s the practice handoff. Someone with a compatible QR reader can read the text without installing our app. The rider’s private contacts stay out. The location is still sensitive, so the card should only be shown to someone who needs it.

A separate reader now checks this QR image at two sizes. We can check whether the text survives. We still need a real camera test on another phone.

*Read what the emulator actually returns. If it fails, show the text.*

### 6:00 to 7:00 | Let the AI make a mistake

*Read a real sign › Next photo twice. Check 3 / 8. English › Read on this phone. Tap the draft to inspect it. Try Hindi › Read on this phone. Back to practice.*

Let’s leave Hyderabad for a separate test. This is a real photograph of a New Delhi station sign. The phone has offline text recognition for English and Hindi.

In our recorded run, the English reader added “GS” to “New Delhi.” Would you want that sent automatically?

We let a person inspect the enlarged line, correct it or reject it. Changing scripts clears the previous draft. On six bilingual photos, the expected line appeared among the suggestions in nine of twelve tests. The other three are why we keep a human in control. Even perfect spelling can’t tell us where the person is standing.

*If the output differs, read it honestly. The earlier miss is a recorded example.*

### 7:00 to 8:00 | How the rider gets here

*With Possible crash selected, tap Run this drill. When the countdown appears, tap I’m okay · Cancel. Leave Crash drill open.*

So far Meena has opened the witness flow. What if the rider has already started a monitored ride?

I’m replaying synthetic motion through the Android detector. It checks prior speed, impact, rapid slowing and stillness. Here’s the countdown. The rider can cancel it, and I’ll do that now.

We use rules for motion and machine learning for reading signs. On the laptop simulator, raising the impact threshold from four g to eight made this same crash example disappear. That’s why we can’t claim field accuracy. We need real-device tests for false alarms, missed events, battery use and background behaviour.

*If the replay runs late, stop it. Say exactly which part was simulated.*

### 8:00 to 9:00 | Who would pay for the drill?

*Stop sharing the emulator. Look at the mentor. Present the pilot and the proposed price as hypotheses.*

We’d start with a fleet safety lead who runs rider training. Riders already meet for induction, and the trainer can introduce Saakshi before anyone needs it at a roadside. Eternal reports that it had trained 52,140 delivery partners as emergency first responders by January 2025. That’s an audience we’d like to learn from. We have no agreement with them.

We’d test a paid refresher at ten thousand rupees for fifty people. That’s two hundred rupees per trainee. At an assumed six thousand rupees to deliver it, four thousand remains before overhead. We need a trainer to tell us whether that price makes sense.

*Keep the payment attached to supervised training. Do not imply a paying customer.*

### 9:00 to 10:00 | What would change your mind?

*Ask for one introduction and a decision on the pilot. End at ten minutes. Let the mentor speak.*

Before we sell anything, we’d invite 24 adults into 12 pairs at one Hyderabad hub. Each pair tries a printed bilingual card and Saakshi in random order. We’ll count false reports of contact, completed handoffs within 90 seconds and every timeout.

We’ll continue only if fewer pairs report contact prematurely, even if they later correct themselves, wrong locations and timeouts don’t increase, and the median handoff takes at least 20% less time. We’ll compare times only for pairs that finish both rounds correctly.

Remember the first person who told us, “I called”? We want Meena to know the answer to the question that comes next. “Did anyone answer?”

Could you introduce us to one fleet trainer, and tell us which result would convince you to run a second session?

*Finish at 10:00. Let the mentor answer before taking questions.*

## If the clock slips

- **At 4:00** finish any pending reply only within the fictional drill. Go to **Back to card**. In **Check road direction**, use **Try incorrect read-back → Try corrected read-back → Use this direction** if typing is slow.
- **At 6:00** switch from the QR to the station photo. If you have lost a minute, describe the QR without decoding it and skip the motion replay. Keep the human confirmation, wrong direction and business case.
- **If given three minutes** ask “I called. Did anyone answer?” Show **Face to face**, an offer and **No answer**. Return to the card and reverse the direction with the two shortcuts. Ask for one fleet trainer introduction.

## Questions to expect

**Why would a stranger have this app?** That’s the adoption risk. Start with trained riders who already have it. One installed copy is enough for the shared-screen drill. A witness can enter the full app without a rider profile. A generic QR reader can receive the text.

**Why not just call 112 or send a location?** Call first from safety. The checks are optional. They let two bystanders share the outcome and check that a repeated location includes the direction. We have no dispatch connection or government partnership.

**Where is the AI?** Bundled ML Kit reads sign text locally. Motion uses rules. The bilingual replies are authored phrases in English, Hindi and Telugu. Names and free text are not translated.

**What happens without a signal?** The local screen, stored examples and QR work offline. A phone still needs an available calling service to reach an operator. No GPS means no coordinates or DIGIPIN. Keep unknown details unknown.

**Could the app make things worse?** A wrong tap or a convincing OCR error can still mislead. We ask for confirmation, allow corrections and never infer dispatch. We need review with Deaf participants, native readers and safety professionals. Stop a pilot for harm or a privacy disclosure.

**What have you actually tested?** All 93 JVM checks passed. On an Android 14 emulator, the full app passed 20 tests and Drill passed 21. In [Firebase Test Lab](validation/physical-devices.md), Drill passed all 21 on both a Pixel 5 and a Galaxy A14 5G. A Pixel 9 passed four and exposed a failure in the software that drives UI tests. The same app passed all 21 tests with a refreshed test runner on an Android 16 emulator. We still need a physical Android 16 retest, an iQOO device, a second camera and a supervised trial with people.

## Evidence to keep beside the demo

- [Kolkata incident • The Times of India, February 2021](https://timesofindia.indiatimes.com/city/kolkata/food-delivery-execs-delivered-me-from-certain-death-recalls-journo/articleshow/80775104.cms)
- [Two-wheeler fatalities • MoRTH 2025, Table 4.4](https://morth.gov.in/backend/documents/uploaded/Road%20Accidents%20in%20India%202025.pdf#page=105)
- [112 emergency service • Ministry of Home Affairs](https://www.mha.gov.in/emergency-response-support-system-erss/)
- [DIGIPIN grid • India Post](https://www.indiapost.gov.in/digipin)
- [First responder training • Eternal, January 2025](https://www.eternal.com/investor-relations/impact/health-safety-and-wellbeing/)
- [Round 2 scoring • iQOO Builders Cup](https://iqoobuilderscup.reskilll.com/)
- [Share one window • Google Meet Help](https://support.google.com/meet/answer/9308856?hl=en)

The Kolkata account concerns 102. The simulated Hyderabad handoff concerns 112. Meena, Imran, the gate and the attempts are fictional. Saakshi was not involved in the reported incident. The price, costs and pilot are proposals. The [rubric](judging.md) describes a separate team video. This mentor presentation does not replace it.
