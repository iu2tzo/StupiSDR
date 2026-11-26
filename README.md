# StupiSDR

**Client Android per ricevitori OpenWebRX / OpenWebRX+** · **Android client for OpenWebRX / OpenWebRX+ receivers**

[🇮🇹 Italiano](#italiano) · [🇬🇧 English](#english)

---

<a id="italiano"></a>

# 🇮🇹 Italiano

## Indice

1. [Cos'è](#it-cose)
2. [Stato del progetto](#it-stato)
3. [Come è stato creato](#it-creato)
4. [Licenza](#it-licenza)
5. [Struttura delle directory](#it-struttura)
6. [Come si compila](#it-compila)
7. [Versionamento](#it-versione)
8. [Come funziona](#it-funziona)
9. [Uso dell'app](#it-uso)
10. [Limiti noti](#it-limiti)
11. [Librerie di terze parti](#it-terze)

<a id="it-cose"></a>
## 1. Cos'è

**StupiSDR** è un client Android nativo, con interfaccia moderna (Material 3), per ricevitori **[OpenWebRX](https://github.com/jketterl/openwebrx)** e **[OpenWebRX+](https://github.com/luarvique/openwebrx)** (fork di luarvique). È pensato soprattutto per collegarsi a un server **privato**, ma funziona con qualsiasi server OpenWebRX raggiungibile via HTTP o HTTPS.

Funzioni della versione attuale:

- elenco dei server salvati (tocco = connetti, pressione prolungata = modifica nome e indirizzo, cestino = elimina);
- spettro, righello e cascata (waterfall) fluidi, con zoom e scorrimento, quattro palette e contrasto regolabile;
- audio in tempo reale (anche in background, a schermo spento, con servizio in primo piano, notifica e controlli multimediali);
- sintonia: tocco sullo spettro o sulla cascata, trascinamento del cursore, pulsanti −/+, frequenza digitabile, passo configurabile (100 Hz … 25 kHz) a cui si agganciano i tocchi;
- modi di demodulazione e larghezza di banda, squelch, volume;
- profili del ricevitore (cambio profilo del server) e foglio dal basso con tutti i **bookmark** del server (tocco = frequenza e modulazione del bookmark);
- tema Sistema / Chiaro / Scuro;
- numero di versione e data di compilazione nelle impostazioni;
- **Modi digitali (DMR, D-Star, NXDN, YSF, P25, M17)**: sotto la frequenza una riga con TG o room e nome di chi modula; per DMR, alla prima portante dopo un cambio di frequenza si sceglie una sola volta lo slot che modula (se modulano entrambi, TS2) e da lì in poi la scelta è manuale: il tasto mostra il TS ascoltato e due pallini (verde = sta modulando, nero = muto) e un tocco passa all'altro slot. I bookmark si scelgono da un foglio che sale dal basso, come i profili.
- **Interfaccia di sintonia**: frequenza mostrata in GHz (6 decimali), MHz (4) o kHz (2); la finestra di inserimento propone la frequenza attuale; la scala in frequenza (tacche grandi con etichetta e tacche piccole) è appoggiata alla cascata e i triangoli gialli sulla scala indicano la posizione dei bookmark; dopo la scelta di un bookmark il suo nome compare sul pulsante (un cambio di frequenza riporta la scritta "Bookmark (n)"); un tocco sulla cascata non cambia frequenza (si sintonizza dallo spettro, in alto); l'eliminazione di un server chiede conferma.
- **in sviluppo (0.3): integrazione con Android Auto**, tutta a griglie di bottoni (gli elenchi in marcia vengono bloccati da Android Auto). Si apre direttamente sul ricevitore, collegato al server preferito (o al primo dell'elenco). Pagina principale: **Sintonia** (frequenza), **Preset - Modul.** (nome del preset di 7 caratteri e modo), **Digitale** (TS e nome di chi modula); **Preset** (ogni tocco passa al bookmark successivo), **Squelch** (pallino pieno = attivo, vuoto = aperto; da aperto si imposta al livello attuale +2 dB), **DSP** (on/off, riduzione del rumore), **Slot** (tocco = TS1/TS2 in DMR); **Profilo** (apre la griglia dei profili), **Cambio server** (griglia dei server salvati sul telefono) e **Impostazioni** (solo a veicolo fermo: frequenza manuale, modulazione, passo di sintonia). Titoli e voci hanno testo fisso e i valori che cambiano stanno nella riga sotto, per restare nella quota di 5 template dell'host. Con il telefono collegato ad Android Auto l'app sul telefono mostra solo frequenza, preset, modo (con TS e chi modula nei modi digitali) e la scritta "Usa lo schermo dell'auto"; il pulsante **Sono un passeggero** apre un avviso e, se confermato, sblocca l'app; la dichiarazione va ripetuta a ogni riapertura e a ogni nuova connessione. Sperimentale: da provare su auto reale.

Lingua dell'interfaccia: italiano.

<a id="it-stato"></a>
## 2. Stato del progetto

Ultima versione rilasciata: **0.1** (`20261108.0.1`). Il progetto è giovane e sperimentale.

Provato su un Samsung Galaxy S8 (Android 9) con un server OpenWebRX+ sulla rete locale e con un server raggiunto in HTTPS: connessione, spettro, cascata, S-meter, avvio dell'audio, bookmark, aggancio al passo, tema scuro, uscita completa dell'app. Anche la build release (minificata e firmata) è stata provata sul telefono: si avvia, si connette e mostra spettro e bookmark.

**Non ancora verificato:** funzionamento per molti minuti a schermo spento, audio udibile su tutti i tipi di flusso (HD mono/stereo), Android 14–16, audio con Android Auto collegato in auto (richiesto il focus audio), traffico DMR reale (nomi e TG) e pagina Android Auto in auto. Non esistono ancora test automatici.

<a id="it-creato"></a>
## 3. Come è stato creato

- **Obiettivo:** avere un client Android moderno, "tipo EchoSDR", per un server OpenWebRX+ privato, leggero (circa 30 MB l'APK di debug) e che continui a funzionare in background.
- **Analisi preliminare:** è stata studiata l'app [VibeSDR](https://github.com/stuey3d/vibesdr) (React Native, GPLv3) solo per capire come un client mobile dialoga con OpenWebRX e se un server privato è utilizzabile. Se ne è concluso che lo è, perché il protocollo è quello standard di OpenWebRX.
- **Scrittura del codice:** l'app è stata scritta **da zero (clean-room)** in **Kotlin** con **Jetpack Compose**, a partire dalla **descrizione del protocollo WebSocket di OpenWebRX** ricavata dai sorgenti del server `luarvique/openwebrx` (messaggi JSON e frame binari). **Nessun codice di VibeSDR è stato copiato.** Il decoder IMA-ADPCM implementa un algoritmo pubblico e standard.
- **Sviluppo assistito:** il progetto è stato realizzato dal radioamatore IU2TZO con l'assistenza di **Claude Code** (Anthropic, modello Claude Sonnet 5.5), che ha scritto e compilato il codice, lo ha provato su un telefono reale tramite `adb` . I commit riportano la riga `Co-Authored-By`.
- **Scelte tecniche principali:** Kotlin + Compose (BOM 2025.10.01, Material 3), OkHttp per il WebSocket, coroutine e `StateFlow`, `AudioTrack` su un thread dedicato, servizio in primo piano di tipo `mediaPlayback` con `MediaSession`, Android Gradle Plugin 9.0.1 e Gradle 9.3.1. `minSdk` è 28 (per poter provare l'app su un telefono con Android 9); `targetSdk` e `compileSdk` sono 36 (Android 16).

<a id="it-licenza"></a>
## 4. Licenza

StupiSDR è distribuito con licenza **GNU General Public License versione 3** (o, a tua scelta, qualsiasi versione successiva): vedi il file [`LICENSE`](LICENSE).

È possibile scegliere la GPL? **Sì**, per questi motivi (valutazione tecnica, non consulenza legale):

- Il codice dell'app è originale e di proprietà dell'autore: non deriva da VibeSDR (GPLv3) né dal codice di OpenWebRX (AGPLv3), quindi nessuna licenza esterna impone vincoli diversi.
- Le librerie Gradle sono con licenza **Apache 2.0** (AndroidX/Compose/Material 3, OkHttp e Okio, kotlinx.coroutines, libreria standard di Kotlin, Gradle wrapper; poche dipendenze indirette di Guava sono MIT o BSD); il codice di **SpeexDSP** incluso in `third_party/` è **BSD a 3 clausole**, anch'esso compatibile con la GPLv3 (elenco completo in [`third_party/SBOM.md`](third_party/SBOM.md)). La Apache 2.0 è **compatibile con la GPLv3** (non lo sarebbe con la GPLv2 "solo"): per questo è stata scelta la versione 3.
- Il collegamento a un server OpenWebRX avviene via rete con un protocollo: il client non contiene codice del server.
- Se in futuro si copiasse codice di VibeSDR (GPLv3) la scelta resterebbe compatibile; se si copiasse codice di OpenWebRX (AGPLv3) andrebbero rispettati anche gli obblighi della AGPL.

Per ridistribuire l'app su store (ad esempio Google Play) vanno comunque verificate le condizioni dello store rispetto alla GPL.

<a id="it-struttura"></a>
## 5. Struttura delle directory

```
StupiSDR/
├─ README.md                    questo file (italiano + inglese)
├─ LICENSE                      testo della GNU GPL versione 3
├─ third_party/                 codice open source di terzi (SpeexDSP) e SBOM
├─ version.properties           numero di versione (es. version=0.1)
├─ settings.gradle.kts, build.gradle.kts, gradle.properties
├─ gradlew, gradlew.bat, gradle/wrapper/      Gradle wrapper (Gradle 9.3.1)
└─ app/
   ├─ build.gradle.kts          configurazione del modulo, versione, nome APK
   ├─ proguard-rules.pro
   └─ src/main/
      ├─ AndroidManifest.xml    permessi, servizio mediaPlayback
      ├─ jni/                   libreria nativa di riduzione del rumore: ponte JNI e file ndk-build
      ├─ res/                   icona adattiva, temi
      └─ java/it/iu2tzo/stupisdr/
         ├─ Adpcm.kt            decoder IMA-ADPCM (FFT e audio)
         ├─ OwrxClient.kt       client WebSocket del protocollo OpenWebRX
         ├─ AudioPlayer.kt      riproduzione audio (AudioTrack)
         ├─ Denoiser.kt         riduzione del rumore (ponte verso SpeexDSP)
         ├─ Waterfall.kt        palette e buffer circolare della cascata
         ├─ SdrEngine.kt        stato condiviso, comandi di sintonia, riconnessione
         ├─ ReceiverService.kt  servizio in primo piano, MediaSession, notifica
         ├─ ServerStore.kt      server salvati
         ├─ MainActivity.kt     activity principale
         ├─ car/                Android Auto: StupiCarService.kt, CarScreens.kt
         └─ ui/                 Theme.kt, Screens.kt, WaterfallView.kt, Util.kt
```

Le cartelle `build/`, `.gradle/`, `.idea/`, `local.properties`, `*.apk` e `.DoNotDistribute/` (dati privati di prova) non sono versionate.

<a id="it-compila"></a>
## 6. Come si compila

**Requisiti**

- **JDK 17 o successivo** (va bene quello incluso in Android Studio).
- **Android NDK r28.2.13676358** (`ndkVersion` in `app/build.gradle.kts`; da SDK Manager) per la libreria nativa di riduzione del rumore, compilata con `ndk-build` (`app/src/main/jni/`); ABI arm64-v8a e armeabi-v7a.
- **Android SDK** con la piattaforma 36 (Gradle la scarica se manca, accettate le licenze) e le build-tools.
- Connessione a Internet al primo build (Gradle e dipendenze).
- File `local.properties` nella radice con il percorso dell'SDK, per esempio `sdk.dir=C:/Users/<utente>/AppData/Local/Android/Sdk` (oppure la variabile d'ambiente `ANDROID_HOME`). Non è versionato.

**Compilazione da riga di comando** (esempio con Git Bash su Windows):

```bash
export JAVA_HOME="C:/Program Files/Android/Android Studio/jbr"
export ANDROID_HOME="$LOCALAPPDATA/Android/Sdk"
./gradlew --no-daemon :app:assembleDebug
```

Su Linux / macOS è sufficiente impostare `JAVA_HOME` e `ANDROID_HOME` e lanciare `./gradlew :app:assembleDebug`.

Risultato: `app/build/outputs/apk/debug/app-debug.apk` e una copia con il nome `.DoNotDistribute/apk/StupiSDR.<versione>.apk`. La compilazione impiega circa uno o due minuti.

**Installazione su un telefono collegato** (debug USB attivo):

```bash
adb install -r .DoNotDistribute/apk/StupiSDR.<versione>.apk
adb shell am start -n it.iu2tzo.stupisdr/.MainActivity
```

In alternativa si può aprire la cartella in **Android Studio** e premere *Run*.

**Release:** `./gradlew :app:assembleRelease` produce un APK minificato (`isMinifyEnabled`). Per firmarlo serve un proprio keystore: crea il file `.DoNotDistribute/signing.properties` (non versionato) con le chiavi `storeFile`, `storePassword`, `keyAlias` e `keyPassword`; senza quel file l'APK release resta non firmato e non è installabile. Il keystore e le password non vanno mai versionati. L'APK firmato viene copiato in `.DoNotDistribute/apk/StupiSDR.<AAAAMMGG>.<versione>.apk`. Gli aggiornamenti si installano sopra una versione già presente solo se firmati con la stessa chiave (passando da una build debug a una release, o viceversa, bisogna disinstallare l'app).

**Google Play (test interno) e Android Auto:** con la libreria Car App, in un'auto vera l'app deve risultare installata da Google Play (l'opzione *Origini sconosciute* di Android Auto non vale per questa libreria; sul Desktop Head Unit invece funziona la build di debug). Per provarla in auto si carica un **Android App Bundle** firmato nel *Test interno* della Play Console (richiede un account sviluppatore, 25 dollari una tantum; per il test interno non servono i 12 tester richiesti per test chiusi e produzione):

```bash
./gradlew :app:bundleRelease
```

L'AAB è in `app/build/outputs/bundle/release/app-release.aab` e Gradle lo copia da solo come `.DoNotDistribute/apk/StupiSDR.<AAAAMMGG>.<versione>.aab`. L'avviso della Console sui "simboli di debug" si può ignorare: l'unico codice nativo è una libreria di Jetpack Compose. Ogni caricamento richiede un `versionCode` più alto: sale da solo a ogni build (vedi sotto). L'AAB viene firmato con la stessa chiave dell'APK release (che fa da chiave di caricamento con *Play App Signing*). Nella Console: *Test e rilascio → Test → Test interno*, lista tester con il proprio indirizzo Google, nuova release con l'AAB, poi il link di adesione da aprire sul telefono; prima va disinstallata l'app installata a mano (firma e installatore diversi). Per un'app pubblicata Google richiede anche privacy policy, dichiarazione sulla sicurezza dei dati, classificazione dei contenuti e la dichiarazione del servizio in primo piano (`FOREGROUND_SERVICE_MEDIA_PLAYBACK`).

<a id="it-versione"></a>
## 7. Versionamento

- Si parte da **0.1**. Modifiche minime: **+0.01** (0.11 … 0.19). Modifiche rilevanti: **+0.1** (0.2, 0.3 …).
- Le versioni **le decide l'autore**; gli assistenti possono solo proporle.
- Il nome mostrato è **data di compilazione + versione**: `AAAAMMGG.versione`, per esempio `20261108.0.1`.
- Il numero di build N (chiave `build` di `version.properties`) non sale da solo: si alza a mano a ogni cambiamento importante e le build di debug ripetute riusano lo stesso N; creando un APK `d` (o `r`) Gradle cancella i vecchi APK `d` (o `r`). Nome versione e `versionCode` = (maggiore×10+minore)×100 + N: **debug** `0.2d46` (code 246), **APK release** `0.2r46` (code 246), **Google Play** (AAB) `0.246` (code 246); la 0.3 parte da code 300.
- Il numero di versione si trova in `version.properties`; la `build` N nello stesso file.
- L'APK di debug viene copiato come `.DoNotDistribute/apk/StupiSDR.<versione>.apk`.
- Le versioni **rilasciate** non hanno il suffisso `d`: ogni rilascio ha un tag Git (`v0.1`, `v0.2` …) e una release su GitHub con le novità in italiano e in inglese e l'APK firmato come allegato. Dopo un rilascio, la versione successiva è +0.1 con suffisso `d1`.
- La versione è visibile nell'app, nella finestra *Impostazioni* (icona ingranaggio) della pagina dei server.

<a id="it-funziona"></a>
## 8. Come funziona

- **Protocollo:** un solo WebSocket (`http` → `ws`, `https` → `wss`, percorso `/ws/`). Handshake testuale `SERVER DE CLIENT client=stupisdr type=receiver`, poi messaggi JSON (configurazione, profili, modi, bookmark, S-meter, errori) e frame binari: FFT (compressi con ADPCM o `float32`) e audio (mono 12 kHz, HD mono 48 kHz, HD stereo, con ADPCM).
- **Comandi inviati:** `connectionproperties`, `dspcontrol` (frequenza di offset, modulazione, bande passanti, squelch) e `selectprofile`. Al cambio profilo il server invia centro e profilo in messaggi separati (e `samp_rate` solo se cambia): a ogni nuovo centro o larghezza la cascata e la vista vengono azzerate e la frequenza di partenza viene ricalcolata.
- **Spettro e cascata:** il server invia l'FFT dell'intero profilo (centro ± metà della frequenza di campionamento); zoom e scorrimento avvengono sul client. La cascata è un buffer circolare in `Bitmap` (512 righe, fino a 4096 colonne) con soglia di rumore automatica (20° percentile mediato nel tempo).
- **Motore:** `SdrEngine` è un singleton che espone lo stato come `StateFlow` e invia i comandi; si riconnette fino a cinque volte con attesa crescente.
- **Background:** `ReceiverService` è un servizio in primo piano di tipo `mediaPlayback` con `MediaSession`, notifica con azione "Disconnetti", wake lock parziale e Wi-Fi lock. Su telefoni con gestione batteria aggressiva può servire disattivare l'ottimizzazione batteria per l'app.
- **Uscita:** il tasto "indietro" dalla lista dei server chiude completamente l'app (servizio, notifica e processo).

<a id="it-uso"></a>
## 9. Uso dell'app

1. **Aggiungi server** (pulsante in basso) e inserisci nome e indirizzo, per esempio `http://192.168.1.50:8073` oppure `https://owrx.tuodominio.it`.
2. Tocca un server per connetterti; tieni premuto per modificarlo.
3. Nella pagina del ricevitore:
   - **Spettro (in alto, con i picchi):** il cursore segue il dito; un tocco sintonizza.
   - **Cascata (in basso):** trascina per scorrere, pizzica per ingrandire, tocca per sintonizzare. Le frequenze si agganciano ai multipli del **Passo** impostato in fondo alla pagina.
   - **Profilo** e **Bookmark**: menu in alto; il bookmark imposta frequenza e modulazione.
   - **Frequenza:** tocca i numeri grandi per digitarla.
   - **Impostazioni** (ingranaggio): volume, squelch (con il pulsante "Imposta al livello attuale + 2 dB"), **riduzione del rumore** (spenta di default: toglie il fruscio di fondo nei modi analogici NFM, AM, SSB e CW con il denoise di SpeexDSP, solo sull'audio mono, senza toccare i modi digitali), larghezza di banda, palette, contrasto, reset dello zoom, tema.
4. La freccia indietro disconnette; un secondo "indietro" dalla lista chiude l'app.

<a id="it-limiti"></a>
## 10. Limiti noti

- Connessioni HTTPS con certificato **self-signed** non supportate (errore chiaro all'utente).
- Nessuna *magic key* per i controlli bloccati dall'operatore, nessuna autenticazione con password.
- Nessun cambio di centro / frequenza dell'SDR né cambio di SDR; nessun pannello per i decoder lato server (ADS-B, DAB, FT8, RDS, DMR …): i modi digitali usano il demodulatore sottostante.
- S-meter in dB relativi (non calibrato in dBm / unità S).
- Layout pensato per telefoni in verticale: l'orientamento è bloccato in portrait (`screenOrientation="portrait"`).
- Android Auto: integrazione sperimentale; regola dell'host: al massimo 5 template per compito, un nuovo template non consuma quota solo se ha stesso tipo, stesso titolo e stesse voci (numero e titoli); gli elenchi (`ListTemplate`) in marcia vengono bloccati, quindi si usano le griglie; in auto vera funziona solo con l'app installata da Google Play (vedi sezione 6); nella build di release solo l'host di Android Auto può collegarsi (host validator con impronta del certificato, non provato in auto); le build di debug accettano qualsiasi host per il DHU.
- Interfaccia solo in italiano.

<a id="it-terze"></a>
## 11. Librerie di terze parti

Elenco completo con versioni e licenze in [`third_party/SBOM.md`](third_party/SBOM.md) (anche in formato [CycloneDX](third_party/sbom.cdx.json)). Il codice di terzi incluso nel repository sta in [`third_party/`](third_party/).

- **[SpeexDSP](https://github.com/xiph/speexdsp)** (Xiph.Org Foundation, licenza BSD a 3 clausole): preprocessore usato per la riduzione del rumore sull'audio dei modi analogici; sorgenti non modificati in `third_party/speexdsp/`, compilati come libreria nativa con l'NDK.
- Con licenza Apache 2.0 (librerie Gradle): AndroidX (Activity, Core, Lifecycle, Car App), Jetpack Compose e Material 3, OkHttp 4.12 con Okio, kotlinx.coroutines, libreria standard di Kotlin, e il Gradle wrapper.
- Strumenti di compilazione, non distribuiti: Android Gradle Plugin, Gradle, Android NDK, OpenJDK.

*OpenWebRX è un progetto di Jakob Ketterl, OpenWebRX+ di Marat Fayzullin (luarvique), con i rispettivi marchi e licenze. StupiSDR è un progetto indipendente, non affiliato a tali progetti.*

---

<a id="english"></a>

# 🇬🇧 English

## Table of contents

1. [What it is](#en-what)
2. [Project status](#en-status)
3. [How it was created](#en-created)
4. [License](#en-license)
5. [Directory structure](#en-structure)
6. [How to build](#en-build)
7. [Versioning](#en-version)
8. [How it works](#en-works)
9. [Using the app](#en-use)
10. [Known limitations](#en-limits)
11. [Third-party libraries](#en-third)

<a id="en-what"></a>
## 1. What it is

**StupiSDR** is a native Android client with a modern interface (Material 3) for **[OpenWebRX](https://github.com/jketterl/openwebrx)** and **[OpenWebRX+](https://github.com/luarvique/openwebrx)** (luarvique's fork) receivers. It is mainly meant to connect to a **private** server, but it works with any OpenWebRX server reachable over HTTP or HTTPS.

Features of the current version:

- list of saved servers (tap = connect, long press = edit name and address, trash can = delete);
- smooth spectrum, ruler and waterfall, with zoom and panning, four palettes and adjustable contrast;
- real-time audio (also in the background, with the screen off, through a foreground service, a notification and media controls);
- tuning: tap on the spectrum or on the waterfall, dragging the cursor, −/+ buttons, typed frequency, configurable step (100 Hz … 25 kHz) to which taps snap;
- demodulation modes and bandwidth, squelch, volume;
- receiver profiles (server profile change) and a bottom sheet with all the server's **bookmarks** (tap = the bookmark's frequency and modulation);
- System / Light / Dark theme;
- version number and build date in the settings;
- **Digital modes (DMR, D-Star, NXDN, YSF, P25, M17)**: below the frequency a row with the TG or room and the name of who is transmitting; for DMR, at the first carrier after a frequency change the transmitting slot is chosen once (if both are, TS2) and from then on the choice is manual: the button shows the slot being played and two dots (green = transmitting, black = silent), and a tap switches to the other slot. Bookmarks are chosen from a bottom sheet, like profiles.
- **Tuning interface**: frequency shown in GHz (6 decimals), MHz (4) or kHz (2); the entry dialog proposes the current frequency; the frequency scale (long labelled ticks and short ticks) sits against the waterfall and yellow triangles on the scale mark the position of bookmarks; after choosing a bookmark its name appears on the button (changing the frequency restores the "Bookmark (n)" label); tapping the waterfall does not change the frequency (tune from the spectrum, at the top); deleting a server asks for confirmation.
- **in development (0.3): Android Auto integration**, entirely made of button grids (Android Auto blocks lists while driving). It opens directly on the receiver, connected to the preferred server (or the first in the list). Main page: **Sintonia** (frequency), **Preset - Modul.** (7-character preset name and mode), **Digitale** (TS and name of who is transmitting); **Preset** (each tap moves to the next bookmark), **Squelch** (filled dot = on, empty = open; from open it is set to the current level +2 dB), **DSP** (on/off, noise reduction), **Slot** (tap = TS1/TS2 in DMR); **Profilo** (opens the profile grid), **Cambio server** (grid of the servers saved on the phone) and **Impostazioni** (only when the vehicle is stopped: manual frequency, modulation, tuning step). Titles and items have fixed text and the changing values go in the line below, to stay within the host's quota of 5 templates. While the phone is connected to Android Auto the phone app shows only frequency, preset, mode (with TS and who is transmitting in digital modes) and "Use the car screen"; the **I am a passenger** button opens a notice and, if confirmed, unlocks the app; the declaration must be repeated on every reopening and every new connection. Experimental: still to be tested on a real car.

Interface language: Italian.

<a id="en-status"></a>
## 2. Project status

Latest released version: **0.1** (`20261108.0.1`). The project is young and experimental.

Tested on a Samsung Galaxy S8 (Android 9) with an OpenWebRX+ server on the local network and with a server reached over HTTPS: connection, spectrum, waterfall, S-meter, audio start, bookmarks, snapping to the step, dark theme, complete exit of the app. The release build (minified and signed) was also tested on the phone: it starts, connects and shows the spectrum and bookmarks.

**Not yet verified:** operation for many minutes with the screen off, audible audio on all stream types (HD mono/stereo), Android 14–16, audio with Android Auto connected in a car (audio focus is now requested), real DMR traffic (names and TGs) and the Android Auto page in a car. There are no automated tests yet.

<a id="en-created"></a>
## 3. How it was created

- **Goal:** to have a modern Android client, "EchoSDR-like", for a private OpenWebRX+ server, lightweight (about 30 MB for the debug APK) and able to keep working in the background.
- **Preliminary analysis:** the app [VibeSDR](https://github.com/stuey3d/vibesdr) (React Native, GPLv3) was studied only to understand how a mobile client talks to OpenWebRX and whether a private server can be used. The conclusion was that it can, because the protocol is the standard OpenWebRX one.
- **Writing the code:** the app was written **from scratch (clean-room)** in **Kotlin** with **Jetpack Compose**, starting from the **description of the OpenWebRX WebSocket protocol** obtained from the sources of the `luarvique/openwebrx` server (JSON messages and binary frames). **No VibeSDR code was copied.** The IMA-ADPCM decoder implements a public, standard algorithm.
- **Assisted development:** the project was built by the radio amateur IU2TZO with the assistance of **Claude Code** (Anthropic, model Claude Sonnet 5.5), which wrote and compiled the code, tested it on a real phone through `adb`. The commits carry the `Co-Authored-By` line.
- **Main technical choices:** Kotlin + Compose (BOM 2025.10.01, Material 3), OkHttp for the WebSocket, coroutines and `StateFlow`, `AudioTrack` on a dedicated thread, a foreground service of type `mediaPlayback` with `MediaSession`, Android Gradle Plugin 9.0.1 and Gradle 9.3.1. `minSdk` is 28 (to be able to try the app on a phone running Android 9); `targetSdk` and `compileSdk` are 36 (Android 16).

<a id="en-license"></a>
## 4. License

StupiSDR is distributed under the **GNU General Public License version 3** (or, at your option, any later version): see the [`LICENSE`](LICENSE) file.

Can the GPL be chosen? **Yes**, for these reasons (a technical assessment, not legal advice):

- The app's code is original and owned by the author: it does not derive from VibeSDR (GPLv3) nor from the OpenWebRX code (AGPLv3), so no external license imposes different constraints.
- The Gradle libraries use the **Apache 2.0** license (AndroidX/Compose/Material 3, OkHttp and Okio, kotlinx.coroutines, the Kotlin standard library, the Gradle wrapper; a few indirect Guava dependencies are MIT or BSD); the **SpeexDSP** code included in `third_party/` is **3-clause BSD**, also compatible with the GPLv3 (full list in [`third_party/SBOM.md`](third_party/SBOM.md)). Apache 2.0 is **compatible with GPLv3** (it would not be with "GPLv2 only"): that is why version 3 was chosen.
- The connection to an OpenWebRX server takes place over the network with a protocol: the client contains no server code.
- If VibeSDR code (GPLv3) were copied in the future the choice would remain compatible; if OpenWebRX code (AGPLv3) were copied, the AGPL obligations would also have to be met.

To redistribute the app on stores (for example Google Play) the store's conditions still have to be checked against the GPL.

<a id="en-structure"></a>
## 5. Directory structure

```
StupiSDR/
├─ README.md                    this file (Italian + English)
├─ LICENSE                      text of the GNU GPL version 3
├─ third_party/                 third-party open source code (SpeexDSP) and SBOM
├─ version.properties           version number (e.g. version=0.1)
├─ settings.gradle.kts, build.gradle.kts, gradle.properties
├─ gradlew, gradlew.bat, gradle/wrapper/      Gradle wrapper (Gradle 9.3.1)
└─ app/
   ├─ build.gradle.kts          module configuration, version, APK name
   ├─ proguard-rules.pro
   └─ src/main/
      ├─ AndroidManifest.xml    permissions, mediaPlayback service
      ├─ jni/                   native noise-reduction library: JNI bridge and ndk-build files
      ├─ res/                   adaptive icon, themes
      └─ java/it/iu2tzo/stupisdr/
         ├─ Adpcm.kt            IMA-ADPCM decoder (FFT and audio)
         ├─ OwrxClient.kt       WebSocket client of the OpenWebRX protocol
         ├─ AudioPlayer.kt      audio playback (AudioTrack)
         ├─ Denoiser.kt         noise reduction (bridge to SpeexDSP)
         ├─ Waterfall.kt        palettes and circular buffer of the waterfall
         ├─ SdrEngine.kt        shared state, tuning commands, reconnection
         ├─ ReceiverService.kt  foreground service, MediaSession, notification
         ├─ ServerStore.kt      saved servers
         ├─ MainActivity.kt     main activity
         ├─ car/                Android Auto: StupiCarService.kt, CarScreens.kt
         └─ ui/                 Theme.kt, Screens.kt, WaterfallView.kt, Util.kt
```

The `build/`, `.gradle/`, `.idea/`, `local.properties`, `*.apk` and `.DoNotDistribute/` (private test data) folders are not versioned.

<a id="en-build"></a>
## 6. How to build

**Requirements**

- **JDK 17 or later** (the one included in Android Studio will do).
- **Android NDK r28.2.13676358** (`ndkVersion` in `app/build.gradle.kts`; from the SDK Manager) for the native noise-reduction library, built with `ndk-build` (`app/src/main/jni/`); ABIs arm64-v8a and armeabi-v7a.
- **Android SDK** with platform 36 (Gradle downloads it if missing, once the licenses are accepted) and the build-tools.
- An Internet connection at the first build (Gradle and dependencies).
- A `local.properties` file in the root with the SDK path, for example `sdk.dir=C:/Users/<user>/AppData/Local/Android/Sdk` (or the `ANDROID_HOME` environment variable). It is not versioned.

**Command-line build** (example with Git Bash on Windows):

```bash
export JAVA_HOME="C:/Program Files/Android/Android Studio/jbr"
export ANDROID_HOME="$LOCALAPPDATA/Android/Sdk"
./gradlew --no-daemon :app:assembleDebug
```

On Linux / macOS it is enough to set `JAVA_HOME` and `ANDROID_HOME` and run `./gradlew :app:assembleDebug`.

Result: `app/build/outputs/apk/debug/app-debug.apk` and a copy named `.DoNotDistribute/apk/StupiSDR.<version>.apk`. The build takes about one or two minutes.

**Installing on a connected phone** (USB debugging enabled):

```bash
adb install -r .DoNotDistribute/apk/StupiSDR.<version>.apk
adb shell am start -n it.iu2tzo.stupisdr/.MainActivity
```

Alternatively you can open the folder in **Android Studio** and press *Run*.

**Release:** `./gradlew :app:assembleRelease` produces a minified APK (`isMinifyEnabled`). To sign it you need your own keystore: create the file `.DoNotDistribute/signing.properties` (not versioned) with the keys `storeFile`, `storePassword`, `keyAlias` and `keyPassword`; without that file the release APK stays unsigned and cannot be installed. The keystore and the passwords must never be versioned. The signed APK is copied to `.DoNotDistribute/apk/StupiSDR.<YYYYMMDD>.<version>.apk`. Updates install over an existing version only if signed with the same key (when switching from a debug build to a release one, or vice versa, the app must be uninstalled).

**Google Play (internal testing) and Android Auto:** with the Car App library, in a real car the app must appear as installed from Google Play (Android Auto's *Unknown sources* option does not apply to this library; on the Desktop Head Unit the debug build works instead). To try it in a car, upload a signed **Android App Bundle** to the Play Console *Internal testing* track (needs a developer account, 25 dollars one-off; internal testing does not need the 12 testers required for closed testing and production):

```bash
./gradlew :app:bundleRelease
```

The AAB is in `app/build/outputs/bundle/release/app-release.aab` and Gradle copies it automatically as `.DoNotDistribute/apk/StupiSDR.<YYYYMMDD>.<version>.aab`. The Console warning about "debug symbols" can be ignored: the only native code is a Jetpack Compose library. Every upload needs a higher `versionCode`: it rises by itself at every build (see below). The AAB is signed with the same key as the release APK (which acts as the upload key with *Play App Signing*). In the Console: *Test and release → Testing → Internal testing*, a tester list with your Google address, a new release with the AAB, then open the opt-in link on the phone; first uninstall the manually installed app (different signature and installer). For a published app Google also requires a privacy policy, the data safety declaration, the content rating and the foreground service declaration (`FOREGROUND_SERVICE_MEDIA_PLAYBACK`).

<a id="en-version"></a>
## 7. Versioning

- It starts at **0.1**. Minimal changes: **+0.01** (0.11 … 0.19). Significant changes: **+0.1** (0.2, 0.3 …).
- Versions are **decided by the author**; assistants can only propose them.
- The displayed name is **build date + version**: `YYYYMMDD.version`, for example `20261108.0.1`.
- The version number is in `version.properties`; the build number N (`build` key) is in the same file and does not rise by itself: it is raised by hand at every important change, repeated debug builds reuse it; building a `d` (or `r`) APK, Gradle deletes the old `d` (or `r`) APKs. Version name and `versionCode` = (major×10+minor)×100 + N: **debug** `0.2d46` (code 246), **release APK** `0.2r46` (code 246), **Google Play** (AAB) `0.246` (code 246); 0.3 starts at code 300.
- The debug APK is copied as `.DoNotDistribute/apk/StupiSDR.<version>.apk`.
- **Released** versions have no `d` suffix: every release has a Git tag (`v0.1`, `v0.2` …) and a GitHub release with the news in Italian and English and the signed APK attached. After a release, the next version is +0.1 with the `d1` suffix.
- The version is visible in the app, in the *Settings* dialog (gear icon) of the servers page.

<a id="en-works"></a>
## 8. How it works

- **Protocol:** a single WebSocket (`http` → `ws`, `https` → `wss`, path `/ws/`). Text handshake `SERVER DE CLIENT client=stupisdr type=receiver`, then JSON messages (configuration, profiles, modes, bookmarks, S-meter, errors) and binary frames: FFT (compressed with ADPCM or `float32`) and audio (mono 12 kHz, HD mono 48 kHz, HD stereo, with ADPCM).
- **Commands sent:** `connectionproperties`, `dspcontrol` (offset frequency, modulation, passbands, squelch) and `selectprofile`. On a profile change the server sends the center and the profile in separate messages (and `samp_rate` only if it changes): at every new center or width the waterfall and the view are reset and the starting frequency is recomputed.
- **Spectrum and waterfall:** the server sends the FFT of the whole profile (center ± half the sampling rate); zoom and panning happen on the client. The waterfall is a circular buffer in a `Bitmap` (512 rows, up to 4096 columns) with an automatic noise threshold (20th percentile averaged over time).
- **Engine:** `SdrEngine` is a singleton that exposes the state as a `StateFlow` and sends the commands; it reconnects up to five times with increasing delay.
- **Background:** `ReceiverService` is a foreground service of type `mediaPlayback` with `MediaSession`, a notification with a "Disconnect" action, a partial wake lock and a Wi-Fi lock. On phones with aggressive battery management it may be necessary to disable battery optimization for the app.
- **Exit:** the "back" button from the server list closes the app completely (service, notification and process).

<a id="en-use"></a>
## 9. Using the app

1. **Add server** (button at the bottom) and enter a name and address, for example `http://192.168.1.50:8073` or `https://owrx.yourdomain.com`.
2. Tap a server to connect; long press to edit it.
3. On the receiver page:
   - **Spectrum (top, with the peaks):** the cursor follows your finger; a tap tunes.
   - **Waterfall (bottom):** drag to pan, pinch to zoom, tap to tune. Frequencies snap to multiples of the **Step** set at the bottom of the page.
   - **Profile** and **Bookmark:** menus at the top; a bookmark sets frequency and modulation.
   - **Frequency:** tap the big digits to type it.
   - **Settings** (gear): volume, squelch (with the "Set to current level + 2 dB" button), **noise reduction** (off by default: removes the background hiss in the analog modes NFM, AM, SSB and CW with the SpeexDSP denoiser, on mono audio only, digital modes untouched), bandwidth, palette, contrast, zoom reset, theme.
4. The back arrow disconnects; a second "back" from the list closes the app.

<a id="en-limits"></a>
## 10. Known limitations

- HTTPS connections with a **self-signed** certificate are not supported (a clear error is shown to the user).
- No *magic key* for controls locked by the operator, no password authentication.
- No change of the SDR's center / frequency nor change of SDR; no panel for server-side decoders (ADS-B, DAB, FT8, RDS, DMR …): digital modes use the underlying demodulator.
- S-meter in relative dB (not calibrated in dBm / S units).
- Layout designed for phones in portrait: the orientation is locked to portrait (`screenOrientation="portrait"`).
- Android Auto: experimental integration; host rule: at most 5 templates per task, a new template does not use quota only if it has the same type, title and items (count and titles); lists (`ListTemplate`) are blocked while driving, so grids are used; in a real car it only works with the app installed from Google Play (see section 6); in the release build only the Android Auto host can connect (host validator with certificate fingerprint, not tested in a car); debug builds accept any host for the DHU.
- Interface in Italian only.

<a id="en-third"></a>
## 11. Third-party libraries

Full list with versions and licenses in [`third_party/SBOM.md`](third_party/SBOM.md) (also as [CycloneDX](third_party/sbom.cdx.json)). Third-party code included in the repository lives in [`third_party/`](third_party/).

- **[SpeexDSP](https://github.com/xiph/speexdsp)** (Xiph.Org Foundation, 3-clause BSD license): preprocessor used for noise reduction on analog-mode audio; sources unmodified in `third_party/speexdsp/`, built as a native library with the NDK.
- Apache 2.0 license (Gradle libraries): AndroidX (Activity, Core, Lifecycle, Car App), Jetpack Compose and Material 3, OkHttp 4.12 with Okio, kotlinx.coroutines, the Kotlin standard library, and the Gradle wrapper.
- Build tools, not distributed: Android Gradle Plugin, Gradle, Android NDK, OpenJDK.

*OpenWebRX is a project by Jakob Ketterl, OpenWebRX+ by Marat Fayzullin (luarvique), with their respective trademarks and licenses. StupiSDR is an independent project, not affiliated with those projects.*
