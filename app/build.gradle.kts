plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Signature de release : keystore fourni par les variables ABWAR_KEYSTORE_* (secrets de la CI).
// Sans elles, assembleRelease produit un APK non signé.
val releaseKeystore: String? = System.getenv("ABWAR_KEYSTORE_PATH")

android {
    namespace = "io.github.snowballe.abwar"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "io.github.snowballe.abwar"
        minSdk = 26
        targetSdk = 37
        versionCode = (System.getenv("ABWAR_VERSION_CODE") ?: "1").toInt()
        versionName = System.getenv("ABWAR_VERSION_NAME") ?: "2.0.0-dev"
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = System.getenv("ABWAR_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ABWAR_KEY_ALIAS")
                keyPassword = System.getenv("ABWAR_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures { compose = true }
}

dependencies {
    implementation(project(":engine"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.core.ktx)
    debugImplementation(libs.compose.ui.tooling)
}
