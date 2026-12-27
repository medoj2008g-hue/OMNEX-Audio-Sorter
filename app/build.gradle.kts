plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val hasOmnexSigningKey = listOf(
    "OMNEX_SIGNING_STORE_FILE",
    "OMNEX_SIGNING_STORE_PASSWORD",
    "OMNEX_SIGNING_KEY_ALIAS",
    "OMNEX_SIGNING_KEY_PASSWORD"
).all { !System.getenv(it).isNullOrBlank() }

android {
    namespace = "com.omnex.audiosorter"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.omnex.audiosorter"
        minSdk = 30
        targetSdk = 35
        versionCode = 4
        versionName = "1.3"
    }

    signingConfigs {
        if (hasOmnexSigningKey) {
            create("omnexPermanent") {
                storeFile = file(checkNotNull(System.getenv("OMNEX_SIGNING_STORE_FILE")))
                storePassword = checkNotNull(System.getenv("OMNEX_SIGNING_STORE_PASSWORD"))
                keyAlias = checkNotNull(System.getenv("OMNEX_SIGNING_KEY_ALIAS"))
                keyPassword = checkNotNull(System.getenv("OMNEX_SIGNING_KEY_PASSWORD"))
            }
        }
    }

    buildTypes {
        getByName("debug") {
            if (hasOmnexSigningKey) {
                signingConfig = signingConfigs.getByName("omnexPermanent")
            }
        }
    }

    buildFeatures {
        compose = true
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
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
