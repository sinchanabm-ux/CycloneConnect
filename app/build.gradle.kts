import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)

    id("com.google.gms.google-services")
    id("com.google.devtools.ksp") version "2.2.10-2.0.2"
}

// The demo server address. Override it in local.properties, e.g.
// SOS_BACKEND_BASE_URL=http://192.168.1.5:8000
// The default reaches the host computer from the Android emulator.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val sosBackendBaseUrl: String =
    localProperties.getProperty("SOS_BACKEND_BASE_URL")?.trim()?.takeIf { it.isNotEmpty() }
        ?: "http://10.0.2.2:8000"
val releaseBackendUrl: String =
    localProperties.getProperty("SOS_BACKEND_RELEASE_URL")?.trim().orEmpty()

tasks.matching { it.name == "preReleaseBuild" }.configureEach {
    val url = releaseBackendUrl
    doFirst {
        require(url.startsWith("https://")) {
            "Set SOS_BACKEND_RELEASE_URL=https://... in local.properties"
        }
    }
}

android {
    namespace = "com.example.cycloneconnect"

    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.example.cycloneconnect"
        minSdk = 24
        targetSdk = 37

        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField(
            "String",
            "SOS_BACKEND_BASE_URL",
            "\"$sosBackendBaseUrl\""
        )
    }

    buildTypes {
        release {
            buildConfigField("String", "SOS_BACKEND_BASE_URL", "\"$releaseBackendUrl\"")
            optimization {
                enable = false
            }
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

    lint {
        disable += "ExifInterface"
    }
}

dependencies {
    // Room: persistent local storage for volunteer assistance requests
    implementation("androidx.room:room-runtime:2.8.4")
    implementation("androidx.room:room-ktx:2.8.4")
    implementation(libs.androidx.compose.animation)
    ksp("androidx.room:room-compiler:2.8.4")

    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)

    implementation(libs.androidx.compose.material.icons.extended)

    // Navigation
    implementation(libs.androidx.navigation.compose)

    // Firebase
    implementation(platform("com.google.firebase:firebase-bom:34.15.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")

    // Google Sign-In / Credential Manager
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    // ONNX Runtime for Android
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.20.0")

    // Location
    implementation("com.google.android.gms:play-services-location:21.3.0")

    // Regional News - Networking
    implementation(libs.retrofit)
    implementation(libs.okhttp)

    // Kotlin Serialization
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.retrofit.kotlinx.serialization)

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2")

    // Lifecycle and ViewModel
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // DataStore
    implementation("androidx.datastore:datastore-preferences:1.1.7")

    // MapLibre
    implementation("org.maplibre.gl:android-sdk:13.8.0")

    // WorkManager for SOS background synchronization
    implementation("androidx.work:work-runtime-ktx:2.10.1")

    // Unit testing
    testImplementation(libs.junit)
    // Real org.json for JVM tests; android.jar only has stubs.
    testImplementation("org.json:json:20240303")

    // Android testing
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)

    // Debugging
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}