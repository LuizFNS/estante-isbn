import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "io.github.luizfns.estante"
    compileSdk = 34

    defaultConfig {
        applicationId = "io.github.luizfns.estante"
        minSdk = 26
        targetSdk = 34
        versionCode = 10
        versionName = "1.8.0"

        // repositório de onde o app busca atualizações (aba Ajustes)
        buildConfigField("String", "REPOSITORIO", "\"LuizFNS/estante-isbn\"")
    }

    // Assinatura da release: android/keystore.properties (fora do git) ou variáveis de ambiente.
    val chave = Properties().apply {
        rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
    }
    fun valor(nome: String, env: String) = chave.getProperty(nome) ?: System.getenv(env)
    val arquivoChave = valor("storeFile", "ESTANTE_KEYSTORE")

    signingConfigs {
        if (arquivoChave != null) {
            create("release") {
                storeFile = file(arquivoChave)
                storePassword = valor("storePassword", "ESTANTE_KEYSTORE_PASSWORD")
                keyAlias = valor("keyAlias", "ESTANTE_KEY_ALIAS")
                keyPassword = valor("keyPassword", "ESTANTE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
        buildConfig = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.02")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.navigation:navigation-compose:2.8.1")

    // Banco local (SQLite)
    val room = "2.6.1"
    implementation("androidx.room:room-runtime:$room")
    implementation("androidx.room:room-ktx:$room")
    ksp("androidx.room:room-compiler:$room")

    // Câmera + leitura de código de barras (funciona offline)
    val camerax = "1.3.4"
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("androidx.camera:camera-view:$camerax")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")

    // Lembretes da Leitura Coletiva (sobrevivem a reinícios, sem permissão de alarme exato)
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    // Capas
    implementation("io.coil-kt:coil-compose:2.7.0")

    testImplementation("junit:junit:4.13.2")
    // org.json de verdade nos testes (o do android.jar é só stub)
    testImplementation("org.json:json:20240303")
}
