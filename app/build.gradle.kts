plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "app.snorelog"
    compileSdk = 36
    defaultConfig {
        applicationId = "app.snorelog"
        minSdk = 29
        targetSdk = 36
        versionCode = 88
        versionName = "0.64"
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
        // Google Play upload key. CI writes it from secrets; without it, release builds use the debug key above.
        create("upload") {
            val ks = file("upload.keystore")
            if (ks.exists()) {
                storeFile = ks
                storePassword = System.getenv("UPLOAD_STORE_PASSWORD")
                keyAlias = System.getenv("UPLOAD_KEY_ALIAS")
                keyPassword = System.getenv("UPLOAD_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName(if (file("upload.keystore").exists()) "upload" else "debug")
        }
    }
    lint {
        // Report everything in the CI log; only real errors in release builds (lintVital) stop the build
        abortOnError = false
        textReport = true
        textOutput = file("stdout")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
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
