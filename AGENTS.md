# AGENTS.md — swipeNgo (Android app)

Practical notes for agents working in this repo. `README.md` (= `PROJECT_OVERVIEW.md`) has the full overview; this file covers what's actually needed to work productively here.

## What this is

Kotlin Android app (Jetpack Compose Material3 theme + XML layouts/ViewBinding). Location-based event discovery: map with place markers, Tinder-style swipe feed, event creation/participation, auth. Backend is the **sngWorker** Cloudflare Worker (separate repo: `github.com/esgesges/sngWorker`, local clone at `/home/hermes/sngWorker`), deployed at `https://sngworker.3mrys00.workers.dev/`.

## Build & run

- `./gradlew assembleDebug` / `installDebug` / `test` / `connectedAndroidTest`
- JDK managed via Foojay toolchain resolver; compile SDK 37, min SDK 24, Java 11, Kotlin 2.2.10, Gradle 9.4.1 (Kotlin DSL, version catalog in `gradle/libs.versions.toml` — change versions there, not in build files)
- Configuration cache is enabled in `gradle.properties`
- No emulator/SDK guaranteed on this machine — verify a build actually runs before claiming success.

## Architecture notes (current state, not aspirational)

- **Activity-based, no ViewModel/DI/Hilt.** All logic lives in Activities. State = SharedPreferences (`app_cache`) session. Manual singleton `RetrofitClient.instance`.
- Files are in `app/src/main/java/com/swipengo/` (flat package, not subfolders). Note inconsistent naming: `swipeActivity.kt`, `addActivity.kt` lowercase, others PascalCase — keep existing convention rather than "fixing" it unless asked.
- UI: Compose only for the theme (`ui/theme/`); screens are XML layouts + ViewBinding. MaterialDate/Time pickers from `com.google.android.material`.
- Swipe feed uses `com.yuyakaido:cardstackview` with pagination via `pos` in `RecommendedRequest`; auto-loads next batch when < 7 cards remain.
- Navigation between activities uses custom anims in `res/anim/`.

## API contract gotchas (read before touching PlaceApiService.kt or the worker)

- Request/response naming is **inconsistent and intentional** — it mirrors the backend's fields:
  - `LoginRequest` uses `nome`/`password`; `SignupRequest` (`User`) uses `name`/`surname`/`password`/`email`. Do not "unify" them; the worker expects each as-is.
  - `participants` data class has `Id`/`userId`/`eventId` with `@SerializedName("Id")` — capital I on Id.
  - `/getrecommended` returns a wrapper `{"places": [...]}` (`RecommendedListWrapper`), while `/events` returns a bare array.
- Base URL is hardcoded in `RetrofitClient`; backend URL changes mean editing that file.
- Google Maps API key: hardcoded in `AndroidManifest.xml` (`com.google.android.geo.API_KEY`) and in `MainActivity`/`addActivity` for Places init. If you rotate/restrict the key, all three places must change.
- Known debt (do not silently refactor, but don't add to it either): plaintext password cached in SharedPreferences, no error/loading states, mixed XML+Compose paradigms.

## Profile pictures (added 2026-12-18)

- Flow: pick image (Photo Picker) → `ProfileActivity.compressImage()` subsampled decode + JPEG q80 (max 1024px) → multipart `POST /uploadprofilepic` (`userId` text part + `photo` file part) → worker stores in R2 key `users/<userId>` and writes the key to `User.profile_pic` (D1 `placesdb`).
- Display: Coil (`io.coil-kt:coil` 2.7.0, added to version catalog) loads `GET /profilepic/<userId>` from the worker into `pfpImage` (ImageView inside `pfpContainer` FrameLayout in `activity_profile.xml`). The black rounded `profile_pic` drawable remains as the container background = placeholder when no picture is set (404 → Coil shows nothing, background stays).
- After successful upload the app reloads with a `?t=<timestamp>` cache-buster (worker sends `Cache-Control: max-age=3600`).
- Worker enforces: multipart form, `image/*` content type, ≤ 2 MB. Keep both sides in sync if limits change.
- D1 schema note: table is `User` (`Id, nome, cognome, email, password, profile_pic`) in database `placesdb` (binding `DB`). There is no separate "barbone" table or view in the live DB — verified via `sqlite_master` 2026-12-18.

## Workflow

- Repo is private; push via `origin` (auth is already wired in the remote/credential setup — don't print or modify it).
- Both repos (app + worker) change together for API changes: keep `PlaceApiService.kt` models in sync with worker routes, and update `README.md`/`PROJECT_OVERVIEW.md` + this file when flows change.
- New Telegram-notification behavior for events lives in the worker, not here.
- Docs mirror: `PROJECT_OVERVIEW.md` and `README.md` are identical copies; also mirrored to `/home/hermes/projects/docs/swipengo/`.