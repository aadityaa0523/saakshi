# Saakshi

Offline-first two-wheeler crash beacon, bystander first-aid guide, trauma handoff, and tamper-evident Proof of Rescue Android app (Kotlin + Jetpack Compose Material 3).

## What Saakshi Does
1. **Crash Detection (`RidingService`, `CrashDetector`, `SeverityEstimator`)**: Runs only accelerometer, gyroscope, and 1 Hz GPS while riding (heavy AI models and camera stay OFF). Requires high-g impact (`> 4 g` configurable), riding speed drop (`> 15 km/h` -> `< 3 km/h`), and `10 s` of stillness before waking the screen.
2. **Lock-Screen Countdown & Hazard Beacon (`RescueActivity`, `BeaconController`)**: Full-screen intent alert over the lock screen (`30 s` cancellable countdown with `"I'M OKAY"`, vibration, and 5 s spoken prompts), followed by a `2 Hz` red/white strobe, camera torch strobe, and two-tone alarm siren in `3 s` bursts with `2 s` speech gaps.
3. **Bystander Guide & CPR Pacer (`ScriptEngine`, `AudioGuide`, `CprPacer`)**: Plays fixed doctor-review-pending medical steps (`assets/script/v1.json`) in English, Hindi, and Telugu (`assets/audio/{lang}/{id}.mp3` clips -> offline TTS -> English fallback + `36sp` text), plus a `110 BPM` hands-only CPR pacer.
4. **Trauma Handoff (`SummaryBuilder`, `DialerLauncher`, `SmsSender`, `TraumaQr`)**: Pre-dials `112` (`Intent.ACTION_DIAL`), speaks a 15-second trauma summary at max speaker volume, sends one offline multipart SMS with Google Maps link to up to 3 saved contacts, and displays a Trauma QR for hospital reception (PM-RAHAT cashless treatment).
5. **Proof of Rescue (`KeystoreSigner`, `ProofChain`, `HospitalTracker`, `RahVeerForm`, `VerifierScreen`)**: Signs an append-only SHA-256 + ECDSA (`secp256r1`) chain using Android Keystore (`saakshi_proof`), hashes optional scene photos locally, detects arrival within `150 m` of bundled Hyderabad OSM hospitals for `60 s` (showing `"Arrived within the golden hour"` only if `< 60 min`), generates a pre-filled supporting PDF for Rah-Veer verification, and provides an offline QR verifier with a tamper demo.
6. **Offline Speech AI (`sherpa-onnx`, M7) & Optional Gemma 4 E2B (`LiteRT-LM`, M8)**: Loaded only when `RESCUE` / `COUNTDOWN` begins and released on `CLOSED`. VAD pauses the siren for `8 s` on speech; language ID switches to Hindi/Telugu; intent spotter & optional Gemma routing may only select an existing fixed script line ID (never free-form medical advice).

## How to Build & Install
1. Set `JAVA_HOME` to Android Studio's JBR (JDK 21) or JDK 17+, and ensure `local.properties` points `sdk.dir` to your Android SDK (`compileSdk 36`, `minSdk 29`).
2. Run unit tests and build APKs:
   ```powershell
   .\gradlew.bat testDebugUnitTest assembleDebug assembleRelease
   ```
3. Install on a device via ADB:
   ```powershell
   adb install -r app\build\outputs\apk\release\app-release.apk
   ```
4. **Speech models (one-time download).** Open Settings -> "Offline speech AI" -> "Download speech models" (about 103 MB, Wi-Fi recommended). Every file is checked against a pinned SHA-256 hash and discarded if it doesn't match. After that, speech AI runs with no internet. The app works without them (fixed script, buttons and beacon), and the INTERNET permission is used only for this download.
5. **Optional Gemma 4 E2B (M8, high-RAM phones only).** Push the model once:
   ```powershell
   adb shell mkdir -p /sdcard/Android/data/app.saakshi/files/models
   adb push gemma-4-E2B-it.litertlm /sdcard/Android/data/app.saakshi/files/models/
   ```
   Gemma runs on the GPU and falls back to the CPU. There is no NPU backend yet (it needs a chip-specific compiled model).

## Open-Source Models, Libraries & Licences
| Component | Artifact / Model | Approx. Size | Licence |
| :--- | :--- | :--- | :--- |
| Silero VAD | `silero_vad.onnx` (`sherpa-onnx` build) | ~629 KB | MIT |
| Whisper Tiny Multilingual (INT8) | `tiny-encoder.int8.onnx`, `tiny-decoder.int8.onnx`, `tiny-tokens.txt` | ~98.8 MB total | MIT |
| Gemma 4 E2B (optional, M8) | `gemma-4-E2B-it.litertlm` | ~2.58 GB | Gemma Terms of Use |
| sherpa-onnx Android AAR | `com.github.k2-fsa.sherpa-onnx:sherpa-onnx:v2.0.1` | AAR | Apache-2.0 |
| LiteRT-LM Android | `com.google.ai.edge.litertlm:litertlm-android:0.18.0` | AAR | Apache-2.0 |
| ZXing Core | `com.google.zxing:core:3.5.4` | JAR | Apache-2.0 |
| ML Kit Barcode Scanning | `com.google.mlkit:barcode-scanning:17.3.0` | AAR | Google APIs Terms / Apache-2.0 |
| AndroidX / Jetpack Compose / CameraX / DataStore | AndroidX libraries | AARs | Apache-2.0 |
| Hyderabad Hospital List | `assets/hospitals/hyderabad.json` (OSM `amenity=hospital`, (c) OpenStreetMap contributors) | ~90 KB | ODbL |

## Honest Limitations
- `112` is pre-dialled (`Intent.ACTION_DIAL`), not called automatically (Android blocks third-party emergency calls). Built into the OS, this could change.
- The first-aid script (`assets/script/v1.json`) is a prototype and **must be reviewed by a doctor before real use**.
- Crash detection thresholds are tuned on test traces, not on real two-wheeler crashes.
- Proof of Rescue is supporting evidence; Rah-Veer awards still require police and hospital verification.
- Aggressive OEM battery managers can stop background services; onboarding guides the user to exempt the app.
- The proof verifier checks that a record is unchanged since signing. It does not yet verify the Keystore attestation chain, so it does not prove which phone signed it.
- The bundled hospital list is ~1,000 OpenStreetMap entries for the Hyderabad area (ODbL), not a verified trauma-capability list.
- APK is built for arm64-v8a only.
- Standard Airplane mode disables the cellular radio, so offline SMS and `112` dialling must be tested with cellular radio ON and mobile data OFF.
