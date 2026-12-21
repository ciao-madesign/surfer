# Cambio di dominio (da `surfer-eta.vercel.app` al dominio definitivo)

Da fare **in un solo passaggio**, quando il dominio è comprato (probabilmente `orme.it`). Il server e le pagine del sito non hanno l'indirizzo scritto dentro: usano quello da cui vengono aperte. L'indirizzo compare solo nei file qui sotto.

## 1. Su Vercel e sul registrar (a carico del responsabile)
1. Comprare il dominio (ed eventuali domini di riserva, es. `orme.live`, `orme.run`).
2. Vercel → progetto → Settings → Domains: aggiungere il dominio, seguire le istruzioni DNS, attendere il certificato.
3. Tenere `surfer-eta.vercel.app` attivo: i link già condivisi devono continuare a funzionare (vedi punto 4).

## 2. File da cambiare (sostituire `surfer-eta.vercel.app` con il nuovo dominio)

| File | Cosa contiene | Occorrenze |
|---|---|---|
| `public/index.html` | canonical, `og:url`, `og:image`, dati strutturati | 5 |
| `public/privacy.html` | canonical, `og:url`, `og:image` | 4 |
| `public/condizioni.html` | canonical, `og:url`, `og:image` | 4 |
| `public/sitemap.xml` | indirizzi delle pagine | 3 |
| `public/robots.txt` | indirizzo della sitemap | 1 |
| `android/app/src/main/java/it/orme/live/Config.kt` | `HOST`: indirizzo a cui l'app manda le posizioni | 1 |
| `android/app/src/main/AndroidManifest.xml` | link `/track` e `/live` che si aprono nell'app | 2 |
| `android/README.md` | nota sul dominio | 1 |
| `docs/android-distribuzione.md` | indirizzo di esempio | 1 |
| `README.md` | indirizzo di produzione | 1 |
| `ROADMAP.md` | note sul dominio da decidere | 3 |

Comando per ritrovarli: `grep -rn "surfer-eta.vercel.app" --exclude-dir=.git .`

## 3. File da aggiungere
- `public/.well-known/assetlinks.json`: serve perché Android apra davvero i link `/track` e `/live` nell'app. Richiede l'impronta SHA-256 della chiave di firma (keystore), quindi si fa dopo la chiave.

## 4. Vecchio indirizzo che rimanda al nuovo
- Regola in `vercel.json`: se la richiesta arriva su `surfer-eta.vercel.app`, rimando permanente (308) allo stesso percorso sul nuovo dominio. Il token nel frammento (`#…`) viene conservato dal browser.
- Le chiamate delle app già installate (`/api/device/...`) **non** vanno rimandate: un POST rimandato può perdere i dati. Restano servite su entrambi gli indirizzi finché le app vecchie esistono.

## 5. Dopo il cambio
- Nuovo APK (e nuova versione sullo store) con il dominio aggiornato.
- Controllare l'anteprima social (immagine e titolo) e la sitemap in Google Search Console.
- Aggiornare le configurazioni delle app di terzi (Overland, Traccar Client) nelle guide: gli indirizzi si mostrano già da soli in base al dominio della pagina.
