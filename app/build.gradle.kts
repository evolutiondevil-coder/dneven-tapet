plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// CI passes VERSION_CODE (always increasing) and VERSION_NAME; local builds use defaults.
val appVersionCode = (System.getenv("VERSION_CODE") ?: "1").toInt()
val appVersionName = System.getenv("VERSION_NAME") ?: "0.0.0-local"
val keystorePath: String? = System.getenv("SIGNING_KEYSTORE_PATH")

android {
    namespace = "bg.dnevnitapet"
    compileSdk = 35

    defaultConfig {
        applicationId = "bg.dnevnitapet"
        minSdk = 24
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("SIGNING_STORE_PASSWORD")
                keyAlias = System.getenv("SIGNING_KEY_ALIAS")
                keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
                enableV1Signing = false
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // The translator's built-in parts only for phones' processors (ARM): a much smaller file.
            // (The emulators of the tests use the debug build, which keeps all of them.)
            ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
            // No debug-key fallback on purpose: a release signed with another key
            // could not be installed over the real one later.
            if (keystorePath != null) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
    // The recorded source answers are also parsed on the emulator: Android's regex engine (ICU)
    // and libraries differ from the JVM, and a parser must work on the phone, not only on a PC.
    sourceSets.getByName("androidTest").resources.srcDir("src/test/resources")
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
        // Built-in parts compressed in the file (unpacked at install): a smaller download.
        jniLibs.useLegacyPackaging = true
    }
    lint {
        checkReleaseBuilds = false
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    // Compiles the app's most used code ahead of time after installing the APK (smoother first screens and scrolling).
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    // On-device translation of the picture stories into Bulgarian (language pack downloaded once).
    implementation("com.google.mlkit:translate:17.0.3")

    // java.time on Android 7.x
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")

    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:core-ktx:1.6.1")
    androidTestImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
}

// "Какво ново": the release notes travel inside the app (shown once after an update).
val releaseNotesDir = layout.buildDirectory.dir("generated/releaseNotes")
val copyReleaseNotes = tasks.register<Copy>("copyReleaseNotes") {
    from(rootProject.file("RELEASE_NOTES.md"), rootProject.file("RELEASE_NOTES.en.md"))
    into(releaseNotesDir)
}
android.sourceSets.getByName("main").assets.srcDir(releaseNotesDir)
tasks.named("preBuild") { dependsOn(copyReleaseNotes) }
