plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// The 3D shelf's speed test: Ryzer's own engine (app/.../room) plus one screen. Not part of Ryzer OS itself.
android {
    namespace = "com.ryzer.os.demo"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ryzer.os.demo"
        minSdk = 23
        targetSdk = 35
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "4.0-demo"
    }

    signingConfigs {
        create("ryzer") {
            storeFile = file(System.getenv("RYZER_KEYSTORE") ?: "../app/ryzer.jks")
            storePassword = System.getenv("RYZER_KEYSTORE_PASSWORD") ?: "ryzeros"
            keyAlias = System.getenv("RYZER_KEY_ALIAS") ?: "ryzer"
            keyPassword = System.getenv("RYZER_KEY_PASSWORD") ?: "ryzeros"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("ryzer")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    sourceSets["main"].kotlin.srcDir("../app/src/main/java/com/ryzer/os/room")
}

dependencies { testImplementation("junit:junit:4.13.2") }
