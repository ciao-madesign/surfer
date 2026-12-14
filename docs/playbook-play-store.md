# Playbook — dal progetto web su GitHub alla pubblicazione su Google Play (TWA)

> Ricavato dalla pubblicazione di Adapta (2026-12-14). Vale per un sito/PWA già online che diventa app Android con Bubblewrap (TWA). Le regole di Google cambiano: verifica nella Play Console i punti marcati **[verificare]**.
>
> Nota per Orme/Surfer: l'app è nativa (Android Studio), non una TWA. Valgono le parti su Play Console, dichiarazioni, scheda, test chiuso e firma; non servono Bubblewrap né il manifest PWA. Vedi la sezione «Prima di pubblicare su Google Play» di `ROADMAP.md`.

## Prima di iniziare (una volta sola)
- Account sviluppatore Google Play (25 $ una tantum) con identità verificata.
- Sito pubblico in HTTPS con: informativa privacy, pagina di **cancellazione dati** raggiungibile senza login, email di supporto che riceve davvero posta.
- Telefono Android per provare; PC con Node, JDK 17 (`winget install EclipseAdoptium.Temurin.17.JDK`) e Git.

## 1. Decidi il nome del pacchetto — subito
Va scelto **prima** di creare l'app in Play Console e **non si cambia più** dopo la pubblicazione. Scegli lo stesso nome in `android/twa-manifest.json` (`packageId`) e in Play Console. Se non coincidono, il caricamento fallisce ("il pacchetto deve avere il nome …").

## 2. Prepara il sito
1. File `/.well-known/assetlinks.json` servito con **200 senza redirect**, con pacchetto e impronta SHA-256. Se hai un middleware, escludi `.well-known/` dal matcher.
2. Pagina pubblica di cancellazione dati (con cancellazione automatica dopo conferma via email).
3. Manifest PWA, icone 192/512, `start_url` coerente.

## 3. Genera chiave e app
1. `keytool -genkeypair -v -keystore android.keystore -alias <alias> -keyalg RSA -keysize 2048 -validity 10000` (su Windows in italiano la conferma è `si`).
2. **Salva `android.keystore` e le password fuori dalla repo, in due copie.** Se le perdi non puoi più aggiornare l'app.
3. `keytool -list -v -keystore android.keystore -alias <alias>` → copia l'**SHA-256**; mettilo in `assetlinks.json` e pubblica il sito.
4. In `android/`: `npx @bubblewrap/cli@1.27.0 update` (versionName `1.0.0`), poi `build`. Se Gradle dice "Could not reserve enough space": `echo org.gradle.jvmargs=-Xmx768m > %USERPROFILE%\.gradle\gradle.properties`.
5. Risultato: `app-release-bundle.aab` (per Play) e `app-release-signed.apk` (per il sito).
6. Prova l'APK sul telefono: si apre **senza barra del browser**, login ok, notifiche ok.

## 4. Play Console
1. **Crea app**: nome, lingua, App, Gratuita.
2. **Account di prova per i revisori**: crea un account separato (es. `testaccount@tuodominio`), non dati personali; con un piano/dati già dentro; **prova il login** prima di scrivere la password in console.
3. **Contenuti dell'app** (tutte le dichiarazioni): norme sulla privacy (URL), accesso all'app (credenziali), annunci, classificazione contenuti, pubblico di destinazione (18+ se adulti), condivisione contenuti utenti, ID pubblicità, funzionalità finanziarie, funzionalità di salute, **Sicurezza dei dati** (e URL cancellazione dati).
4. **Scheda dello store**: nome (max 30), descrizione breve (max 80), completa (max 4000), icona 512×512, immagine in primo piano 1024×500, ≥4 screenshot 9:16 (≥1080 px).
5. **Test chiuso → Crea nuova release** (nuovo account personale: il test chiuso è obbligatorio prima della produzione): carica l'`.aab`, accetta Play App Signing, note di rilascio, **Paesi**, **Tester** (elenco email Gmail + email feedback).
6. **Invia modifiche per revisione**.

## 5. Dopo il primo caricamento
1. Play Console → Configurazione → Integrità dell'app → Firma dell'app → copia la **seconda SHA-256** e **aggiungila** (non sostituire) in `assetlinks.json`; pubblica il sito. Senza, l'app da Play mostra la barra del browser.
2. Raccogli i tester richiesti (**[verificare]** minimo e giorni: a memoria 12 per 14 giorni consecutivi; devono tenere l'app installata).
3. Passati i giorni richiesti: Dashboard → richiedi accesso alla produzione → release di produzione.

## 6. Download diretto dal sito (facoltativo)
Repo pubblica a parte per le Release (il repo principale può restare privato): asset sempre chiamato `app.apk`, link `https://github.com/<org>/<repo>/releases/latest/download/app.apk`. Per ogni versione: nuovo `versionCode`, `update` + `build`, nuova Release con l'APK e nuovo AAB in Play.

## Errori incontrati (da non ripetere)
| Errore | Causa | Soluzione |
|---|---|---|
| "Il pacchetto deve avere il nome X" | Pacchetto diverso da quello della console | Scegliere il nome prima; ricompilare con `packageId` corretto |
| App con barra del browser | `assetlinks.json` senza l'impronta giusta, o redirect | 200 senza redirect; aggiungere anche l'impronta di Play App Signing |
| Revisori non entrano | Password dell'account di prova diversa da quella scritta in console | Provare sempre il login prima di inviare |
| Gradle: memoria | JVM troppo grossa | `org.gradle.jvmargs=-Xmx768m` |
| Pubblicare bloccato | Dichiarazioni mancanti (finanziarie, ID pubblicità, descrizione, paesi) | Compilare tutto il "Contenuti dell'app" prima di inviare |
| Notifiche non attivabili dentro la TWA su telefono nuovo | Da indagare | Attivarle da Chrome |

## Tempi indicativi
Preparazione 1-2 ore, dichiarazioni e scheda 1-2 ore, revisione Google ore/giorni, test chiuso almeno 14 giorni se richiesto.
