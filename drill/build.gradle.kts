plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Compile the same drill as the full application. An explicit list keeps live controllers,
// rider data, SMS, model downloaders and location providers out of the training build.
val shared = layout.buildDirectory.dir("generated/drill")
val syncDrill by tasks.registering(Sync::class) {
    into(shared)
    from("../app/src/main/java") {
        into("java")
        include("app/saakshi/core/**", "app/saakshi/ui/theme/**")
        include("app/saakshi/service/RescueController.kt")
        include("app/saakshi/handoff/TraumaQr.kt", "app/saakshi/handoff/PracticeScan.kt")
        listOf("Components", "RoadDesign", "DemoScreen", "FaceToFaceScreen", "FlyoverCheck", "HandoffQr", "LandmarkEditor",
            "SignReader", "PhotoDrill", "PracticeText", "RelayScreen", "RepeatScreen", "RoadCheck", "ScenePanel").forEach {
            include("app/saakshi/ui/screens/$it.kt")
        }
    }
    from("../app/src/main/res") {
        into("res")
        include("drawable/ic_saakshi.xml", "values/themes.xml", "xml/data_extraction_rules.xml")
    }
    from("../app/src/main/assets") {
        into("assets")
        include("art/saakshi_night.png", "licenses/**", "signs/**", "traces/crash_01.csv", "script/v1.json")
    }
}

android {
    namespace = "app.saakshi.drill"
    compileSdk = libs.versions.compileSdk.get().toInt()
    defaultConfig {
        applicationId = "app.saakshi.drill"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 7
        versionName = "1.6.0"
        ndk { abiFilters += "arm64-v8a" }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    sourceSets {
        getByName("main") {
            kotlin.srcDir(shared.get().dir("java").asFile)
            assets.srcDir(shared.get().dir("assets").asFile)
            res.srcDir(shared.get().dir("res").asFile)
        }
        getByName("androidTest").kotlin.srcDir("../app/src/androidTest/java")
    }
    buildFeatures { compose = true }
    packaging {
        jniLibs.useLegacyPackaging = true
        dex.useLegacyPackaging = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
tasks.named("preBuild") { dependsOn(syncDrill) }

dependencies {
    implementation(libs.androidx.core)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    implementation(libs.zxing.core)
    implementation(libs.mlkit.barcode.scanning)
    implementation(libs.mlkit.text.recognition)
    implementation(libs.mlkit.devanagari)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.view)
    implementation(libs.kotlinx.coroutines.android)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test)
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
