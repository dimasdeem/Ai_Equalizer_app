import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

val generatedVersionCode = (System.currentTimeMillis() / 1_000L).toInt()
require(generatedVersionCode in 1..2_100_000_000) {
    "versionCode epoch di luar rentang Android yang didukung"
}
val generatedVersionName = LocalDate.now(ZoneId.of("Asia/Jakarta"))
    .format(DateTimeFormatter.ofPattern("dd.MM.yy"))

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.aiequalizer.hck"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.aiequalizer.hck"
        minSdk = 29
        targetSdk = 36
        versionCode = generatedVersionCode
        versionName = generatedVersionName
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.08.00"))
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("com.google.code.gson:gson:2.13.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
}
