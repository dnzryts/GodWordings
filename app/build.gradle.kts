plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    // One APK per phone processor type (the call engine is large); Play builds its own split from the bundle.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = false
        }
    }
    // Compress native libraries inside the APK: smaller download for sideloaded installs.
    packaging { jniLibs { useLegacyPackaging = true } }

    namespace = "com.biblewordings.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.biblewordings.app"
        minSdk = 26
        targetSdk = 36
        // CI passes the GitHub run number so every build can be installed over the previous one.
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "1.1." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
        // Agora App Certificate for call tokens. Comes from the AGORA_APP_CERTIFICATE GitHub secret at build
        // time and is never committed (the repository is public). Without it, calls only work on App-ID-only projects.
        buildConfigField("String", "AGORA_APP_CERTIFICATE", "\"" + (System.getenv("AGORA_APP_CERTIFICATE") ?: "").trim() + "\"")
    }

    // Signing (developer: Dinesh Kumar).
    // - If the GitHub secrets are set, CI signs with the private release key (for the Play Store).
    // - Otherwise every build uses the fixed test key committed in app/signing/, so updates
    //   install over the previous version. This test key is public; don't use it on the Play Store.
    val keystorePath = System.getenv("SIGNING_KEYSTORE_PATH")
    signingConfigs {
        create("test") {
            storeFile = file("signing/godwordings-test.jks")
            storePassword = "godwordings-test"
            keyAlias = "godwordings-test"
            keyPassword = "godwordings-test"
        }
        if (keystorePath != null && file(keystorePath).exists()) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS") ?: "godwordings"
                keyPassword = System.getenv("KEY_PASSWORD") ?: System.getenv("KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("test")
        }
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("test")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation(project(":shared"))
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("com.pierfrancescosoffritti.androidyoutubeplayer:core:13.1.0")
    implementation("androidx.credentials:credentials:1.5.0")
    // Agora: core audio/video calling + AI noise suppression only (the full SDK adds many unused extensions).
    implementation("io.agora.rtc:full-rtc-basic:4.6.4")
    implementation("io.agora.rtc:ains:4.6.4")
    implementation("io.agora.rtc:full-screen-sharing:4.6.4")
    // Instant notifications (Firebase Cloud Messaging); sent by push-worker/ on Cloudflare.
    implementation(platform("com.google.firebase:firebase-bom:33.16.0"))
    implementation("com.google.firebase:firebase-messaging")
    // Removes the background from the pastor's photo for verse cards (on the phone, free).
    implementation("com.google.android.gms:play-services-mlkit-subject-segmentation:16.0.0-beta1")
    implementation("com.google.android.gms:play-services-base:18.5.0")   // ModuleInstall: downloads the remover on first use
    implementation("androidx.credentials:credentials-play-services-auth:1.5.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
