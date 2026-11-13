# third_party — software open source usato / open source software used

**Italiano.** Questa cartella contiene il codice **non nostro** incluso nel progetto, ciascun componente in una sottocartella propria con il testo della sua licenza (`COPYING`) e gli autori. Regole: non si modificano i file di questa cartella (se serve una modifica si annota in `SBOM.md`); il codice nostro che li usa sta fuori (per esempio `app/src/main/jni/`). L'elenco completo dei componenti, comprese le librerie Gradle dell'APK, con versione, licenza e origine, è in [SBOM.md](SBOM.md) (leggibile) e [sbom.cdx.json](sbom.cdx.json) (formato CycloneDX, per gli strumenti). Ogni volta che si aggiunge, aggiorna o toglie un componente open source si aggiornano entrambi i file e le menzioni nel `README.md`, nel sito e nelle informazioni per Google Play.

**English.** This folder holds the **third-party** code included in the project, each component in its own subfolder with its license text (`COPYING`) and authors. Rules: files here are not edited (if a change is needed it is recorded in `SBOM.md`); our own code that uses them lives elsewhere (for example `app/src/main/jni/`). The full component list, including the Gradle libraries in the APK, with version, license and origin, is in [SBOM.md](SBOM.md) (readable) and [sbom.cdx.json](sbom.cdx.json) (CycloneDX format, for tools). Whenever an open source component is added, updated or removed, both files and the mentions in `README.md`, the website and the Google Play information are updated.

| Cartella / Folder | Componente / Component | Licenza / License |
|---|---|---|
| `speexdsp/` | SpeexDSP 1.2.1 (Xiph.Org) | BSD-3-Clause |
