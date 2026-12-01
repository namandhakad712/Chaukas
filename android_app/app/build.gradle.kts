// Frugal Shield — app module. Pinned versions from the Phase-1 runtime audit.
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
        versionCode = 1
        versionName = "1.0.0"
        // Base APK stays small: the INT4 ONNX model ships via Play Asset Delivery
        // (install-time asset pack 'models', ~420 MB) — not inside the APK.
        // ORT native libs: arm64-v8a only (target class is 4GB LPDDR4X phones; keeps APK < 15MB base)
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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

    // Coroutines for off-main-thread Stage-2 inference
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Unit tests (JVM) for Stage-1 rule engine golden tests
    testImplementation("junit:junit:4.13.2")
}
