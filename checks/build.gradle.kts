// Runs the same JVM-only code as :app without requiring the Android SDK.
plugins {
    kotlin("jvm") version "2.3.20"
}
repositories { mavenCentral() }

kotlin.sourceSets {
    main {
        kotlin.srcDir("../app/src/main/java")
        kotlin.srcDir("../laptop/src")
        kotlin.include("app/saakshi/core/**", "app/saakshi/service/RescueController.kt", "app/saakshi/laptop/**")
    }
    test {
        kotlin.srcDir("../app/src/test/java")
        kotlin.include("app/saakshi/core/**", "app/saakshi/service/RideLifecycleTest.kt")
    }
}
dependencies {
    implementation("com.google.zxing:core:3.5.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    testImplementation("app.cash.turbine:turbine:1.2.1")
}

tasks.register<Sync>("laptop") {
    dependsOn("jar")
    into("../laptop/.runtime")
    into("lib") { from(tasks.jar, configurations.runtimeClasspath) }
    from("../app/src/main/assets/traces/crash_01.csv")
    from("../app/src/main/assets/licenses/DIGIPIN.txt")
    val modules = "../laptop/node_modules"
    into("vendor") {
        from("../app/src/main/assets/art/saakshi_night.png")
        from("../app/src/main/assets/script/v1.json")
        from("$modules/tesseract.js/dist") { include("tesseract.min.js", "worker.min.js") }
        from("$modules/tesseract.js-core/tesseract-core-lstm.wasm.js")
        from("$modules/@tesseract.js-data/eng/4.0.0_best_int/eng.traineddata.gz")
        from("$modules/@fontsource-variable/manrope/files/manrope-latin-wght-normal.woff2")
        from("$modules/@fontsource-variable/manrope/LICENSE") { rename { "Manrope-OFL.txt" } }
        from("$modules/tesseract.js/LICENSE.md") { rename { "Tesseract-LICENSE.md" } }
        from("$modules/tesseract.js-core/LICENSE") { rename { "Tesseract-core-LICENSE.txt" } }
    }
    doLast {
        val required = listOf(
            "saakshi_night.png", "v1.json", "tesseract.min.js", "worker.min.js", "tesseract-core-lstm.wasm.js",
            "eng.traineddata.gz", "manrope-latin-wght-normal.woff2",
        )
        required.forEach { name ->
            check(file("../laptop/.runtime/vendor/$name").length() > 0L) {
                "Missing $name. Run npm ci --prefix laptop --ignore-scripts and rebuild."
            }
        }
    }
}
tasks.test {
    workingDir = file("../app")
    testLogging { events("failed", "skipped") }
}
