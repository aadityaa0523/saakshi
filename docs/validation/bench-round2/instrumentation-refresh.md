# Android instrumentation dependency refresh

The app and Drill androidTest configurations explicitly request Espresso core 3.7.0 and AndroidX Test runner 1.7.0. AndroidX's [test release notes](https://developer.android.com/jetpack/androidx/releases/test) state that Espresso 3.7.0 replaces reflective `InputManager.getInstance` with `getSystemService`. No production logic or test assertions were changed.

Using the workspace JDK 21 and local Android SDK, `gradlew :drill:assembleDebugAndroidTest :app:assembleDebugAndroidTest --console=plain` succeeded. Outputs were copied to `build/updated-tests/`:

- `Saakshi-Drill-test-espresso-3.7.0.apk`: SHA-256 `389fbb36ba936b8c20806e02856c52cd979678a05894c29ef82e083acfa7c279`.
- `Saakshi-test-espresso-3.7.0.apk`: SHA-256 `ca21fdc265b252a5dad68257fe31460d56478c73fcea3eca21fe127b464b3f7c`.

`apksigner verify --verbose --print-certs` verified both APKs using v2 signatures. Their certificate SHA-256 `47a9cf9c23a7dd7c2b2e2157ad173b4c4bbb9c0ea047bbd7ee02b1c106fddafb` matches both original app APKs.

On SaakshiLab API 34, the original `build/phone-first-1.6/Saakshi-Drill.apk` (SHA-256 `b6111ac05860c25f7655e72f7015e4174cd100563fb9bd9da42e3f678f11b924`) remained installed. Installed the refreshed test APK with `adb install -r -t`, then ran `adb shell am instrument -w app.saakshi.drill.test/androidx.test.runner.AndroidJUnitRunner` with default arguments: **OK (21 tests), 154.141 seconds**. Raw build and run outputs are in `build/updated-tests/`. This API 34 result verifies compatibility with the original Drill app but does not establish the result on the physical API 36 Pixel 9. A Test Lab rerun is needed to confirm that device.
