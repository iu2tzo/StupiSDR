import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// ── Versione ────────────────────────────────────────────────────────────────
// Numero di versione: version.properties (lo decide l'utente). Nome finale: AAAAMMGG.<versione>
// Le build debug aggiungono il suffisso "d<N>" con N incrementale (debug-build.properties, non versionato;
// riparte da 1 quando cambia la versione).
val baseVersion = Properties().apply { rootProject.file("version.properties").inputStream().use { load(it) } }
    .getProperty("version").trim()
// versionCode: Google Play richiede un numero crescente a ogni caricamento (chiave "code" di version.properties, da alzare a mano).
val versionCodeProp = Properties().apply { rootProject.file("version.properties").inputStream().use { load(it) } }
    .getProperty("code")?.trim()?.toIntOrNull() ?: 1
val debugFile = rootProject.file("debug-build.properties")
val debugProps = Properties().apply { if (debugFile.exists()) debugFile.inputStream().use { load(it) } }
val debugN = if (debugProps.getProperty("version") == baseVersion) (debugProps.getProperty("n")?.toIntOrNull() ?: 1) else 1
val buildDate: String = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)

// Firma release: legge .DoNotDistribute/signing.properties (non versionato). Senza il file l'APK release resta non firmato.
val signProps = Properties().apply {
    val f = rootProject.file(".DoNotDistribute/signing.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "it.iu2tzo.stupisdr"
    compileSdk = 36

    defaultConfig {
        applicationId = "it.iu2tzo.stupisdr"
        minSdk = 28          // ottimizzata per Android 16 (target 36); 28 permette di provarla su telefoni più vecchi
        targetSdk = 36
        versionCode = versionCodeProp
        versionName = "$buildDate.$baseVersion"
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
        debug {
            versionNameSuffix = "d$debugN"
        }
        release {
            if (!signProps.isEmpty) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            ndk { debugSymbolLevel = "SYMBOL_TABLE" }   // simboli per la Play Console (solo libreria nativa di Compose)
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
    debugImplementation("androidx.compose.ui:ui-tooling")
}

// Dopo una build debug riuscita il contatore passa al numero successivo.
val bumpDebugBuild = tasks.register("bumpDebugBuild") {
    onlyIf { tasks.named("assembleDebug").get().state.failure == null }
    doLast { debugFile.writeText("version=" + baseVersion + "\n" + "n=" + (debugN + 1) + "\n") }
}
// Copia dell'APK con il nome StupiSDR.<versione>.apk in .DoNotDistribute/apk/
val namedDebugApk = tasks.register<Copy>("namedDebugApk") {
    onlyIf { tasks.named("assembleDebug").get().state.failure == null }
    from(layout.buildDirectory.file("outputs/apk/debug/app-debug.apk"))
    into(rootProject.layout.projectDirectory.dir(".DoNotDistribute/apk"))
    rename { "StupiSDR." + buildDate + "." + baseVersion + "d" + debugN + ".apk" }
}
bumpDebugBuild { mustRunAfter(namedDebugApk) }
afterEvaluate { tasks.named("assembleDebug") { finalizedBy(namedDebugApk, bumpDebugBuild) } }

// Dopo una build release l'APK viene copiato in .DoNotDistribute/apk/ come StupiSDR.<AAAAMMGG>.<versione>.apk
val namedReleaseApk = tasks.register<Copy>("namedReleaseApk") {
    onlyIf { tasks.named("assembleRelease").get().state.failure == null }
    from(layout.buildDirectory.file("outputs/apk/release/app-release.apk"))
    into(rootProject.layout.projectDirectory.dir(".DoNotDistribute/apk"))
    rename { "StupiSDR." + buildDate + "." + baseVersion + ".apk" }
}
afterEvaluate { tasks.named("assembleRelease") { finalizedBy(namedReleaseApk) } }

// Dopo bundleRelease l'AAB (per Google Play) viene copiato come .DoNotDistribute/apk/StupiSDR.<AAAAMMGG>.<versione>.aab
val namedReleaseBundle = tasks.register<Copy>("namedReleaseBundle") {
    onlyIf { tasks.named("bundleRelease").get().state.failure == null }
    from(layout.buildDirectory.file("outputs/bundle/release/app-release.aab"))
    into(rootProject.layout.projectDirectory.dir(".DoNotDistribute/apk"))
    rename { "StupiSDR." + buildDate + "." + baseVersion + ".aab" }
}
afterEvaluate { tasks.named("bundleRelease") { finalizedBy(namedReleaseBundle) } }
