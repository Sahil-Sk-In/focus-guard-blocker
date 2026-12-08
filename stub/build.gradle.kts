plugins {
    id("com.android.application")
}

android {
    namespace = "com.focusguard.stub"
    compileSdk = 35

    defaultConfig {
        minSdk = 24
        targetSdk = 35
        versionCode = 2147483647
        versionName = "999.0.0"
    }

    buildFeatures {
        resValues = true
    }

    flavorDimensions += "target"
    productFlavors {
        create("instagram") {
            dimension = "target"
            applicationId = "com.instagram.android"
            resValue("string", "app_name", "Instagram Guard")
        }
        create("freefire") {
            dimension = "target"
            applicationId = "com.dts.freefireth"
            resValue("string", "app_name", "Free Fire Guard")
        }
        create("freefiremax") {
            dimension = "target"
            applicationId = "com.dts.freefiremax"
            resValue("string", "app_name", "Free Fire MAX Guard")
        }
        create("freefireindia") {
            dimension = "target"
            applicationId = "com.garena.game.ffi"
            resValue("string", "app_name", "Free Fire India Guard")
        }
        create("venice") {
            dimension = "target"
            applicationId = "com.ai.venice"
            resValue("string", "app_name", "Venice Guard")
        }
        create("litube") {
            dimension = "target"
            applicationId = "com.hhst.litube"
            resValue("string", "app_name", "Litube Guard")
        }
    }

    signingConfigs {
        create("release") {
            val keystorePath = System.getenv("KEYSTORE_PATH")
            if (!keystorePath.isNullOrBlank() && file(keystorePath).exists()) {
                storeFile = file(keystorePath)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }
}
