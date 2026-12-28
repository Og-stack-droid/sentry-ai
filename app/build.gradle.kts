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
        versionCode = 11
        versionName = "0.15.0"
        // Phones only; leaves out emulator libraries to keep the APK smaller.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    // A private key from the environment if there is one, otherwise the debug key.
    val keystorePath = System.getenv("SENTRY_KEYSTORE")
    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("SENTRY_KEYSTORE_PASSWORD")
                keyAlias = "sentry"
                keyPassword = System.getenv("SENTRY_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // Shrinking stays off until a shrunk build has been tested on a device.
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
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

// Models are fetched once at build time and checked, so detection works offline.
// Sources and checksums are the ones MediaPipe's official Android samples use.
val downloadModel = tasks.register("downloadModel") {
    val assets = layout.projectDirectory.dir("src/main/assets").asFile
    val base = "https://huggingface.co/litert-community/"
    val models = listOf(
        Triple(
            "efficientdet_lite0.tflite",
            base + "MediaPipe-ObjectDetector-EfficientDet-Lite0/resolve/" +
                "2c3b3e2fc45b9fddf8ef8ad03a63ca874458add6/efficientdet_lite0_int8.tflite",
            "0720bf247bd76e6594ea28fa9c6f7c5242be774818997dbbeffc4da460c723bb",
        ),
        Triple(
            "efficientdet_lite2.tflite",
            base + "MediaPipe-ObjectDetector-EfficientDet-Lite2/resolve/" +
                "50785e6df46b2549e3e3608fa9f0d238f345f482/efficientdet_lite2_float32.tflite",
            "ad2abbf2b4e10585e15176fd7b5ef03c28dda959ae26fc142549fdd1814db91d",
        ),
        Triple(
            "mobilenet_v3_small.tflite",
            base + "MediaPipe-ImageEmbedder-MobileNet-V3-Small/resolve/main/mobilenet_v3_small.tflite",
            "bbbb4c51a55a53905af1daec995ca1aae355046f8839bb8c9f5ce9271394bc40",
        ),
    )
    outputs.files(models.map { File(assets, it.first) })
    doLast {
        fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256")
            .digest(bytes).joinToString("") { "%02x".format(it) }
        assets.mkdirs()
        models.forEach { (name, url, sha256) ->
            val target = File(assets, name)
            if (target.exists() && hash(target.readBytes()) == sha256) return@forEach
            val bytes = URI(url).toURL().openStream().use { it.readBytes() }
            check(hash(bytes) == sha256) { "Checksum does not match for $name" }
            target.writeBytes(bytes)
        }
    }
}
tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(downloadModel) }
