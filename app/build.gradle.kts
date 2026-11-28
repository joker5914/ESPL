plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.gms.google-services")
}

// Stable signing: CI provides these env vars from GitHub secrets so every
// App Distribution build installs as an update over the previous one.
// Local builds without them fall back to the default debug key.
val esplKeystorePath: String? = System.getenv("ESPL_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }

android {
    namespace = "com.purcell.esp32lights"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.purcell.esp32lights"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "0.2.0"
    }

    signingConfigs {
        if (esplKeystorePath != null) {
            create("stable") {
                storeFile = file(esplKeystorePath)
                storePassword = System.getenv("ESPL_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ESPL_KEY_ALIAS")
                keyPassword = System.getenv("ESPL_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        getByName("debug") {
            if (esplKeystorePath != null) {
                signingConfig = signingConfigs.getByName("stable")
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.02.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.7")

    implementation(platform("com.google.firebase:firebase-bom:33.9.0"))
    implementation("com.google.firebase:firebase-auth-ktx")
    implementation("com.google.firebase:firebase-database-ktx")
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
}
