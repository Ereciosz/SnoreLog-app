plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "app.snorelog"
    compileSdk = 35
    defaultConfig {
        applicationId = "app.snorelog"
        minSdk = 29
        targetSdk = 35
        versionCode = 87
        versionName = "0.63.4"
    }
    signingConfigs {
        getByName("debug") {
            val ks = file("debug.keystore")
            if (ks.exists()) {
                storeFile = ks
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    // LiteRT is TensorFlow Lite under its new name (same org.tensorflow.lite API). Unlike tensorflow-lite 2.16.1,
    // its native library is built for 16 KB memory pages, which newer phones use (Android 15+).
    implementation("com.google.ai.edge.litert:litert:1.4.0")
    // No direct imports, but AndroidX startup/profile installer need Guava's ListenableFuture at launch. Removing it crashes the app on start.
    implementation("com.google.guava:guava:33.3.1-android")
}
