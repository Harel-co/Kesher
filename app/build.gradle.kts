import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("app.cash.paparazzi") version "2.0.0-alpha06"
}

android {
    namespace = "com.harelco.kesher"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.harelco.kesher"
        minSdk = 28
        targetSdk = 36
        versionCode = 26
        versionName = "1.2.2-test"
    }

    // Signing material never lives in the repository. It is read from keystore.properties,
    // which is git-ignored and only exists on the machine that builds release APKs. Without
    // it the build still works - it just produces an unsigned release - so a fresh clone or
    // anyone reading the source never sees a key or a password.
    val keystoreProperties = Properties().apply {
        val file = rootProject.file("keystore.properties")
        if (file.exists()) file.inputStream().use { load(it) }
    }
    signingConfigs {
        if (keystoreProperties.getProperty("storeFile") != null) {
            create("personal") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        // Debug builds carry the same signing key so a stopgap debug APK installs over a
        // release build without an uninstall.
        debug {
            signingConfigs.findByName("personal")?.let { signingConfig = it }
        }
        release {
            // Shrinking matters here: the full Material icon set alone is ~50MB of classes.
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("personal")?.let { signingConfig = it }
        }
    }
    // The delivery route caps an uploaded APK at 25 MiB, and this build sits right on that line.
    // These files are not code: the baseline profile (a startup optimisation Android applies on
    // first install) and two pieces of build provenance. Dropping them keeps the download under
    // the cap without touching a line the app runs. The real answer is R8, which stays off until
    // a device can prove the shrunk build still works.
    androidResources {
        ignoreAssetsPatterns += "!dexopt"
    }
    packaging {
        resources {
            excludes += setOf(
                "META-INF/version-control-info.textproto",
                "META-INF/com/android/build/gradle/app-metadata.properties",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    androidResources {
        // Only the two languages the app ships; the rest of the support-library
        // translations are dead weight in the APK.
        localeFilters += listOf("he", "en")
    }
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
    packaging {
        jniLibs {
            // Emulator ABIs only; phones and cars are arm.
            excludes += setOf("lib/x86/**", "lib/x86_64/**")
        }
        resources.excludes += setOf("assets/dexopt/**", "assets/dexopt/baseline.prof")
        resources.excludes += setOf(
            "/META-INF/{AL2.0,LGPL2.1}",
            "META-INF/*.version",
            "META-INF/*.kotlin_module",
            "META-INF/*.kotlin_builtins",
            "kotlin/**",
            "DebugProbesKt.bin",
            "kotlin-tooling-metadata.json",
            "META-INF/LICENSE*",
            "META-INF/NOTICE*",
            "META-INF/**/LICENSE.txt",
            "META-INF/**/NOTICE.txt",
            "META-INF/**/LICENSE",
            "META-INF/**/NOTICE",
        )
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.05.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("androidx.car.app:app-testing:1.8.0")
    testImplementation("androidx.test:core:1.6.1")

    implementation("androidx.car.app:app:1.8.0")
    implementation("androidx.car.app:app-projected:1.8.0")
}

tasks.withType<Test>().configureEach {
    maxHeapSize = "900m"
}
