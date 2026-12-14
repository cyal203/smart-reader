import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.smartreader.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.smartreader.app"
        minSdk = 24
        targetSdk = 35
        versionCode = 4
        versionName = "1.0.3"

        // Repositório PÚBLICO usado para verificar atualizações (GitHub Releases).
        // Formato "owner/repo" — troque após criar o repositório no GitHub.
        buildConfigField("String", "UPDATE_REPO", "\"cyal203/smart-reader\"")
        buildConfigField("String", "APP_NAME", "\"Smart Reader\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("ci") {
            val path = System.getenv("ANDROID_KEYSTORE_PATH")
            if (!path.isNullOrBlank()) {
                storeFile = file(path)
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD") ?: "android"
                keyAlias = System.getenv("ANDROID_KEY_ALIAS") ?: "androiddebugkey"
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD") ?: "android"
            }
        }
        create("release") {
            // keystore.properties na raiz (não versionado) — ver docs/INSTALACAO.md
            val props = rootProject.file("keystore.properties")
            if (props.exists()) {
                val p = Properties().apply {
                    props.inputStream().use { load(it) }
                }
                storeFile = rootProject.file(p.getProperty("storeFile", ""))
                storePassword = p.getProperty("storePassword")
                keyAlias = p.getProperty("keyAlias")
                keyPassword = p.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // Prioridade: keystore.properties > env CI > chave debug.
            val hasReleaseKeys = rootProject.file("keystore.properties").exists()
            val hasCiKeys = !System.getenv("ANDROID_KEYSTORE_PATH").isNullOrBlank()
            signingConfig = when {
                hasReleaseKeys -> signingConfigs.getByName("release")
                hasCiKeys -> signingConfigs.getByName("ci")
                else -> signingConfigs.getByName("debug")
            }
            isMinifyEnabled = true
            isShrinkResources = true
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
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/DEPENDENCIES"
            excludes += "/META-INF/LICENSE*"
            excludes += "/META-INF/NOTICE*"
            excludes += "/META-INF/INDEX.LIST"
            excludes += "/META-INF/*.kotlin_module"
        }
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    // Core
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.activity:activity-compose:1.9.0")

    // Compose
    implementation(platform("androidx.compose:compose-bom:2025.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.animation:animation")

    // Navegação
    implementation("androidx.navigation:navigation-compose:2.8.9")

    // Banco de dados
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")

    // Configurações (DataStore)
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // Imagens (capas)
    implementation("io.coil-kt:coil-compose:2.6.0")
    implementation("androidx.palette:palette-ktx:1.0.0")

    // Áudio: música ambiente (ExoPlayer/Media3)
    implementation("androidx.media3:media3-exoplayer:1.3.1")
    implementation("androidx.media3:media3-session:1.3.1")

    // HTTP (GitHub Releases / Drive REST)
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // Trabalho agendado (verificação de atualizações)
    implementation("androidx.work:work-runtime-ktx:2.9.0")

    // Parsers de documento
    implementation("org.jsoup:jsoup:1.24.1")                       // HTML/limpeza de markup
    implementation("com.googlecode.juniversalchardet:juniversalchardet:1.0.3") // detecção de charset

    // OCR (PDF digitalizado / texto em imagem)
    implementation("com.google.mlkit:text-recognition:16.0.1")

    // Google Sign-In (Google Drive)
    implementation("com.google.android.gms:play-services-auth:21.2.0")
    // Google Drive API (lista e download de arquivos da nuvem)
    implementation("com.google.api-client:google-api-client-android:2.2.0")
    implementation("com.google.apis:google-api-services-drive:v3-rev20220815-2.0.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    testImplementation("androidx.room:room-testing:2.8.5")
}
