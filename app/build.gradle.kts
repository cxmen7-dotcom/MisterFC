plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.example.misterfc"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.misterfc"
        minSdk = 24
        targetSdk = 35
        versionCode = 59
        versionName = "1.0"
    }

    signingConfigs {
        // Llave fija del proyecto (llega como secreto de GitHub): así cada actualización lleva la misma firma y se
        // instala encima de la anterior sin desinstalar. Si no hay llave, se usa la de depuración (cambia en cada compilación).
        val ksPath = System.getenv("NL_KEYSTORE")
        if (ksPath != null && file(ksPath).exists()) {
            create("nextlegend") {
                storeFile = file(ksPath)
                storePassword = System.getenv("NL_STORE_PASS")
                keyAlias = "nextlegend"
                keyPassword = System.getenv("NL_STORE_PASS")
            }
        }
    }

    buildTypes {
        release {
            // Versión optimizada (mucho más fluida que debug).
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("nextlegend") ?: signingConfigs.getByName("debug")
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
}

dependencies {
    implementation(project(":engine"))

    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    // Anuncios (AdMob). Es lo único del proyecto que necesita internet.
    implementation("com.google.android.gms:play-services-ads:23.6.0")

    // Reconocimiento de texto en el teléfono (sin internet) para revisar el escudo personalizado.
    implementation("com.google.mlkit:text-recognition:16.0.1")
}
