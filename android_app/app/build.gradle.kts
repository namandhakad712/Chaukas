// Frugal Shield — app module. Pinned versions from the Phase-1 runtime audit
// + Compose stack for the Shield Noir design system (session 3).
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.frugalshield"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.frugalshield"
        minSdk = 29            // Android 10 (target envelope: Android 10-15)
        targetSdk = 34         // Android 14; 15 (API 35) compatible
        versionCode = 12
        versionName = "2.6.0"
        // Base APK stays small: the INT4 ONNX model ships via Play Asset Delivery
        // (install-time asset pack 'models', ~400 MB) — not inside the APK.
        // ORT native libs: arm64-v8a only (target class is 4GB LPDDR4X phones; keeps APK < 15MB base)
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    buildTypes {
        release {
            // ── LAUNCH-CRASH FIX (v2.5.1) — R8 disabled by owner decision ──────
            // Field report: release APK instantly crashes on launch (Tecno Spark
            // 6 Go KE5k, API 29). minify+shrink with `proguard-android-optimize`
            // and an EMPTY proguard-rules.pro means R8 full mode (AGP 8.x
            // default) strips/renames classes reached reflectively or via JNI:
            // Compose, kotlinx-coroutines, and ai.onnxruntime.* (native runtime
            // resolves those names) → release-only instant
            // ClassNotFoundException / UnsatisfiedLinkError at first
            // composition. Owner's call ("function over polish, reliability
            // first"): ship UNMINIFIED until keep rules can be curated AND
            // verified on a real device — do not re-enable without one.
            isMinifyEnabled = false
            isShrinkResources = false
            // Rules file stays referenced for a future, device-tested re-enable.
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Release signing: reads keystore.properties (NOT committed; lives in
            // the delivery pack + local). CI/users without it get an unsigned
            // release build — assembleRelease still works, signing just skipped.
            val ksProps = Properties()
            val ksFile = rootProject.file("keystore.properties")
            if (ksFile.exists()) {
                ksProps.load(ksFile.inputStream())
                signingConfig = signingConfigs.create("release") {
                    storeFile = rootProject.file(ksProps.getProperty("storeFile"))
                    storePassword = ksProps.getProperty("storePassword")
                    keyAlias = ksProps.getProperty("keyAlias")
                    keyPassword = ksProps.getProperty("keyPassword")
                }
            }
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    // Jetpack Compose (Shield Noir design system)
    buildFeatures {
        compose = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    // tokenizer.json from Phase-4 export pipeline, copied into assets
    sourceSets {
        getByName("main") {
            assets.srcDirs("src/main/assets")
        }
    }

    packaging {
        jniLibs {
            useLegacyPackaging = false   // uncompressed .so -> mmap directly from APK
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    lint {
        abortOnError = false
    }
}

dependencies {
    // ONNX Runtime Mobile 1.32.0 — verified on Maven Central (Phase 1 audit)
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.32.0")

    // AndroidX core for NotificationCompat
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")

    // ── Compose: Shield Noir design system ────────────────────────────────────
    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.2")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // EncryptedSharedPreferences — API keys for the opt-in online mode
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    // SPEC-v2.3 §1: SHIELD HEARTBEAT — 6h vitals worker (OEM-killer mitigation)
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    // Coroutines for off-main-thread inference
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Unit tests (JVM) for Stage-1 rule engine golden tests
    testImplementation("junit:junit:4.13.2")
}
