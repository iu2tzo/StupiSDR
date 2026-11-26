import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// ── Versione ────────────────────────────────────────────────────────────────
// Numero di versione: version.properties (chiave "version", lo decide l'utente). Nome: AAAAMMGG.<versione><suffisso>
// N = chiave "build" di version.properties: NON sale da sola, la alza l'utente (via l'agente) a ogni cambiamento
// importante; le build di debug ripetute riusano lo stesso N. Suffisso e versionCode:
//   debug   (assembleDebug)   -> 0.2d46   code 246
//   release (assembleRelease) -> 0.2r46   code 246   (APK firmato)
//   Play    (bundleRelease)   -> 0.246    code 246   (AAB per Google Play)
// versionCode = (maggiore*10 + minore) * 100 + N, es. 0.2 -> 200, 0.3 -> 300 (con N=0).
val baseVersion = Properties().apply { rootProject.file("version.properties").inputStream().use { load(it) } }
    .getProperty("version").trim()
val debugN = Properties().apply { rootProject.file("version.properties").inputStream().use { load(it) } }
    .getProperty("build")?.trim()?.toIntOrNull() ?: 1
val buildDate: String = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
val versionCodeBase = baseVersion.split(".").let { (it[0].toIntOrNull() ?: 0) * 10 + (it.getOrNull(1)?.toIntOrNull() ?: 0) } * 100
val requested = gradle.startParameter.taskNames.joinToString(" ").lowercase()
val buildKind = when {
    "bundle" in requested -> "play"
    "release" in requested -> "release"
    else -> "debug"
}
val versionSuffix = when (buildKind) { "play" -> "$debugN"; "release" -> "r$debugN"; else -> "d$debugN" }

// Firma release: legge .DoNotDistribute/signing.properties (non versionato). Senza il file l'APK release resta non firmato.
val signProps = Properties().apply {
    val f = rootProject.file(".DoNotDistribute/signing.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "it.iu2tzo.stupisdr"
    compileSdk = 36
    // Libreria nativa stupidsp: SpeexDSP (third_party/speexdsp) per la riduzione del rumore, compilata con ndk-build
    // (app/src/main/jni). L'NDK r28 allinea le librerie a 16 KB, richiesto da Google Play per il target 36.
    ndkVersion = "28.2.13676358"
    externalNativeBuild { ndkBuild { path = file("src/main/jni/Android.mk") } }

    defaultConfig {
        applicationId = "it.iu2tzo.stupisdr"
        minSdk = 28          // ottimizzata per Android 16 (target 36); 28 permette di provarla su telefoni più vecchi
        targetSdk = 36
        versionCode = versionCodeBase + debugN
        versionName = "$buildDate.$baseVersion$versionSuffix"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    signingConfigs {
        if (!signProps.isEmpty) create("release") {
            storeFile = rootProject.file(signProps.getProperty("storeFile"))
            storePassword = signProps.getProperty("storePassword")
            keyAlias = signProps.getProperty("keyAlias")
            keyPassword = signProps.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            if (!signProps.isEmpty) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            ndk { debugSymbolLevel = "SYMBOL_TABLE" }   // simboli per la Play Console (librerie native di Compose e stupidsp)
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.10.01")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("androidx.car.app:app:1.7.0")
    implementation("androidx.car.app:app-projected:1.7.0") // dati dell'auto (velocità) su Android Auto
    debugImplementation("androidx.compose.ui:ui-tooling")
}

// Copia dell'APK con il nome StupiSDR.<versione>.apk in .DoNotDistribute/apk/
val namedDebugApk = tasks.register<Copy>("namedDebugApk") {
    onlyIf { tasks.named("assembleDebug").get().state.failure == null }
    from(layout.buildDirectory.file("outputs/apk/debug/app-debug.apk"))
    into(rootProject.layout.projectDirectory.dir(".DoNotDistribute/apk"))
    rename { "StupiSDR." + buildDate + "." + baseVersion + "d" + debugN + ".apk" }
    // elimina i vecchi APK "d" (resta solo quello appena creato)
    doLast { destinationDir.listFiles()?.filter { Regex("""StupiSDR\..*d\d+\.apk""").matches(it.name) && !it.name.endsWith("d" + debugN + ".apk") }?.forEach { it.delete() } }
}
afterEvaluate { tasks.named("assembleDebug") { finalizedBy(namedDebugApk) } }

// Dopo una build release l'APK viene copiato in .DoNotDistribute/apk/ come StupiSDR.<AAAAMMGG>.<versione>.apk
val namedReleaseApk = tasks.register<Copy>("namedReleaseApk") {
    onlyIf { tasks.named("assembleRelease").get().state.failure == null }
    from(layout.buildDirectory.file("outputs/apk/release/app-release.apk"))
    into(rootProject.layout.projectDirectory.dir(".DoNotDistribute/apk"))
    rename { "StupiSDR." + buildDate + "." + baseVersion + "r" + debugN + ".apk" }
    // elimina i vecchi APK "r" (resta solo quello appena creato)
    doLast { destinationDir.listFiles()?.filter { Regex("""StupiSDR\..*r\d+\.apk""").matches(it.name) && !it.name.endsWith("r" + debugN + ".apk") }?.forEach { it.delete() } }
}
afterEvaluate { tasks.named("assembleRelease") { finalizedBy(namedReleaseApk) } }

// Dopo bundleRelease l'AAB (per Google Play) viene copiato come .DoNotDistribute/apk/StupiSDR.<AAAAMMGG>.<versione>.aab
val namedReleaseBundle = tasks.register<Copy>("namedReleaseBundle") {
    onlyIf { tasks.named("bundleRelease").get().state.failure == null }
    from(layout.buildDirectory.file("outputs/bundle/release/app-release.aab"))
    into(rootProject.layout.projectDirectory.dir(".DoNotDistribute/apk"))
    rename { "StupiSDR." + buildDate + "." + baseVersion + debugN + ".aab" }
}
afterEvaluate { tasks.named("bundleRelease") { finalizedBy(namedReleaseBundle) } }
