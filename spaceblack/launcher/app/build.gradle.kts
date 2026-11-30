plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "dev.spaceblack.launcher"
    compileSdk = 34
    buildToolsVersion = "34.0.0"

    defaultConfig {
        applicationId = "dev.spaceblack.launcher"
        minSdk = 30            // Echo Show 5 runs LineageOS 18.1 / Kiosk Satellite (Android 11)
        // targetSdk 28 keeps WifiManager.setWifiEnabled and BluetoothAdapter.enable working for Quick Controls on Android 11.
        // The app is sideloaded onto one known device; see spaceblack/launcher/README.md.
        targetSdk = 28
        versionCode = 13
        versionName = "0.1.12"
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                // Optional offline mode: point at a folder holding android-all-instrumented jars (see README).
                System.getenv("ROBOLECTRIC_DEPS_DIR")?.let { dir ->
                    it.systemProperty("robolectric.offline", "true"); it.systemProperty("robolectric.dependency.dir", dir)
                }
                it.maxHeapSize = "2g"
            }
        }
    }
    lint {
        // Deliberate: low targetSdk for Quick Controls (see above).
        disable += setOf("ExpiredTargetSdkVersion", "OldTargetApi")
        abortOnError = false
    }
}

dependencies {
    // JVM screen tests only (not shipped): Robolectric renders the real views with native graphics.
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("org.robolectric:nativeruntime-dist-compat:1.0.17")   // newer patch of the native graphics runtime
}
