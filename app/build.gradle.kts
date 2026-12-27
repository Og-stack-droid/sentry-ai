import java.net.URI
import java.security.MessageDigest

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.sentryai.app"
    // Compose 1.13 requires compileSdk 37.1 or newer.
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.sentryai.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 4
        versionName = "0.7.0"
        // Phones only; leaves out emulator libraries to keep the APK smaller.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    buildTypes {
        release {
            // Shrinking and signing are configured in Phase 8.
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.viewmodel.compose)

    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.mediapipe.tasks.vision)
    implementation(libs.androidx.room.runtime)
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)
}

// The model is fetched once at build time and checked, so the app itself stays offline.
// Source and checksum are the ones MediaPipe's official Android sample uses.
val downloadModel = tasks.register("downloadModel") {
    val target = layout.projectDirectory.file("src/main/assets/efficientdet_lite0.tflite").asFile
    val url = "https://huggingface.co/litert-community/MediaPipe-ObjectDetector-EfficientDet-Lite0/" +
        "resolve/2c3b3e2fc45b9fddf8ef8ad03a63ca874458add6/efficientdet_lite0_int8.tflite"
    val sha256 = "0720bf247bd76e6594ea28fa9c6f7c5242be774818997dbbeffc4da460c723bb"
    outputs.file(target)
    doLast {
        fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256")
            .digest(bytes).joinToString("") { "%02x".format(it) }
        if (target.exists() && hash(target.readBytes()) == sha256) return@doLast
        val bytes = URI(url).toURL().openStream().use { it.readBytes() }
        check(hash(bytes) == sha256) { "Model checksum does not match" }
        target.parentFile.mkdirs()
        target.writeBytes(bytes)
    }
}
tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(downloadModel) }
