# Components and data boundaries

## On the phone

- The detector uses rules over sensor samples. It does not diagnose injury. Precise location is required for automatic rides. Android reports [location and speed accuracy separately](https://developer.android.com/reference/android/location/Location). A missing speed estimate or accuracy means automatic detection pauses. The foreground service starts from a visible activity under [Android's location service rules](https://developer.android.com/about/versions/14/changes/fgs-types-required).
- A witness can request a one-time helper location. Its accuracy must be within 50 meters and the location sample no more than three seconds old when accepted. The saved point on a card stays fixed. Remove or recapture it if you were in the wrong place. No per-trip location stream is sent to a server.
- [ML Kit text recognition](https://developers.google.com/ml-kit/vision/text-recognition/v2/android) uses bundled Latin and Devanagari models. Telugu place names can be typed. The app holds a single frame in memory so a helper can compare the highlighted text with the draft. No frame enters the QR or incident file. The sign filter rejects obvious links, long phone-like strings, some vehicle plate formats and a small list of traffic warnings. That heuristic cannot guarantee privacy. Only enter a public place name.
- [ML Kit barcode scanning](https://developers.google.com/ml-kit/vision/barcode-scanning/android) reads private verification codes. [ZXing](https://github.com/zxing/zxing) writes the separate public text QR and private verification QR. No third-party reader app is bundled. Google describes possible metrics, model updates and compatibility checks in [ML Kit terms and privacy](https://developers.google.com/ml-kit/terms). The app can work without mobile data, which differs from a guarantee of no SDK network access.
- Profile and emergency contacts are saved in app-private DataStore. Local event records can contain positions and a voluntary helper name. Auto-backup is disabled. App-private storage does not imply independent database encryption. A PDF, SMS or file shared outside the app can survive local deletion. The private PDF includes self-reported details. The public QR never pulls in these fields.
- The live microphone is opt-in and used for a bounded request. Silero detects a speech segment and Whisper transcribes it. Candidate answers are restricted to fixed script IDs. Standard buttons remain available. The app does not write an audio file or transcript to the incident record. System speech output depends on the installed TTS engine and voices.

## Dependencies and attribution

Exact coordinates are pinned in [the version catalog](../gradle/libs.versions.toml). Preserve third-party notices and review their respective terms before public distribution.

| Component | Use and provenance |
| --- | --- |
| [India Post / CEPT DIGIPIN](https://github.com/INDIAPOST-gov/digipin/tree/a15339e8fdea93b13ae0d7336e567c9ae6ceac8e) | Offline Kotlin implementation using integer indices, adapted from the public grid specification and checked against published examples. [Apache 2.0 license](../app/src/main/assets/licenses/DIGIPIN.txt). No India Post network client or partner access. |
| [Tesseract.js](https://github.com/naptha/tesseract.js), its WASM core and English trained data | Browser drill only, Apache 2.0. Package lock in laptop/. The build copies the worker, model and licenses locally. |
| [Manrope](https://github.com/sharanda/manrope) | Fontsource variable Latin font, SIL Open Font License 1.1, locally bundled with the browser drill. The [night ride poster](rider-artwork.md) is generated artwork. The Saakshi shield and interface icons use vectors. |
| [AndroidX](https://developer.android.com/jetpack/androidx), Jetpack Compose, CameraX and DataStore | Native Android UI, lifecycle, camera and preferences. Android Open Source Project components under their published licenses. |
| [Google Play services location](https://developers.google.com/android/reference/com/google/android/gms/location/FusedLocationProviderClient) | Fused provider when available, with a platform provider fallback. Google APIs terms apply. |
| ZXing Core 3.5.4 | QR creation, Apache 2.0. |
| [Indian sign photos](../app/src/main/assets/licenses/Indian-signs.txt) | Eight unchanged Wikimedia Commons renditions under the individual licenses listed in the attribution file. The drill shows the photographer and license below each photo. The [Android screenshots](validation/signs-1.5.md) show a selection overlay and crop of Ashish itct’s Rajdhani Park photograph under CC BY-SA 4.0. |
| ML Kit 16.0.1 text recognition and 17.3.0 barcode scanning | Bundled inference. Google ML Kit terms apply. |
| [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) v2.0.1 | Android speech runtime, Apache 2.0. |
| [Silero VAD](https://github.com/snakers4/silero-vad) and [Whisper](https://github.com/openai/whisper) Tiny INT8 | Optional speech models, MIT. [Download file list and checksums](../app/src/main/java/app/saakshi/speech/ModelDownloader.kt). Conversion files are from the sherpa-onnx project and [csukuangfj](https://huggingface.co/csukuangfj/sherpa-onnx-whisper-tiny). |
| [LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM) Android 0.18.0 | Optional routing runtime. No Gemma checkpoint is included. Check the chosen checkpoint’s model card and redistribution terms before use. |
| [OpenStreetMap contributors](https://www.openstreetmap.org/copyright) | The [bundled Hyderabad dataset](../app/src/main/assets/hospitals/hyderabad.json) is derived from OSM under ODbL. Listings are unverified and may be stale. |
| Kotlin, Kotlin coroutines, JUnit and Turbine | Application language, concurrency and JVM testing. Refer to the published licenses for each dependency. |

## Optional speech setup

Use **Settings → Offline speech AI** to fetch approximately 104 MB of models. The downloader checks each new file against its pinned SHA-256 digest. After provisioning, disable mobile data and Wi-Fi to check the fixed guide and the optional voice path separately. The sign demo needs none of these files.

An optional compatible LiteRT-LM model named `gemma-4-E2B-it.litertlm` can be supplied to the app-specific `models` directory on a suitable test phone. It is consulted only for otherwise unmatched speech, subject to device limits. A model failure must leave the manual guide available. Do not claim an accelerated backend, installed model, measured speed or on-device compatibility without testing that specific phone and artifact.
