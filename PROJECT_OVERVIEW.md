# swipeNgo - Android App Overview

## Project Summary
**swipeNgo** is a Kotlin-based Android application built with **Jetpack Compose** and **Material3** design. It's a location-based social/event discovery app that lets users:
- Discover nearby places/events on a map
- Swipe through recommended places (Tinder-style card stack)
- Create and save new places/events
- Join events created by other users
- User authentication (login/signup)

---

## Tech Stack

### Core
- **Language**: Kotlin 2.2.10
- **Build**: Gradle 9.4.1 (Kotlin DSL)
- **Min SDK**: 24 (Android 7.0)
- **Target SDK**: 35
- **Compile SDK**: 37
- **Java Version**: 11

### Architecture
- **Pattern**: Activity-based (no MVVM/ViewModel, no Hilt/Dagger)
- **State**: SharedPreferences for local session/user data
- **Networking**: Retrofit 3.0.0 + Gson converter
- **Dependency Injection**: Manual singleton (`RetrofitClient.instance`)

### UI Framework
- **Primary**: Jetpack Compose (Material3) with dynamic theming (Android 12+)
- **Legacy**: XML layouts + ViewBinding for Activities (Map, Swipe, Auth screens)
- **Animations**: Custom fade/slide transitions between activities

### Key Libraries
| Library | Version | Purpose |
|---------|---------|---------|
| `androidx.compose.material3` | 2026.02.01 (BOM) | Modern Material3 Compose UI |
| `com.google.android.gms:play-services-maps` | 18.2.0 | Google Maps integration |
| `com.google.android.gms:play-services-location` | 21.3.0 | Fused location provider |
| `com.google.android.libraries.places:places` | 5.3.0 | Place autocomplete, photos, details |
| `com.yuyakaido:cardstackview` | 2.3.4 | Tinder-style swipe card stack |
| `com.github.Dimezis:BlurView` | 2.0.5 | Blur background effects |
| `com.squareup.retrofit2:retrofit` | 3.0.0 | REST API client |
| `com.google.android.material:material` | 1.14.0 | Material Components (Date/Time pickers, BottomSheets) |

---

## Project Structure

```
swipeNgo/
├── app/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/swipengo/
│   │   │   │   ├── MainActivity.kt           # Map screen + event discovery
│   │   │   │   ├── swipeActivity.kt          # Tinder-style card swipe
│   │   │   │   ├── LoginActivity.kt          # User login
│   │   │   │   ├── SignupActivity.kt         # User registration
│   │   │   │   ├── ProfileActivity.kt        # User profile + logout
│   │   │   │   ├── addActivity.kt            # Create new place/event
│   │   │   │   ├── PlaceApiService.kt        # Retrofit API + data models
│   │   │   │   └── ui/theme/
│   │   │   │       ├── Theme.kt              # Material3 theme (dynamic colors)
│   │   │   │       ├── Color.kt              # Custom color palette
│   │   │   │       └── Type.kt               # Typography
│   │   │   ├── res/
│   │   │   │   ├── layout/                   # XML layouts for 6 activities
│   │   │   │   ├── drawable/                 # Vector drawables, backgrounds
│   │   │   │   ├── anim/                     # Fade/slide animations
│   │   │   │   ├── values/                   # strings, colors, themes
│   │   │   │   └── xml/                      # Backup/data extraction rules
│   │   │   └── AndroidManifest.xml
│   │   ├── test/                             # Unit tests
│   │   └── androidTest/                      # Instrumented tests
│   └── build.gradle.kts
├── gradle/
│   └── libs.versions.toml                    # Version catalog
├── build.gradle.kts                          # Root build (plugins only)
├── settings.gradle.kts                       # Project config + repositories
├── gradle.properties                         # JVM args, config cache
└── gradlew / gradlew.bat
```

---

## Activities & Navigation Flow

```
┌─────────────┐
│ LoginActivity │◄──────────────────┐
└──────┬──────┘                   │
       │ success                  │
       ▼                          │
┌─────────────┐                  │
│ MainActivity │ (Map - Home)     │
└──────┬──────┘                  │
       │                         │
  ┌────┴────┬────┬────┐          │
  ▼         ▼    ▼    ▼          │
Add   Swipe  Profile Logout──────┘
```

| Activity | Purpose | Key Features |
|----------|---------|--------------|
| **LoginActivity** | Auth entry point | Username/password → SharedPreferences session |
| **SignupActivity** | New user registration | Name, surname, email, password → auto-login after |
| **MainActivity** | Map + events hub | Google Maps, POI markers, place details bottom sheet, join events |
| **swipeActivity** | Discovery feed | CardStackView, location-based recommendations, infinite scroll |
| **addActivity** | Create event/place | Places autocomplete, date/time pickers, save to backend |
| **ProfileActivity** | User profile | Display cached user data, logout |

**Navigation**: All transitions use custom fade animations (`R.anim.fade_in/out`)

---

## API Integration (`PlaceApiService.kt`)

**Base URL**: `https://sngworker.3mrys00.workers.dev/`

### Endpoints
| Method | Endpoint | Request | Response |
|--------|----------|---------|----------|
| GET | `/events` | — | `List<PlaceResponse>` |
| POST | `/addevent` | `PlaceRequest` | `Void` |
| POST | `/placeexists` | `ExistsRequest` | `ExistsResponse` |
| POST | `/getrecommended` | `RecommendedRequest` | `RecommendedListWrapper` |
| POST | `/signup` | `User` | `response` |
| POST | `/login` | `LoginRequest` | `LoginResponse` |
| POST | `/participate` | `participants` | `response` |
| POST | `/getuserinfo` | `UserInfoRequest` | `UserInfoResponse` |

### Key Data Models
- **PlaceResponse**: `name`, `lat`, `lon`, `id`, `distance`
- **event**: `id`, `name`, `desc`, `date`, `time`, `lat`, `lon`, `participants`
- **LoginResponse**: `nome`, `cognome`, `email`, `password`, `userId`
- **ExistsResponse**: `exists`, `userId`, `event`, `participants`

---

## Key Features Implementation

### 1. Map & Place Discovery (MainActivity)
- Google Maps with custom markers (`R.drawable.circle` at 32dp)
- POI click detection → checks backend if place has event
- BottomSheetDialog for:
  - **Existing event**: Shows details, participants, photos, "Join" button
  - **New place**: "Create Event" button → opens addActivity
- Google Places API for place photos (max 8, 600x600)
- FusedLocationProvider for user location + camera centering

### 2. Swipe Discovery (swipeActivity)
- `CardStackView` (yuyakaido) with `CardStackLayoutManager`
- Location-based recommendations via `/getrecommended` (paginated by `pos`)
- Auto-loads next batch when < 7 cards remaining
- Swipe callbacks: `onCardSwiped` triggers pagination

### 3. Place Creation (addActivity)
- Google Places Autocomplete (3+ chars triggers search)
- Place selection → fetches details (lat/lng/name)
- MaterialDatePicker + MaterialTimePicker for event date/time
- Saves via `/addevent` with current user's ID

### 4. Authentication
- **Login**: `/login` → caches `userId`, `name`, `surname`, `email`, `password`, `isLogged=true`
- **Signup**: `/signup` → auto-login → caches same fields
- **Session**: SharedPreferences (`app_cache`) - survives app restart
- **Logout**: Clears all cached fields, sets `isLogged=false`

### 5. Event Participation
- From place details bottom sheet: "Join" button
- Sends `/participate` with `userId` + `eventId`
- Shows success/error toast

---

## Configuration Files

### `gradle/libs.versions.toml` (Version Catalog)
Centralizes all dependency versions - single source of truth for:
- AGP, Kotlin, Compose BOM
- Google Play Services, Places, Maps
- Third-party: CardStackView, BlurView, Retrofit

### `settings.gradle.kts`
- Plugin management: Google, Maven Central, JitPack
- Foojay toolchain resolver for JDK management
- Repository mode: `FAIL_ON_PROJECT_REPOS` (security)

### `gradle.properties`
- JVM args: `-Xmx2048m -Dfile.encoding=UTF-8`
- Configuration cache: **enabled** (`org.gradle.configuration-cache=true`)
- Kotlin code style: `official`

---

## Manifest Permissions & Config

```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />
<uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />

<meta-data android:name="com.google.android.geo.API_KEY" android:value="AIza..." />
<meta-data android:name="com.google.android.gms.version" android:value="@integer/google_play_services_version" />
```

- Google Maps API key embedded in manifest (also used in code for Places init)
- All activities except MainActivity: `android:exported="false"`

---

## UI Theming (Compose)

**Theme.kt** - `SwipeNgoTheme` composable:
- Dynamic colors on Android 12+ (`dynamicDarkColorScheme` / `dynamicLightColorScheme`)
- Fallback custom schemes: Purple primary, PurpleGrey secondary, Pink tertiary
- Material3 typography (`Typography` from Type.kt)

**Colors** (Color.kt):
- Purple40/80, PurpleGrey40/80, Pink40/80 - semantic naming for light/dark

---

## Known Issues / Technical Debt

1. **No ViewModel/LiveData** - All logic in Activities, hard to test
2. **Password stored in plaintext** in SharedPreferences (security risk)
3. **API key hardcoded** in multiple places (MainActivity, addActivity, Manifest)
4. **No offline support** - All network calls block UI with toasts
5. **Mixed UI paradigms** - Compose theme but XML layouts for all screens
6. **Singleton RetrofitClient** - No interceptors, no auth header management
7. **Error handling** - Generic toasts, no retry logic, no loading states in swipe
8. **Location permission** - Only requests FINE, no rationale UI

---

## Build & Run

```bash
# Debug build
./gradlew assembleDebug

# Install on connected device
./gradlew installDebug

# Run tests
./gradlew test
./gradlew connectedAndroidTest
```

**Requirements**: Android SDK 37, JDK 11+ (managed by Foojay toolchain)

---

## Backend Expectations

The app expects a Cloudflare Worker (or compatible) at `https://sngworker.3mrys00.workers.dev/` with the endpoints defined in `PlaceApiService.kt`. The data models suggest a relational backend with:
- Users table (nome, cognome, email, password, userId)
- Events/Places table (name, lat, lon, desc, date, time, userId)
- Participants join table (userId, eventId)

---

*Generated from repository inspection on 2025-11-28*