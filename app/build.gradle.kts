plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Firebase (FCM): mandeha raha mbola misy ny google-services.json ao amin'ny app/. Raha tsy misy, mbola mandeha ny build.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

android {
    namespace = "com.jimpraise.instru"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.jimpraise.instru"
        minSdk = 26
        targetSdk = 34
        versionCode = 16
        versionName = "1.4.5"
        if (project.hasProperty("testSuffix")) applicationIdSuffix = ".test"
    }

    signingConfigs {
        create("jim") {
            storeFile = file("jim.keystore")
            storePassword = System.getenv("JIM_KEYSTORE_PASSWORD") ?: "jim123456"
            keyAlias = System.getenv("JIM_KEY_ALIAS") ?: "jim"
            keyPassword = System.getenv("JIM_KEY_PASSWORD") ?: "jim123456"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("jim")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("jim")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.fragment:fragment-ktx:1.7.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.2")
    implementation("androidx.biometric:biometric:1.1.0")

    implementation("androidx.media3:media3-exoplayer:1.3.1")
    implementation("androidx.media3:media3-session:1.3.1")
    implementation("androidx.media3:media3-common:1.3.1")
    implementation("com.google.guava:guava:33.2.1-android")

    implementation(platform("com.google.firebase:firebase-bom:33.1.2"))
    implementation("com.google.firebase:firebase-messaging")
}
