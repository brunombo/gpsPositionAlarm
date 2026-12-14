plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// La signature « release » n'est active que si les variables d'environnement
// sont fournies (secrets GitHub). Aucun secret n'est écrit dans le dépôt.
val keystorePath: String? = System.getenv("ANDROID_KEYSTORE_PATH")

android {
    namespace = "fr.brunomenon.alarmeproximite"
    compileSdk = 35

    defaultConfig {
        applicationId = "fr.brunomenon.alarmeproximite"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (keystorePath != null) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    // Carte OpenStreetMap, sans clé d'API.
    implementation("org.osmdroid:osmdroid-android:6.1.20")
}
