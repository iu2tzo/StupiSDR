# StupiSDR — Software Bill of Materials (SBOM)

Applicazione / Application: **StupiSDR** (`it.iu2tzo.stupisdr`), versione / version 0.2 (build 49 rilasciata / released; build 50 in sviluppo / in development)  
Licenza dell'applicazione / App license: GPL-3.0 (vedi `LICENSE` / see `LICENSE`)  
Ultimo aggiornamento / Last updated: 2026-11-13  
Versione machine-readable / machine-readable version: [sbom.cdx.json](sbom.cdx.json) (CycloneDX 1.5)

## 1. Codice incluso nel repository (non nostro) / Third-party code in the repository

| Componente / Component | Versione / Version | Licenza / License | Origine / Origin | Uso / Use | Dove / Where |
|---|---|---|---|---|---|
| **SpeexDSP** (preprocessore / preprocessor: denoise) | 1.2.1, commit `7a158783df74efe7c2d1c6ee8363c1e695c71226` (5 lug 2025) | BSD-3-Clause (Xiph.Org Foundation, Jean-Marc Valin, Analog Devices, CSIRO) | https://github.com/xiph/speexdsp | Riduzione del rumore di fondo sull'audio dei modi analogici (impostazione *Riduzione del rumore*), compilato come libreria nativa `libstupidsp.so` (arm64-v8a, armeabi-v7a) / background noise reduction on analog-mode audio (setting *Noise reduction*), built as native library `libstupidsp.so` | `third_party/speexdsp/` (sorgenti, non modificati / sources, unmodified); ponte JNI nostro in `app/src/main/jni/` |

File di SpeexDSP usati / SpeexDSP files used: `libspeexdsp/{preprocess,filterbank,fftwrap,kiss_fft,kiss_fftr,mdf}.c` con le loro intestazioni / with their headers, `include/speex/*.h`. Include al suo interno / It bundles KISS FFT (BSD-3-Clause, Mark Borgerding).

Modifiche a SpeexDSP / Changes to SpeexDSP: **nessuna / none**. Il file `speexdsp_config_types.h`, che SpeexDSP genera con `configure`, è sostituito da uno nostro in `app/src/main/jni/` / the `speexdsp_config_types.h` file, which SpeexDSP generates with `configure`, is replaced by our own in `app/src/main/jni/`.

Il Gradle wrapper (distribuzione ufficiale Gradle 9.3.1) è anch'esso codice di terzi (Apache-2.0) nel repository / the Gradle wrapper (official Gradle 9.3.1 distribution) is also third-party code (Apache-2.0) in the repository.

## 2. Librerie Gradle nell'APK / Gradle libraries in the APK

Dipendenze di runtime della build release (`./gradlew :app:dependencies --configuration releaseRuntimeClasspath`), con le versioni risolte. R8 può eliminare le parti non usate. / Runtime dependencies of the release build, resolved versions. R8 may remove unused parts.

Dipendenze dirette / Direct dependencies: Compose BOM 2025.10.01 (Material 3, material-icons-core, UI, UI tooling preview), activity-compose 1.11.0, lifecycle-runtime-compose 2.9.4, core-ktx 1.17.0, kotlinx-coroutines-android 1.10.2, OkHttp 4.12.0, androidx.car.app 1.7.0.

| Libreria / Library (group:artifact) | Versione / Version | Licenza / License | Origine / Origin |
|---|---|---|---|
| `androidx.activity:activity` | 1.11.0 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.activity:activity-compose` | 1.11.0 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.activity:activity-ktx` | 1.11.0 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.annotation:annotation` | 1.9.1 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.annotation:annotation-experimental` | 1.4.1 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.annotation:annotation-jvm` | 1.9.1 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.arch.core:core-common` | 2.2.0 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.arch.core:core-runtime` | 2.2.0 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.autofill:autofill` | 1.0.0 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.car.app:app` | 1.7.0 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.collection:collection` | 1.5.0 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.collection:collection-jvm` | 1.5.0 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.collection:collection-ktx` | 1.5.0 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose:compose-bom` | 2025.10.01 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.animation:animation` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.animation:animation-android` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.animation:animation-core` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.animation:animation-core-android` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.foundation:foundation` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.foundation:foundation-android` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.foundation:foundation-layout` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.foundation:foundation-layout-android` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.material:material-icons-core` | 1.7.8 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.material:material-icons-core-android` | 1.7.8 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.material:material-ripple` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.material:material-ripple-android` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.material3:material3` | 1.4.0 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.material3:material3-android` | 1.4.0 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.runtime:runtime` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.runtime:runtime-android` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.runtime:runtime-annotation` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.runtime:runtime-annotation-android` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.runtime:runtime-saveable` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.runtime:runtime-saveable-android` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.ui:ui` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.ui:ui-android` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.ui:ui-geometry` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.ui:ui-geometry-android` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.ui:ui-graphics` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.ui:ui-graphics-android` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.ui:ui-text` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.ui:ui-text-android` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.ui:ui-tooling-preview` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.ui:ui-tooling-preview-android` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.ui:ui-unit` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.ui:ui-unit-android` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.ui:ui-util` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.compose.ui:ui-util-android` | 1.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.concurrent:concurrent-futures` | 1.1.0 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.core:core` | 1.17.0 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.core:core-ktx` | 1.17.0 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.core:core-viewtree` | 1.0.0 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.customview:customview-poolingcontainer` | 1.0.0 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.emoji2:emoji2` | 1.4.0 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.graphics:graphics-path` | 1.0.1 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.interpolator:interpolator` | 1.0.0 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.lifecycle:lifecycle-common` | 2.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.lifecycle:lifecycle-common-java8` | 2.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.lifecycle:lifecycle-common-jvm` | 2.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.lifecycle:lifecycle-livedata-core` | 2.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.lifecycle:lifecycle-process` | 2.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.lifecycle:lifecycle-runtime` | 2.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.lifecycle:lifecycle-runtime-android` | 2.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.lifecycle:lifecycle-runtime-compose` | 2.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.lifecycle:lifecycle-runtime-compose-android` | 2.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.lifecycle:lifecycle-runtime-ktx` | 2.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.lifecycle:lifecycle-runtime-ktx-android` | 2.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.lifecycle:lifecycle-viewmodel` | 2.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.lifecycle:lifecycle-viewmodel-android` | 2.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.lifecycle:lifecycle-viewmodel-ktx` | 2.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.lifecycle:lifecycle-viewmodel-savedstate` | 2.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.lifecycle:lifecycle-viewmodel-savedstate-android` | 2.9.4 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.media:media` | 1.6.0 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.profileinstaller:profileinstaller` | 1.4.0 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.savedstate:savedstate` | 1.3.3 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.savedstate:savedstate-android` | 1.3.3 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.savedstate:savedstate-compose` | 1.3.3 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.savedstate:savedstate-compose-android` | 1.3.3 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.savedstate:savedstate-ktx` | 1.3.3 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.startup:startup-runtime` | 1.1.1 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.tracing:tracing` | 1.2.0 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `androidx.versionedparcelable:versionedparcelable` | 1.1.1 | Apache-2.0 | Google (AndroidX / Jetpack) |
| `com.google.code.findbugs:jsr305` | 3.0.2 | BSD-3-Clause | Google |
| `com.google.errorprone:error_prone_annotations` | 2.11.0 | Apache-2.0 | Google |
| `com.google.guava:failureaccess` | 1.0.1 | Apache-2.0 | Google |
| `com.google.guava:guava` | 31.1-android | Apache-2.0 | Google |
| `com.google.j2objc:j2objc-annotations` | 1.3 | Apache-2.0 | Google |
| `com.squareup.okhttp3:okhttp` | 4.12.0 | Apache-2.0 | Square |
| `com.squareup.okio:okio` | 3.6.0 | Apache-2.0 | Square |
| `com.squareup.okio:okio-jvm` | 3.6.0 | Apache-2.0 | Square |
| `org.checkerframework:checker-qual` | 3.12.0 | MIT | Checker Framework |
| `org.jetbrains:annotations` | 23.0.0 | Apache-2.0 | JetBrains |
| `org.jetbrains.kotlin:kotlin-stdlib` | 2.3.0 | Apache-2.0 | JetBrains |
| `org.jetbrains.kotlin:kotlin-stdlib-common` | 2.3.0 | Apache-2.0 | JetBrains |
| `org.jetbrains.kotlin:kotlin-stdlib-jdk7` | 1.9.10 | Apache-2.0 | JetBrains |
| `org.jetbrains.kotlin:kotlin-stdlib-jdk8` | 1.9.10 | Apache-2.0 | JetBrains |
| `org.jetbrains.kotlinx:kotlinx-coroutines-android` | 1.10.2 | Apache-2.0 | JetBrains |
| `org.jetbrains.kotlinx:kotlinx-coroutines-bom` | 1.10.2 | Apache-2.0 | JetBrains |
| `org.jetbrains.kotlinx:kotlinx-coroutines-core` | 1.10.2 | Apache-2.0 | JetBrains |
| `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm` | 1.10.2 | Apache-2.0 | JetBrains |
| `org.jetbrains.kotlinx:kotlinx-serialization-bom` | 1.7.3 | Apache-2.0 | JetBrains |
| `org.jetbrains.kotlinx:kotlinx-serialization-core` | 1.7.3 | Apache-2.0 | JetBrains |
| `org.jetbrains.kotlinx:kotlinx-serialization-core-jvm` | 1.7.3 | Apache-2.0 | JetBrains |
| `org.jspecify:jspecify` | 1.0.0 | Apache-2.0 | org.jspecify |

Nota / Note: `com.google.guava:listenablefuture:9999.0-empty-to-avoid-conflict-with-guava` è un artefatto vuoto e non è elencato / is an empty artifact and is not listed.

## 3. Usati ma non distribuiti nell'APK / Used but not shipped in the APK

| Componente / Component | Versione / Version | Licenza / License | Uso / Use |
|---|---|---|---|
| Android platform APIs (AOSP) | compileSdk 36, minSdk 28, targetSdk 36 | Apache-2.0 | API del sistema usate a runtime; non incluse / system APIs used at runtime; not included |

## 4. Strumenti di compilazione (non distribuiti) / Build tools (not distributed)

| Strumento / Tool | Versione / Version | Licenza / License |
|---|---|---|
| Android Gradle Plugin | 9.0.1 | Apache-2.0 |
| Kotlin Gradle plugin (Compose compiler) | 2.3.0 | Apache-2.0 |
| Gradle | 9.3.1 | Apache-2.0 |
| Android NDK | 28.2.13676358 | Apache-2.0 con eccezione LLVM / with LLVM exception |
| JDK | 17 | GPL-2.0 con Classpath Exception / with Classpath Exception (OpenJDK) |

## 5. Riferimenti, nessun codice incluso / References, no code included

- **OpenWebRX** (Jakob Ketterl) e **OpenWebRX+** (luarvique, Marat Fayzullin): il protocollo WebSocket è stato letto dai loro sorgenti; nessun loro codice è incluso. StupiSDR si collega ai server OpenWebRX scelti dall'utente / the WebSocket protocol was read from their sources; none of their code is included. StupiSDR connects to the OpenWebRX servers chosen by the user.
- **VibeSDR** (GPLv3): analizzata solo per capire come parla con OpenWebRX; nessun codice copiato / analyzed only to understand how it talks to OpenWebRX; no code copied.

## 6. Come si aggiorna / How to update

Quando cambia un componente o una dipendenza: aggiornare questo file e `sbom.cdx.json` (rigenerare l'elenco Gradle), il testo di licenza nella sottocartella di `third_party/`, le sezioni sulle librerie di terze parti di `README.md`, il sito `html/` e i testi per Google Play. / When a component or dependency changes: update this file and `sbom.cdx.json` (regenerate the Gradle list), the license text in the `third_party/` subfolder, the third-party sections of `README.md`, the `html/` site and the Google Play texts.
