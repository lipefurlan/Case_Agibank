import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// URL do backend (IA + reviews). Por padrão é o backend já publicado no Railway, então quem
// clona o repositório vê a IA sem configurar nada. A URL não é segredo: a chave da Anthropic
// fica só no servidor. Para trocar ou desligar, use o local.properties (não vai pro Git):
//   backendUrl=https://outro-app.up.railway.app/   -> usa outro backend
//   backendUrl=                                     -> vazio: esconde IA e reviews (só TVmaze)
val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val defaultBackendUrl = "https://caseagibank-production.up.railway.app/"
val backendUrl: String = (localProps.getProperty("backendUrl") ?: System.getenv("BACKEND_URL") ?: defaultBackendUrl).trim()

// Versão do Git que gerou o APK: o hash curto do commit (ex.: "a26b9f4") e a branch.
// Aparece no rodapé da lista, para saber exatamente qual código está rodando no aparelho.
// Sem git (ex.: ZIP baixado), cai para "local".
fun git(vararg args: String): String = runCatching {
    providers.exec {
        commandLine("git", *args)
        isIgnoreExitValue = true
    }.standardOutput.asText.get().trim()
}.getOrDefault("").ifBlank { "local" }
val gitSha = git("rev-parse", "--short", "HEAD")
val gitBranch = git("rev-parse", "--abbrev-ref", "HEAD")

android {
    namespace = "com.felipe.tvshows"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.felipe.tvshows"
        minSdk = 24 // Android 7.0: roda em celular antigo
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        buildConfigField("String", "TVMAZE_BASE_URL", "\"https://api.tvmaze.com/\"")
        buildConfigField("String", "BACKEND_URL", "\"$backendUrl\"")
        buildConfigField("String", "GIT_SHA", "\"$gitSha\"")
        buildConfigField("String", "GIT_BRANCH", "\"$gitBranch\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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
    testOptions {
        // Permite chamar android.util.Log & cia nos testes de JVM sem estourar exceção.
        unitTests.isReturnDefaultValues = true
        // O teste de UI (Robolectric) precisa enxergar os recursos: strings, fontes, cores.
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.systemProperty("roborazzi.test.record", "true")
            it.systemProperty("screenshots.enabled", System.getenv("SCREENSHOTS") ?: "false")
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.datastore.preferences)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.koin.android)

    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.coil.compose)

    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    // Teste de tela Compose rodando na JVM (Robolectric simula o Android, sem emulador).
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.coil.test)
    debugImplementation(libs.compose.ui.test.manifest)
}
