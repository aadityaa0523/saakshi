# Saakshi

Offline-first two-wheeler crash beacon, bystander first-aid guide, trauma handoff, and tamper-evident Proof of Rescue Android app.

## Status
- **M0 (Skeleton & Onboarding):** Project setup, dark high-contrast theme (`#0A0A0C`, `#FFE500`, `#E4002B`, `#FFFFFF`), onboarding stored in DataStore, permission explanations + Android 14+ `USE_FULL_SCREEN_INTENT` check/settings deep-link, Home screen (`START RIDE` toggle, status line, `DEMO` entry), and pure-Kotlin `app.saakshi.core` models + `ProofChain` unit tests.

## Honest Limitations
- `112` is pre-dialled (`Intent.ACTION_DIAL`), not placed automatically (Android blocks third-party emergency calls).
- The first-aid script is a prototype and must be reviewed by a doctor before real use.
- Crash detection thresholds are tuned on test traces, not on real crashes.
- Proof of Rescue is supporting evidence; Rah-Veer awards still require police and hospital verification.
- Aggressive OEM battery managers can stop background services; onboarding guides the user to exempt the app.
