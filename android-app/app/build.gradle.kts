plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.yourname.remotephone"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.yourname.remotephone"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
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

    buildFeatures {
        viewBinding = false
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.activity:activity-ktx:1.9.1")

    // WebRTC for screen + audio streaming
    implementation("io.github.webrtc-sdk:android:114.5735.09")

    // WebSocket signaling client
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // File access helpers
    implementation("androidx.documentfile:documentfile:1.0.1")

    // JSON (org.json is built into Android, no dependency needed)
}
