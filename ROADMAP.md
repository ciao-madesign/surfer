# Prossimi passi

Regola guida: la soluzione più semplice, gratuita e a basso rischio. Ordine di priorità: privacy e sicurezza, flussi, modularità e portabilità, integrazioni.

## Beta: a che punto siamo (14/12/2026)
`main` contiene tutto: sito, server, marchio (logo, wordmark animato, colori `#16B8B0`, `public/brand/`), app Android (pacchetto `it.orme.live`) e documenti. Test: 66/66. Verifica di coerenza fatta da un revisore indipendente: nessun punto bloccante.

**Bloccanti, a carico del responsabile**
1. Compilare e provare l'app Android in Android Studio (sync, errori, tre ingressi, Eventi), poi prova su telefono vero a schermo spento (almeno 3 ore).
2. Chiave di firma (keystore, fuori dal repo), primo APK, account Play Store per il test chiuso (`docs/android-distribuzione.md`).
3. Prove sul campo: iPhone con Overland dopo l'introduzione del consenso; Android con Traccar Client (OwnTracks e GPSLogger mai provati, restano solo nei documenti).
4. Revisione legale di privacy, condizioni e `docs/pre-dpia.md`, prima di aprire le iscrizioni al pubblico.
5. Contatto: sostituire `ciao.madesign@gmail.com` con una casella dedicata.

**Da decidere prima della beta**
6. Dominio definitivo (`orme.it` o `orme.live`, non comprati; si compra quando il prototipo è pronto). Elenco dei file da cambiare: `docs/cambio-dominio.md`. Oggi sito, app e immagine social usano `surfer-eta.vercel.app`; cambiarlo dopo la pubblicazione rompe i link condivisi.
7. Controlli su nome, marchio, store e profili social.
8. Regione di Upstash, conservazione di log e backup, licenze delle mappe, Vercel Hobby (solo uso non commerciale).
9. Opacità della trama di sfondo (`public/css/app.css`, oggi 9%).

**Funzioni non ancora fatte**
10. Allenamento ed Escursione: server (attività con una sola persona, scadenza 12 ore, «Termina» che cancella tutto), pagina del sito per avviarle, pagina live adattata, testi legali. Nell'app c'è solo la schermata con l'avviso. Se non basta, rimandare dopo la beta.
11. Notifiche (Firebase) e link verificati `/track` e `/live` aperti nell'app (`assetlinks.json`).
12. Home e testi del sito: oggi parlano solo di gare, senza app, iscrizione autonoma e altre app di tracciamento. Testi da proporre e far approvare prima.

**Marchio e rifiniture**
13. Icona iPhone e rinomina del progetto iOS (cartella e target ancora `TrailTrack`).
14. Decidere se `logo_mark.xml` dell'app deve somigliare al logo ufficiale.
15. Eliminare le bozze del logo in `docs/brand/`.
16. Usare l'animazione del logo nell'app (schermata di avvio).

## Fatto (audit di novembre 2026, fasi 0–6)
- Ritocchi UX e accessibilità; validazioni, regione UE, attribuzione meteo; segreto del report dedicato.
- Dati live: storico più lungo, invii non sovrapposti, stima d'arrivo sospesa dopo 3 minuti senza segnale, «Ultimo segnale» per corridore, tessere ridotte.
- Scadenza link: 24 ore dopo la fine; 7 giorni dall'avvio; 15 giorni se la gara non parte.
- Cancellazione completa (anche su Neon), link del report revocabile, diritti del corridore (`/api/device/me`).
- Limiti anti-abuso, hash IP con sale giornaliero, token solo nell'indirizzo.
- Consenso esplicito del corridore (browser e Overland), non retroattivo, registrato su Neon.
- Privacy e condizioni allineate, pre-DPIA (`docs/pre-dpia.md`), CSP e Permissions-Policy.
- SEO di base e nuovo logo.

## Basi per gli sviluppi futuri: a che punto siamo

| Sviluppo | Base già pronta | Cosa manca |
|---|---|---|
| Altre app di tracciamento (OsmAnd/Traccar, OwnTracks, GPSLogger) | Funzione di invio unica con validazioni, consenso, limiti, token del corridore; adattatore Overland già scritto come modello | Un piccolo adattatore per formato (stesso schema di `overland()`), guida per Android |
| Profilo personale e dashboard | Tabelle `accounts`, `races.account_id`, scadenze per profilo nello schema; cancellazione e consenso già agganciati ai dati | Nessun flusso di profilo: chiave/email, dashboard, conferme, DPIA completa |
| API stabile / app ufficiali | Interfacce `store` e `archive` separate; handler indipendente da Vercel | Prefisso `/api/v1` con alias, documentazione dell'API, esportazione JSON/GPX |
| Portabilità (altri hosting, Cloudflare, self-hosting) | Handler senza dipendenze da Vercel, archivio dietro interfaccia | I comandi Redis sono ancora nell'handler: serve un'interfaccia di dominio e una suite di test comune per store e archive |
| Un solo dominio con WizTrail | Nessun vincolo tecnico; pagine su percorsi propri | Decisione su percorso o sottodominio (sezione 6) |
| Scalare | Cache CDN per chi guarda, limiti, archivio ripetibile | Misurare i comandi Redis con una gara vera; cache per istanza |

## Piano dell'app (aggiornato l'11/12/2026)
Nome definitivo: **Orme** (provvisorio solo per i controlli finali su store e marchio). Schermata iniziale a tre ingressi: **Gara / Allenamento-Escursione / Segui**, senza account, ricorda l'ultima scelta. L'organizzatore non è più un ingresso dell'app: usa il sito.

**Regola di lavoro per i testi:** i testi visibili all'utente (etichette, messaggi, avvisi, privacy) si propongono e li approva il responsabile prima di entrare nel codice.
**Regola sito/app:** ogni funzione sta su entrambi, oppure è segnata «solo sito» / «solo app».

Fatto sul branch di sviluppo (mai compilato né provato):
- Tre ingressi con i testi approvati; elenco «Eventi» per chi segue (aggiunta da link/QR, visione in app, rimozione con conferma); schermata Allenamento/Escursione con avviso (senza funzioni); rinomina in Orme su app e sito (pacchetto `it.orme.live`); logo provvisorio.

Prossimi passi, in ordine:
1. **Prova di quello che c'è** in Android Studio (nuovo ZIP, sync, correzione di eventuali errori di compilazione, prova di ingressi ed Eventi).
2. ~~Logo in Figma~~ **Fatto (14/12/2026):** logo, wordmark in Krona One, varianti scure e animazione in Figma e in `public/brand/`; applicati a sito e app.
3. ~~Unione con il branch del coordinamento~~ **Fatto (14/12/2026):** tutti i rami uniti in `main` con la PR #4; pacchetto `it.orme.live`.
4. **Fatto (21/12/2026), da provare con l'app:** ~~Server per Allenamento ed Escursione~~ (`server/activities.js`, `docs/API.md`, 9 test). Restano i testi visibili da approvare. Dettagli originali: attività con una sola persona, scadenza 12 ore prolungabile, «Termina» che cancella tutto, invio meno frequente (allenamento ~10 s/30 s, escursione ~60 s/2 min), GPX facoltativo, quota e coordinate, zona privata in allenamento. Testi da approvare. Vedi `docs/proposta-attivita.md` (sul branch del coordinamento).
5. **Flusso nell'app per Allenamento ed Escursione:** scritto il 21/12 (`TrainActivity`, `Outing.kt`), mai compilato né provato. Da fare: prova in Android Studio, poi prova di 3 ore a schermo spento su telefono vero.
6. **Sito:** pagina di avvio dell'attività, pagina live adattata, privacy e condizioni aggiornate.
7. **Notifiche Firebase** per chi segue (partenza, checkpoint, arrivo, segnale perso; rientro in ritardo) e «prolunga» nell'app.
8. **Chiusura per la pubblicazione:** chiave di firma, primo APK, prova su telefono vero, Play Store (`docs/android-distribuzione.md`). Il pacchetto non si cambia più dopo la pubblicazione.

Da decidere: dominio nuovo (probabilmente `orme.it` o `orme.live`, non ancora comprato; fino ad allora `surfer-eta.vercel.app`); controllo marchio e nome sugli store; Organizzatore nell'app (dopo, con dati d'uso reali; per ora ingresso comodo a `/gestisci`, solo se serve).

## Fase 7: stato
Fatto:
- Dati live dietro un'interfaccia (`server/repo.js`): nessun comando Redis nell'handler; suite di conformità comune per repo e archivio (`tests/conformance.test.js`).
- Handler diviso in moduli: `common`, `races`, `ingest`, `finish`, `views` e lo smistamento in `handler.js`.
- `/api/v1` (alias dei percorsi attuali) e documentazione in `docs/API.md`.
- Adattatori per Traccar Client/OsmAnd, OwnTracks e GPSLogger, con guida per Android in `/gestisci` (Traccar Client). **Non ancora provati su un telefono Android: nella pagina di gestione la guida è segnata «sperimentale» finché non c'è una prova.**
- Script delle migrazioni: `npm run migrate` (`--dry` per vedere cosa farebbe).

Rimandato (con motivo):
- `endRace` asincrono: oggi l'archiviazione dura pochi secondi al massimo e ha un nuovo tentativo giornaliero; si rivede se i tempi crescono.
- Esportazione JSON/GPX: l'unico dato non già nel report sarebbe lo storico GPS, che per scelta di privacy non esce dal sistema.
- Cache per istanza per ridurre i comandi Redis: prima misurare il consumo con una gara vera (rischio di dati vecchi, ad esempio sul consenso).
- Link di gestione rigenerabile e anteprima «come lo vede chi segue».
- Altri formati di tracciamento oltre ai quattro attuali; Cloudflare, app native, integrazioni con Strava/Garmin/Apple/Health Connect, LoRa.

## Da fare prima del lancio pubblico
- Prova su iPhone con Overland: il corridore apre il suo link, dà il consenso, poi parte l'app.
- Controllare in produzione mappe, meteo e pagine con la CSP; provare l'archivio su Neon con una gara vera.
- Verificare per iscritto la regione del database Upstash (la privacy cita Francoforte solo per Vercel e Neon).
- Verificare la retention dei log di Vercel e dei backup di Neon e Upstash.
- Sostituire il contatto con una casella dedicata (oggi ciao.madesign@gmail.com).
- Far rivedere privacy, condizioni e `docs/pre-dpia.md` da un legale o DPO.
- Rivalutare le licenze delle mappe (Esri, OpenTopoMap) e i limiti dei servizi gratuiti.
- Confermare l'opacità della trama di sfondo (`public/css/app.css`, oggi 6%; trama rifatta senza giunture e alleggerita il 14/12).
- Cambiando dominio: aggiornare canonical, `og:url`, `og:image`, sitemap, robots e dati strutturati.

## Prima di pubblicare su Google Play
Da `docs/playbook-play-store.md` (ricavato dalla pubblicazione di Adapta, 14/12/2026), adattato a Orme: l'app è nativa, quindi non servono Bubblewrap né manifest PWA. Il resto di `docs/android-distribuzione.md` (chiave, APK, scheda) resta valido. I punti **[verificare]** vanno controllati nella Play Console, perché le regole di Google cambiano.

1. **Nome del pacchetto**: `it.orme.live` (già in `android/app/build.gradle.kts`). Deve coincidere con quello scelto alla creazione dell'app in Play Console e **non si cambia più** dopo la pubblicazione. Se il dominio definitivo cambia, il pacchetto non cambia.
2. **Chiave di firma** fuori dal repository, in due copie, con password annotate. Con Play App Signing la tua è solo di caricamento.
3. **Telefono vero**: provare l'APK firmato (non solo da Android Studio) prima di caricare: tre ingressi, Eventi, tracking a schermo spento per almeno 3 ore.
4. **Build**: JDK 17; se Gradle dice «Could not reserve enough space», impostare `org.gradle.jvmargs=-Xmx768m` in `~/.gradle/gradle.properties`.
5. **Link verificati**: servire `/.well-known/assetlinks.json` con 200 **senza redirect**, con pacchetto e SHA-256 della chiave di caricamento. Dopo il primo caricamento in Play, aggiungere (senza sostituire) anche la SHA-256 di «Firma dell'app» (Play Console → Configurazione → Integrità dell'app). Senza, `/track` e `/live` non si aprono nell'app.
6. **Pagina pubblica di cancellazione dati** raggiungibile senza accesso (`/cancella-dati`, da creare): come il corridore cancella i propri dati (pagina `/track`, «Cancella i miei dati»), come l'organizzatore elimina la gara, contatto per le richieste, scadenze automatiche. Serve l'indirizzo nella sezione «Sicurezza dei dati». Testi da proporre e far approvare.
7. **Revisori senza account**: l'app non ha accesso con credenziali. Nella dichiarazione «Accesso all'app» spiegare come provarla e tenere pronti, per tutta la revisione, un link di gara di prova attivo e un link di iscrizione (o la demo `/demo`); verificarli il giorno dell'invio.
8. **Dichiarazioni «Contenuti dell'app»**: norme sulla privacy (indirizzo definitivo), accesso all'app, annunci (nessuno), classificazione dei contenuti, pubblico di destinazione (coerente con «almeno 14 anni o genitore»; decidere con la revisione legale), contenuti degli utenti, ID pubblicità (non usato), funzionalità finanziarie (nessuna), funzionalità di salute (valutare per Allenamento/Escursione), **Sicurezza dei dati** (posizione precisa, nome; condivisa con chi ha il link; cancellazione).
9. **Posizione**: l'app usa un servizio in primo piano di tipo posizione, non `ACCESS_BACKGROUND_LOCATION`: tenerlo così (è la strada più semplice per la revisione). Preparare la spiegazione per `FOREGROUND_SERVICE_LOCATION` ed eventuale video.
10. **Scheda dello store**: nome (max 30), descrizione breve (max 80), completa (max 4000), icona 512×512, immagine in primo piano 1024×500, almeno 4 screenshot 9:16 (almeno 1080 px) **[verificare il minimo]**. Testi da proporre e far approvare.
11. **Test chiuso** (obbligatorio per i nuovi account personali): release con l'AAB, Play App Signing, note di rilascio, paesi, elenco tester (email Gmail) ed email per i commenti. Minimo e durata **[verificare]**: a memoria 12 tester per 14 giorni consecutivi, con l'app installata. Poi richiesta di accesso alla produzione.
12. **Prima di inviare**: compilare tutte le dichiarazioni (una mancanza blocca la pubblicazione) e inviare le modifiche per la revisione.
13. **Facoltativo**: download diretto dell'APK dal sito con una repo a parte per le Release (asset `app.apk`, link `releases/latest/download/app.apk`), `versionCode` crescente a ogni versione.

## Prima di un eventuale uso commerciale
Orme è oggi gratuito e senza scopo di lucro. Prima di un uso commerciale: lasciare Vercel Hobby (solo uso non commerciale), passare a un piano Open-Meteo commerciale o ad altra fonte meteo, rifare la verifica delle licenze delle mappe e aggiornare condizioni e privacy.

## Gare aperte (valutate)
Primo passo realizzato: iscrizione autonoma con link (`/iscriviti`), fino a 20 corridori, consenso nell'iscrizione. Da provare su telefoni veri e da far rivedere a un legale prima di aprirla al pubblico; misurare il consumo Redis con una gara vera. Valutazione e piano in `docs/proposta-gare-aperte.md`. Rimandati: pubblicità, Garmin, app nostra, Cloudflare, gruppi, mappa pubblica.

## Altre attività
- Logo: nuovo simbolo applicato al sito e all'icona Android (file in `public/brand/`). Da fare: icona iPhone, schermata di avvio animata e uso dell'animazione nell'app.
- Landing: controllare le foto su telefono e computer; decidere se usare la foto dell'escursione; demo con percorso e checkpoint di esempio (citare l'organizzatore del tracciato o chiedere il permesso).
- Checkpoint scelti direttamente sulla mappa.
- Allenamento ed Escursione (un solo corridore, dati cancellati a fine attività o dopo 12 ore, prolungabili) e cambio di nome: piano e impatti in `docs/proposta-attivita.md`.
- Più avanti: creazione ufficiale di un design system completo (colori, tipografia, componenti, testi), unico per sito e app Android (e iOS in futuro), così i canali restano allineati. Oggi si usano i valori di WizTrail in `public/css/colors_and_type.css`.
- Android a schermo spento: app nativa in `android/` (provata su emulatore: collegamento, consenso, invio e `/live` ok; manca la prova su telefono reale). Da fare: prova sul campo, link verificati, distribuzione (Play Store o APK).
- Profilo con chiave (scade dopo 90 giorni senza accesso, massimo 1 anno) o con email (conferma dopo 1 anno, eliminazione a 1 anno + 60 giorni) e dashboard «Le mie gare»: sul database solo tempi, statistiche e, per i profili, il percorso.

## 6. Un solo dominio con WizTrail
Obiettivo: evitare due domini separati.
- Strada consigliata: stesso dominio, due progetti Vercel. WizTrail inoltra a Orme un percorso (regola di rinvio); i due progetti si pubblicano separatamente.
- Alternativa: un solo progetto Vercel. Più ordinato, ma sul piano gratuito c'è un limite di funzioni serverless e vanno fusi archivi e attività programmate.
- Da decidere prima del lancio (i link già condivisi non devono rompersi): percorso (`/orme/…`) oppure sottodominio, e dominio proprio al posto di `wiz-trail.vercel.app`.

## Decisioni prese
- Distribuzione dell'app Android (25/11/2026): ad altri utenti, non solo uso personale. Strada: Play Store (test chiuso, poi produzione) e, in parallelo, APK scaricabile dal sito. Guida in `docs/android-distribuzione.md`. La chiave di firma resta fuori dal repository e va conservata in più copie. Link che aprono direttamente l'app: dopo aver fissato firma e dominio.
- Ancora aperta: dominio definitivo (resta `surfer-eta.vercel.app` finché l'utente non decide; l'app è agganciata a questo indirizzo in `AndroidManifest.xml`).
- Confermate: hosting Vercel (salvo alternativa gratuita con uso commerciale); limite 20 corridori per ora; smartwatch e tracker GPS dopo l'app; iOS quando ci sarà l'account sviluppatore Apple.
- App nativa (25/11/2026): Kotlin nativo per Android, Swift per iOS, nessuna dipendenza esterna. Scartato Capacitor: il GPS a schermo spento dipenderebbe da un plugin gratuito meno affidabile o da uno a pagamento. Le app condividono API e formato dei dati; un guscio Capacitor resta possibile in futuro riusando il servizio GPS Kotlin.
- Mappe: si tengono Esri World Imagery e OpenTopoMap con attribuzione (da rivalutare prima di aprire a molti utenti).
- Dati dopo la gara: su Neon nome, tempi, statistiche e consenso restano 3 giorni, legati solo all'id del partecipante nella gara (mai a IP o dispositivo); l'IP compare solo come hash con sale giornaliero nel contatore anti-abuso (2 giorni) e nei log di Vercel.

## Fuori dalla versione attuale
Cronometraggio ufficiale, smartwatch, frequenza cardiaca, storico GPS permanente, SOS, classifiche, social.
