# swipeNgo – app Android

App social per scoprire chi esce vicino a te, unirsi agli eventi o proporne di propri.
Backend: [sngWorker](https://github.com/esgesges/sngWorker) (Cloudflare Worker, D1, R2, Durable Objects).

## Configurazione

Le chiavi stanno in `local.properties`, che **non** va committato:

```properties
MAPS_API_KEY=...            # Google Maps + Places API (New)
GOOGLE_WEB_CLIENT_ID=...    # facoltativo: client OAuth "Web"; vuoto = pulsante Google nascosto
```

`GOOGLE_WEB_CLIENT_ID` deve coincidere con `GOOGLE_CLIENT_ID` in `wrangler.jsonc` del Worker. In Google Cloud
serve anche un client OAuth "Android" con package `com.swipengo` e lo SHA-1 del certificato di firma.

## Comandi

```bash
./gradlew assembleDebug        # APK in app/build/outputs/apk/debug
./gradlew testDebugUnitTest
./gradlew installDebug -PAPI_URL=http://10.0.2.2:8787/   # emulatore + Worker locale (npm run dev)
```

## Struttura (`app/src/main/java/com/swipengo`)

| File | Contenuto |
|---|---|
| `MainActivity.kt` | Unica Activity: navigazione e barra in basso |
| `data/Api.kt` | Modelli, endpoint, gestione errori (`apiCall`) |
| `data/Session.kt` | Utente e token di sessione |
| `data/Location.kt`, `GooglePlaces.kt`, `Contacts.kt` | Posizione e geocoding, luoghi e foto Google, contatti |
| `ui/Common.kt` | Componenti e testi condivisi, `rememberLoad`, `Actions` |
| `ui/*Screen(s).kt` | Schermate: accesso, mappa, swipe, evento, creazione, chat, profilo, amici, impostazioni |

UI interamente in Jetpack Compose (Material 3), tema chiaro e scuro.

## Regole da ricordare

- I nomi dei campi in `data/Api.kt` rispecchiano `src/worker.js`: vanno cambiati insieme.
- Le date viaggiano in millisecondi UTC e si formattano solo nell'app.
- Il server decide che cosa è visibile (15 km, età, blocchi): l'app non replica quei filtri.
- La rubrica non lascia il telefono: si inviano solo gli SHA-256 delle email.
- Gli inviti portano alla pagina release di GitHub (`RELEASES_URL` in `ui/Common.kt`) con il codice da inserire all'iscrizione.
