# YTShort2Long

Editor video Android nativo in **Kotlin, Jetpack Compose e Material 3**, con interfaccia italiana e tema scuro. L'elaborazione avviene sul dispositivo con Jetpack Media3; i video non vengono caricati online.

## Funzioni

- Importazione con Storage Access Framework, senza accesso globale alla galleria.
- Intro e outro indipendenti, da 0 a 600 secondi, anche frazionari, in accordion inizialmente chiusi.
- Sfondo personalizzato tramite Hex `#RRGGBB`.
- Testo distinto per intro/outro, colore, dimensione, box con colore/opacità e posizione alto/centro/basso.
- Proporzioni originali di default entro 1920×1080, senza ingrandimento; canvas 16:9 a 1920×1080 attivabile.
- Video centrato e proporzionato; pinch-to-zoom, trascinamento, quattro maniglie angolari, cursori equivalenti e ripristino.
- Ritaglio del contenuto oltre il canvas e anteprima con lo stesso shader dell'esportazione.
- Riproduzione e scrubber sull'intera timeline, inclusi intro e outro; audio originale conservato e silenzio negli intervalli aggiunti.
- Preset «Estendi ad almeno 3:01», che non accorcia video o padding già più lunghi.
- Esportazione MP4 H.264/AAC SDR, massimo 30 fps, con servizio in primo piano, progresso reale, stima del tempo e annullamento.
- Logo ricolorato con nero AMOLED `#000000` e rosso YouTube `#FF0033`, icona adattiva entro l'area sicura Android e interfaccia nera con accenti rossi e dettagli grigi neutri.
- Salvataggio in `Movies/YTShort2Long` e condivisione su YouTube, con selettore Android come alternativa se YouTube non è installato.
- Ripristino della bozza dopo ricreazione dell'Activity; il rendering prosegue quando l'Activity passa in background.

Il formato e la durata del file sono controllati dall'app; la classificazione finale del caricamento dipende da YouTube.

## Avvio e compilazione

Richiede **JDK 17**, Android SDK **36** e Build Tools **35.0.0**. Android minimo: **10 / API 29**. Target: **API 36**.

1. Apri questa cartella in Android Studio e seleziona JDK 17 come Gradle JDK.
2. Installa la piattaforma Android 36 tramite SDK Manager. Android Studio genera `local.properties` con il percorso SDK.
3. Avvia la configurazione `app` su un dispositivo o emulatore.

Da PowerShell, con SDK configurato:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
.\gradlew.bat :app:connectedDebugAndroidTest
```

Su macOS/Linux usa `./gradlew`. Il wrapper Gradle 8.13 è incluso e verifica il checksum della distribuzione. Le versioni delle dipendenze sono fissate.

APK installabile: `app/build/outputs/apk/debug/app-debug.apk`. La build release genera un APK **non firmato**: configura la tua chiave prima della distribuzione.

## Uso

1. Tocca **Importa video** e seleziona il file.
2. In **Padding e durata**, apri gli accordion intro/outro per impostare durata e testo. Sposta lo scrubber negli intervalli aggiunti per vedere il risultato.
3. In **Formato e canvas**, attiva il 16:9 e regola il video con gesti o cursori. Le maniglie restano sul bounding box effettivo: quando escono dal canvas, puoi usare i cursori o ripristinare la centratura.
4. Tocca **Esporta video**. L'anteprima viene sospesa per liberare le risorse video. Puoi annullare dalla schermata o dalla notifica.
5. Al termine, scegli **Salva in Galleria** o **Condividi su YouTube**. I pulsanti si riferiscono all'ultima esportazione completata; dopo ulteriori modifiche, esporta una nuova versione.

L'autorizzazione alle notifiche su Android 13+ è facoltativa per il rendering. Il servizio usa `mediaProcessing` su Android 15+ e `dataSync` sulle versioni precedenti.

## Struttura

```text
app/src/main/java/com/ytshort2long/
  model/  # Impostazioni, timeline, dimensioni e geometria pura
  data/   # Metadata, MediaStore e FileProvider
  ui/     # ViewModel / StateFlow, schermata Compose e player
  video/  # Shader GPU, immagini di padding, composizione e servizio export
```

Vedi [AGENT.md](AGENT.md), [ARCHITECTURE.md](ARCHITECTURE.md) e [TASKS.md](TASKS.md). Ogni modifica è registrata con un Conventional Commit locale; nessun push.

## Verifica

- Test JVM: fitting, crop, spostamento, ancoraggio di tutte le maniglie, limiti numerici, timeline, preset e parser Hex.
- Test Android: avvio schermata e rendering MP4 reale da una sorgente sintetica; controllo dei pixel intro/video/outro, testo, bande colorate, zoom/pan, dimensioni, durata e presenza della traccia audio. Verifica del servizio in primo piano, annullamento con pulizia dei file parziali, MediaStore e URI di condivisione.
- `lintDebug` tratta gli avvisi come errori. Sono esclusi soltanto i suggerimenti di aggiornamento delle dipendenze, perché le versioni sono fissate come insieme verificato.

I risultati effettivi dell'esecuzione sono riportati in [TASKS.md](TASKS.md).

### Prova facoltativa con un video locale

`LocalVideoCompatibilityTest` verifica un video reale fornito localmente: importazione tramite content URI, anteprima originale/16:9, seek e redraw, rilascio del player durante l'export, MP4 completo con intro/outro e traccia audio. Il video non viene incluso nel repository. Senza l'argomento `localVideo=true`, questa prova viene saltata.

Con un emulatore/dispositivo connesso e `adb` nel PATH:

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell mkdir -p /sdcard/Android/data/com.ytshort2long/files
adb push "percorso-del-video.mp4" /sdcard/Android/data/com.ytshort2long/files/camera-sample.mp4
adb shell am instrument -w -r -e class com.ytshort2long.video.LocalVideoCompatibilityTest -e localVideo true com.ytshort2long.test/androidx.test.runner.AndroidJUnitRunner
```

Le due immagini di anteprima e `camera-compatibility-export.mp4` restano nella stessa directory del dispositivo per l'ispezione. La copia temporanea in MediaStore viene eliminata al termine. Il test mantiene un limite di 15 minuti per il rendering e controlla fotogrammi in intro, video e outro.

Per provare l'ultimo video già selezionato nell'app, aggiungi `-e useLatestGrant true`: viene usato il permesso URI persistente e il video originale non viene eliminato. `-e exportLandscape false` verifica l'output nelle proporzioni originali; `-e introMs 0` esclude l'intro. Il test salva anche `camera-export-trace.json`, contenente i contatori e i timestamp della pipeline. Sui dispositivi fisici sblocca lo schermo prima della prova; il test lo mantiene acceso fino alla fine. Se sono collegati più dispositivi, specifica il seriale tramite `adb -s`.

### Verifiche su dispositivo fisico

- Video verticali con metadata di rotazione 90°/270°, orizzontali, silenziosi e con audio udibile.
- Sorgenti H.264, HEVC/HDR e frame rate variabile, inclusa la sincronizzazione audio nelle transizioni.
- Export con solo intro, solo outro, entrambi o nessuno; confronto di testo, sfondo e crop con l'anteprima.
- Rotazione dello schermo, background, notifica negata, annullamento, memoria piena, URI revocato e codec non supportato.
- Galleria e condivisione su YouTube, con e senza l'app installata; TalkBack, font grandi e schermi piccoli.

## Limiti operativi

Il servizio resiste alla ricreazione dell'Activity, ma non riprende un export dopo la terminazione del processo o un arresto forzato. I file parziali vengono eliminati alla cancellazione e al successivo avvio del rendering. Gli MP4 completati sono conservati nello spazio privato dell'app per la condivisione; salva in Galleria per conservarli indipendentemente dall'app. Il supporto dei formati e le prestazioni dipendono dai codec del dispositivo; l'encoder può ridurre la risoluzione se quella richiesta non è supportata. Il testo troppo lungo per il canvas viene troncato con ellissi, nello stesso modo in anteprima ed esportazione.

## Riferimenti tecnici

- [Media3 Transformer](https://developer.android.com/media/media3/transformer)
- [Composizioni con più media](https://developer.android.com/media/media3/transformer/composition)
- [Tipi di foreground service Android](https://developer.android.com/develop/background-work/services/fgs/service-types)
- [Compatibilità Android Gradle Plugin 8.13](https://developer.android.com/build/releases/agp-8-13-0-release-notes)
