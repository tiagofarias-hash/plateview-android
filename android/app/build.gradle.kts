import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
    id("io.github.takahirom.roborazzi")
}

// Valores de configuração: defina em android/local.properties (não vai para o Git)
// ou como variáveis de ambiente no build.
val props = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun config(nome: String, padrao: String) = props.getProperty(nome) ?: System.getenv(nome) ?: padrao

base.archivesName.set("PlateView")

android {
    namespace = "br.com.plateview.app"
    compileSdk = 36

    defaultConfig {
        // ID da loja (depois de publicado na Play Store não muda mais). Os APKs de teste (debug) usam um ID próprio
        // (.teste), que instala ao lado do app antigo e não conflita com a versão da loja; release e bundle usam o da loja.
        val paraLoja = gradle.startParameter.taskNames.any { it.contains("release", ignoreCase = true) || it.contains("bundle", ignoreCase = true) }
        applicationId = config("APP_ID", if (paraLoja) "br.com.plateview.app" else "br.com.plateview.app.teste")
        minSdk = 26
        targetSdk = 36
        // No GitHub cada compilação ganha um número maior, para o Android aceitar a atualização.
        versionCode = (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1)
        versionName = "0.1.0"

        buildConfigField("String", "CHAVE_TESTE", "\"${config("CHAVE_TESTE", "")}\"")
        buildConfigField("String", "API_URL", "\"${config("API_URL", "http://10.0.2.2:8787")}\"")
    }

    // Chave fixa só para os APKs de teste: assim cada APK novo instala por cima do anterior.
    // Não serve para a Play Store (a versão de loja usa outra chave, guardada fora do Git).
    signingConfigs {
        getByName("debug") {
            storeFile = file("teste.keystore")
            storePassword = "pratocerto-teste"
            keyAlias = "teste"
            keyPassword = "pratocerto-teste"
        }
        // Chave de upload da Play Store: o arquivo e as senhas vêm de variáveis de ambiente (segredos do GitHub), nunca do Git.
        if (System.getenv("UPLOAD_KEYSTORE") != null) {
            create("loja") {
                storeFile = file(System.getenv("UPLOAD_KEYSTORE"))
                storePassword = System.getenv("UPLOAD_SENHA")
                keyAlias = System.getenv("UPLOAD_ALIAS") ?: "upload"
                keyPassword = System.getenv("UPLOAD_SENHA")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("loja")?.let { signingConfig = it }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // A tabela TACO fica em /data na raiz do repositório e é usada pelo app e pelo servidor.
    sourceSets["main"].assets.srcDir(rootProject.file("../data"))
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.06.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.exifinterface:exifinterface:1.4.1")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.1")

    implementation("androidx.room:room-runtime:2.7.2")
    implementation("androidx.room:room-ktx:2.7.2")
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    ksp("androidx.room:room-compiler:2.7.2")

    implementation("com.android.billingclient:billing-ktx:8.0.0")
    // Passos e exercício (Samsung Health, Strava, Garmin etc. gravam aqui).
    implementation("androidx.health.connect:connect-client:1.1.0")

    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.44.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.44.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
}
