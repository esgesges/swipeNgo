# AGENTS.md – swipeNgo (Android)

Leggi prima `README.md`. In più:

- Una sola Activity, tutto Compose. Il caricamento dati passa da `rememberLoad`, le azioni da `rememberActions`: gestiscono errori e doppi tocchi.
- Ogni chiamata di rete usa `apiCall { ... }`, che trasforma gli errori in `Failure` con un messaggio già pronto in italiano.
- App e Worker cambiano insieme. Prima si pubblica il Worker, poi l'app.
- Mai chiavi o token nel codice: repository pubblico.
- `README.md` e `PROJECT_OVERVIEW.md` sono copie identiche.
