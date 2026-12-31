import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// CI release signing: set by the release workflow from repository secrets.
// Local builds without these variables keep the debug certificate (sideload only).
val orbitKeystorePath = System.getenv("ORBIT_KEYSTORE_PATH")
val orbitKeystorePassword = System.getenv("ORBIT_KEYSTORE_PASSWORD")
val orbitKeyAlias = System.getenv("ORBIT_KEY_ALIAS")
val orbitKeyPassword = System.getenv("ORBIT_KEY_PASSWORD")
val hasOrbitSigning = listOf(orbitKeystorePath, orbitKeystorePassword, orbitKeyAlias, orbitKeyPassword)
    .all { !it.isNullOrBlank() }

android {
    namespace = "com.pieceofsheit.watchremote.wear"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.pieceofsheit.watchremote"
        minSdk = 30
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    signingConfigs {
        if (hasOrbitSigning) {
            create("orbit") {
                storeFile = file(orbitKeystorePath!!)
                storePassword = orbitKeystorePassword
                keyAlias = orbitKeyAlias
                keyPassword = orbitKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = if (hasOrbitSigning) {
                signingConfigs.getByName("orbit")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.animation)
    implementation(libs.wear.compose.material)
    implementation(libs.wear.compose.foundation)
    implementation(libs.androidx.wear.tiles)
    implementation(libs.androidx.wear.protolayout.material3)

    implementation(libs.play.services.wearable)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)

    debugImplementation(libs.androidx.compose.ui.tooling)
}
