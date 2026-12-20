plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.upbhulekh.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.upbhulekh.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 12
        versionName = "1.11.0"
    }

    buildFeatures {
        compose = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    // One stable signing key for every build (committed in repo on purpose:
    // personal unofficial app). Without this, each CI run used a fresh
    // random debug key and Android refused to install updates over the
    // old app. NOTE: key in a public repo means anyone can sign an APK
    // with this identity — acceptable here, do not reuse for anything else.
    signingConfigs {
        create("stable") {
            storeFile = file("upbhulekh.keystore")
            storePassword = "upbhulekh"
            keyAlias = "upbhulekh"
            keyPassword = "upbhulekh"
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("stable")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isDebuggable = true
            signingConfig = signingConfigs.getByName("stable")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.0")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation(platform("androidx.compose:compose-bom:2024.05.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.0")
}
