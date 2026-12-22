import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.boxstream.player"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.boxstream.player"
        minSdk = 24
        targetSdk = 34
        versionCode = 321
        versionName = "3.2.1"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("direct") {
            dimension = "distribution"
            buildConfigField("boolean", "IS_STORE_BUILD", "false")
            buildConfigField("boolean", "ENABLE_SELF_OTA", "true")
            buildConfigField("String", "DEFAULT_SERVER_URL", "\"https://boxstream.stream\"")
        }
        create("store") {
            dimension = "distribution"
            buildConfigField("boolean", "IS_STORE_BUILD", "true")
            buildConfigField("boolean", "ENABLE_SELF_OTA", "false")
            buildConfigField("String", "DEFAULT_SERVER_URL", "\"\"")
        }
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = false
        }
    }

    signingConfigs {
        create("release") {
            val ksFile = file("../keystore/boxstream-release.jks")
            val localPropsFile = file("../local.properties")
            val localProps = Properties().apply {
                if (localPropsFile.exists()) localPropsFile.inputStream().use { load(it) }
            }
            val ksPass: String = System.getenv("BOXSTREAM_KS_PASS")
                ?: localProps.getProperty("boxstream.ks.pass")
                ?: ""
            if (ksFile.exists() && ksPass.isNotBlank()) {
                storeFile = ksFile
                storePassword = ksPass
                keyAlias = "boxstream"
                keyPassword = ksPass
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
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
            signingConfig = signingConfigs.getByName("release")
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

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Media3 Hardware ExoPlayer (4K HEVC/H.265/AV1, HLS, MPEG-TS, OkHttp)
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.4.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.4.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")

    // LibVLC 3.6.5 built-in software FFmpeg fallback engine (H.264/HEVC/MPEG2/AC3/EAC3/DTS)
    implementation("org.videolan.android:libvlc-all:3.6.5")

    // Network, JSON, Images, Coroutines
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
