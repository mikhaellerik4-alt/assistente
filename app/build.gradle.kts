plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Valores injetados pelo GitHub Actions (veja .github/workflows/release.yml)
val repo = (project.findProperty("githubRepo") as String?) ?: "OWNER/REPO"
val vName = (project.findProperty("appVersionName") as String?) ?: "0.0.1"
val vCode = (project.findProperty("appVersionCode") as String?)?.toInt() ?: 1

android {
    namespace = "com.exemplo.assistente"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.exemplo.assistente"
        minSdk = 29
        targetSdk = 34
        versionCode = vCode
        versionName = vName
        buildConfigField("String", "GITHUB_REPO", "\"$repo\"")
    }
    buildFeatures { buildConfig = true }

    val keystorePath = System.getenv("KEYSTORE_PATH")
    signingConfigs {
        create("release") {
            if (keystorePath != null) {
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
            if (keystorePath != null) signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    lint {
        // não travar o build de release por avisos do lint
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-ktx:1.9.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("ai.picovoice:porcupine-android:3.0.2") // use a versão mais recente
}
