# Presque Vu — Tip-of-the-Tongue Memory Palace (End-Term Project)

**Presque Vu** (French for *"almost seen"*, describing the universal *tip-of-the-tongue* phenomenon) is an offline-first, cloud-synchronized Android application built with **Kotlin**, **Jetpack Compose**, **Material 3**, **MVVM + Repository Architecture**, **Room SQLite (v2 with explicit migration)**, **Retrofit + OkHttp**, **WorkManager**, **Android Notifications**, and a companion **Python 3 + SQLite REST Backend**.

---

## 1. Application Purpose & Description

Modern memory outsourcing makes people forget both critical personal facts when offline and expressive vocabulary right when writing. **Presque Vu** solves this by functioning as a structured personal **Memory Palace** combining two memory domains inside spatial rooms:

1. **Vital Constants Vault:** High-stakes personal facts everyone should recall without internet access—emergency contacts, building intercom codes, birthdays, and national identity numbers (IIN)—trained via progressive obfuscation and 15-second active recall drills.
2. **Wordsmith Lexicon:** Expressive literary phrases, vivid imagery, and idioms across **English (`EN`)**, **Russian (`RU`)**, and **Kazakh (`KZ`)**, reinforced by original sentence composition and curated remote quote discovery.
3. **Spatial Memory Palaces & Cloud Sync:** Organizes memory nodes into Method-of-Loci rooms with custom spatial anchor cues, a 4-stage Mastery Sealing Workflow, persistent recall analytics, JWT-authenticated user accounts, cloud snapshot backup/restore, and automated background reminders.

---

## 2. Implemented Features

### Core Memory Palace & Active Recall Features
- **Dashboard (`DashboardScreen`):** Displays the *Daily Sync* retention metrics card, interactive *Phrase of the Day* spotlight with shuffle, role/sync profile pill (`Guest` vs. authenticated user initials + sync indicator), quick-jump navigation cards, and instant drill launchers.
- **Vital Constants Vault (`ConstantsVaultScreen` & `ConstantDetailScreen`):** Full Room-backed CRUD, live search, category `FilterChip` filtering, masked spoiler reveal cards, quick recall verification, Palace Room membership picker, validated Create/Edit dialog, and delete confirmation with one-tap **Undo**.
- **Wordsmith Lexicon (`LexiconScreen` & `LexiconDetailScreen`):** Full Room-backed CRUD across `EN`/`RU`/`KZ` and semantic tags (`#Sci-Fi`, `#Atmosphere`, `#Idiom`), inline original sentence composer with persistent practice history, Palace Room links, and delete confirmation + **Undo**.
- **Active Recall & 15s Timed Challenge (`ChallengeScreen`):** Coroutine-powered 15-second countdown with dynamic color shift and progressive value obfuscation (`+7 (701) 555-____`), Wordsmith sentence practice, and automatic persistent session logging into Room.
- **Memory Palaces & Mastery Sealing Workflow (`PalacesScreen` & `PalaceDetailScreen`):** Relational many-to-many links between Palace Rooms and memory nodes with custom spatial locus cues and 4 workflow stages (`Unfurnished` → `In Training` → `Trial Ready` → `Mastered`).
- **Recall Progress & Session History (`ProgressHistoryScreen`):** Aggregate accuracy metrics, Mastery 0–5 distribution chart, and chronological drill history with individual delete and clear-history confirmation dialogs.

### End-Term Cloud, Auth, Offline Caching, Notifications & Background Tasks
- **Account Registration, Sign-In, Logout & Session Persistence (`AuthScreen`):** Real account creation (`POST /api/auth/register`), sign-in (`POST /api/auth/login`), and token-revoking logout (`POST /api/auth/logout`) backed by our REST API in [`backend/`](backend/). Sessions persist across application restarts via `SharedPrefsSessionStore` (no hardcoded demo credentials).
- **Remote User Profile (`ProfileScreen`):** Retrieves real profile information (`GET /api/profile`) including display name, email, preferred language, bio, registration date, and cloud backup statistics, with inline remote profile editing (`PUT /api/profile`) and `401` session-expiration handling.
- **Role-Based Access Control (Guest vs. Authenticated User):** Clear role separation enforced both in the Android UI (`AuthRequiredDialog` gate) and on the backend (`Authorization: Bearer <JWT>` returning `401 Unauthorized` for unauthenticated calls).
- **Discover Quotes Feed with Room Offline Cache (`DiscoverScreen`):** Connects to the external **[DummyJSON Quotes REST API](https://dummyjson.com/quotes)** via Retrofit + Coroutines, caches retrieved quotes in Room (`cached_quotes` table) for seamless offline reading across restarts, supports staleness-aware auto-refresh, manual refresh, random mix, pagination, and one-tap import into the Wordsmith Lexicon.
- **Two-Way Cloud Memory Palace Sync (`SyncRepository` & `ProfileScreen`):** Tracks offline local Room mutations (`sync_status` table), uploads full palace snapshots (`PUT /api/sync/snapshot`), and restores cloud backups atomically (`GET /api/sync/snapshot` inside a Room transaction).
- **Notifications & WorkManager (`NotificationHelper`, `CloudSyncWorker`, `RecallReminderWorker`):** Two dedicated notification channels, Android 13+ (`POST_NOTIFICATIONS`) runtime permission handling, real event notifications (Mastery Trial & high-accuracy Timed Challenge milestones), and constraint-aware WorkManager background jobs.

---

## 3. Guest vs. Authenticated User Functionality

| Feature / Capability | Guest Role (`UserRole.GUEST`) | Authenticated User (`UserRole.AUTHENTICATED`) |
| :--- | :---: | :---: |
| Dashboard, Daily Sync & Phrase of the Day | Full Access (Offline) | Full Access |
| Vital Constants Vault (Create, Edit, Delete, Undo, Search) | Full Access (Local Room) | Full Access + Sync Tracking |
| Wordsmith Lexicon (CRUD, Multilingual Filters, Practice Sentences) | Full Access (Local Room) | Full Access + Sync Tracking |
| Active Recall Drills & 15s Timed Challenge | Full Access (Offline) | Full Access + Mastery Alerts |
| Discover Quotes REST API + Room Offline Cache + Import to Lexicon | Full Access | Full Access |
| Explore Starter Memory Palaces & Untimed Room Drills | Full Access | Full Access |
| Daily Recall Reminder Notifications (WorkManager) | Full Access | Full Access |
| **Remote User Profile Retrieval & Editing (`GET/PUT /api/profile`)** | Locked (Guest Overview Card) | **Unlocked** |
| **Cloud Backup Upload & Cross-Device Restore (`GET/PUT /api/sync/snapshot`)** | Locked (`AuthRequiredDialog` / HTTP 401) | **Unlocked** |
| **Create & Customize Memory Palace Rooms** | Locked (`AuthRequiredDialog`) | **Unlocked** |
| **Official Timed Palace Mastery Sealing Trials** | Locked (`AuthRequiredDialog`) | **Unlocked** |
| **Periodic Automatic Background Cloud Sync (WorkManager, 6h)** | Locked | **Unlocked** |

---

## 4. Screenshots

### Core Memory Palace & Active Recall Screens
<p align="center">
  <img src="screenshots/01_dashboard_screen.png" width="30%" alt="Dashboard Screen & Daily Sync" />
  &nbsp;&nbsp;&nbsp;&nbsp;
  <img src="screenshots/02_constants_vault_screen.png" width="30%" alt="Constants Vault & Progressive Recall" />
  &nbsp;&nbsp;&nbsp;&nbsp;
  <img src="screenshots/03_wordsmith_lexicon_screen.png" width="30%" alt="Wordsmith Lexicon & Practice History" />
</p>

<p align="center">
  <img src="screenshots/04_challenge_timed_obfuscation.png" width="30%" alt="15s Timed Mode & Progressive Obfuscation" />
  &nbsp;&nbsp;&nbsp;&nbsp;
  <img src="screenshots/05_challenge_sentence_practice.png" width="30%" alt="Wordsmith Original Sentence Practice" />
</p>

### Spatial Memory Palaces & Persistent Recall Analytics
<p align="center">
  <img src="screenshots/06_memory_palaces_screen.png" width="30%" alt="Memory Palaces Rooms & Workflow Badges" />
  &nbsp;&nbsp;&nbsp;&nbsp;
  <img src="screenshots/07_palace_detail_workflow.png" width="30%" alt="Palace Room Detail & 4-Stage Mastery Sealing Workflow" />
  &nbsp;&nbsp;&nbsp;&nbsp;
  <img src="screenshots/08_recall_progress_history.png" width="30%" alt="Persistent Recall Progress Statistics & Session History" />
</p>

### Discover REST API & Room Offline Cache
<p align="center">
  <img src="screenshots/09_discover_quotes_screen.png" width="30%" alt="Discover Live Quotes Feed via Retrofit REST API" />
  &nbsp;&nbsp;&nbsp;&nbsp;
  <img src="screenshots/10_discover_offline_cache.png" width="30%" alt="Discover Offline Mode Serving Room-Cached Quotes in Airplane Mode" />
</p>

### Authentication, Guest Role Protection, Remote Profile & Cloud Sync
<p align="center">
  <img src="screenshots/11_auth_screen.png" width="23%" alt="Create Account & Sign In Screen" />
  &nbsp;&nbsp;
  <img src="screenshots/13_profile_authenticated_sync_filled_form.png" width="23%" alt="Validated Registration Form Before Sign-Up" />
  &nbsp;&nbsp;
  <img src="screenshots/12_role_gate_guest.png" width="23%" alt="Guest Role Protection & Account Required Gate" />
  &nbsp;&nbsp;
  <img src="screenshots/13_profile_authenticated_sync.png" width="23%" alt="Authenticated Remote Profile, Cloud Sync & WorkManager Controls" />
</p>

1. **`01`–`05` (Core App):** Dashboard with Daily Sync & Profile/Role pill, Vital Constants Vault, multilingual Wordsmith Lexicon, 15s Timed Challenge with progressive obfuscation, and original sentence practice.
2. **`06`–`08` (Memory Palaces & Analytics):** Spatial rooms with workflow status badges, Palace Detail with 4-stage Mastery Sealing Workflow & spatial locus cues, and persistent Recall Progress analytics & history.
3. **`09`–`10` (REST API & Offline Cache):** Live DummyJSON Quotes feed via Retrofit + Coroutines, and seamless offline viewing from Room's `cached_quotes` table in Airplane Mode with retry support.
4. **`11`–`13` (Auth, Roles, Profile & Sync):** Sign-Up / Sign-In screen, validated registration form with masked passwords, Guest role protection (`AuthRequiredDialog` / Guest overview), and Authenticated Profile & Cloud Sync screen displaying remotely retrieved user data, live sync status, and WorkManager / Notification controls.

---

## 5. Offline Functionality, Network Integration, Notifications & Background Tasks

### Offline-First Architecture & Room Schema Migration (`v1 → v2`)
- **7 Room Entities in `EngramDatabase` (version 2):** `constants`, `lexicon_items`, `palace_rooms`, `palace_node_links` (`ForeignKey.CASCADE`), `recall_sessions`, `cached_quotes`, and `sync_status`.
- **Non-Destructive Migration (`MIGRATION_1_2`):** Explicitly creates `cached_quotes` and `sync_status` via SQL migration without dropping existing user memory data.
- **Offline Access to Network Data:** Every successful fetch from the DummyJSON Quotes REST API is cached atomically in `cached_quotes`. When visiting `DiscoverScreen`, Room `Flow` hydrates cached quotes immediately; if the device is offline, cached quotes remain readable with an informative offline banner and a **Retry** button.
- **Offline Edits & Sync Queue:** Creating, editing, or deleting Constants, Lexicon items, Palace Rooms, or completing drills works 100% offline in Room and increments `pendingChangesCount` in `sync_status` until synced to the cloud.

### Network Integration (Dual REST APIs via Retrofit + OkHttp + Coroutines)
1. **External Free REST API (`QuotesApiService` → `https://dummyjson.com/`):** `GET /quotes` (paginated) and `GET /quotes/random/{count}` with DTOs (`QuotesPageDto`, `QuoteDto`) mapped cleanly to domain models (`RemoteQuotesPage`, `RemoteQuote`).
2. **Custom REST Backend (`EngramBackendApiService` → `backend/server.py`):** Authenticated via `AuthTokenInterceptor` injecting `Authorization: Bearer <JWT>`, mapping structured JSON errors (`400`, `401`, `403`, `409`, `5xx`, timeouts, `ConnectException`, `UnknownHostException`) into typed `AuthApiException` instances.

### Notifications & Permissions (`NotificationHelper`)
- Declares `POST_NOTIFICATIONS` in `AndroidManifest.xml` and requests runtime permission cleanly on Android 13+ (API 33+) via `ActivityResultContracts.RequestPermission()`.
- Creates two dedicated notification channels at app startup:
  - **`engram_recall_reminders`** (*Recall & Mastery Reminders*) — triggered by `RecallReminderWorker` (reporting actual Room items with `masteryLevel < 3`) and by real app events (passing a Palace Mastery Trial or scoring ≥80% on a Timed Drill).
  - **`engram_cloud_sync`** (*Cloud Sync & Offline Cache*) — triggered by `CloudSyncWorker` upon completing or pausing background cloud sync / quote cache updates.

### WorkManager Background Tasks (`WorkManagerScheduler`)
1. **`CloudSyncWorker`:** Runs periodically every 6 hours (with `NetworkType.CONNECTED` and `requiresBatteryNotLow = true` constraints) and on demand. Refreshes the Room offline quotes cache and synchronizes pending local changes to the backend, using exponential backoff (`Result.retry()` up to 3 attempts) on transient network errors and failing cleanly with a re-auth notification on `401` session expiration.
2. **`RecallReminderWorker`:** Runs periodically every 24 hours (and can be triggered immediately from `ProfileScreen` for verification). Queries Room directly for the exact count of nodes needing active recall (`masteryLevel < 3`) and posts a personalized reminder notification.

---

## 6. Technologies Used & Application Architecture

### Technology Stack
- **Android / UI:** Kotlin 2.2, Jetpack Compose (BOM 2026.02.01), Material 3, Navigation Compose, Edge-to-Edge Activity
- **Architecture & Async:** MVVM, Repository Pattern, `ViewModel`, `StateFlow`, `collectAsStateWithLifecycle()`, Kotlin Coroutines & `Flow`
- **Local Persistence:** Room 2.8.5 (KSP, Entities, Foreign Keys, TypeConverters, explicit `Migration(1, 2)`), `SharedPreferences` (`SessionStore`)
- **Networking:** Retrofit 2.11, Gson Converter, OkHttp 4.12 (`AuthTokenInterceptor`, `HttpLoggingInterceptor`)
- **Background & System:** AndroidX WorkManager 2.10 (`CoroutineWorker`, `Constraints`, `BackoffPolicy`), Android Notification Channels & `NotificationManagerCompat`
- **Backend:** Zero-dependency Python 3 (`ThreadingHTTPServer`, `sqlite3`, salted `hashlib.scrypt` password hashing, HMAC-SHA256 JWT with server-side session revocation)

### Layered MVVM + Repository Architecture
```text
Compose UI (12 Screens — State Hoisted, collectAsStateWithLifecycle())
        │   ▲
        │   │  StateFlow<PresqueVuUiState> & StateFlow<AuthUiState>
        ▼   │
PresqueVuViewModel & AuthViewModel (viewModelScope, Validation, Role Gates, Undo)
        │   ▲
        │   ├──▶ EngramRepository (RoomEngramRepository) ──▶ Room DB v2 (7 Tables, MIGRATION_1_2)
        │   ├──▶ QuotesRepository (CachedNetworkQuotesRepository) ──▶ DummyJSON API + Room Cache
        │   ├──▶ AuthRepository (RemoteAuthRepository) ──▶ EngramBackendApiService + SessionStore
        │   ├──▶ SyncRepository (CloudSyncRepository) ──▶ Room Transaction <-> Backend /api/sync/snapshot
        │   └──▶ BackgroundWorkScheduler (WorkManager) ──▶ CloudSyncWorker & RecallReminderWorker
                                                                      └──▶ NotificationHelper
```

### Package Structure
```text
Engram/
├── backend/
│   ├── server.py                        # Zero-dependency Python 3 + SQLite REST API
│   ├── test_backend.py                  # Automated end-to-end backend API tests
│   └── README.md                        # Backend API reference & configuration
└── app/src/main/java/com/example/engram/
    ├── EngramApplication.kt             # Singleton container, channels & WorkManager startup
    ├── MainActivity.kt                  # Edge-to-edge host wiring PresqueVuViewModel & AuthViewModel
    ├── data/
    │   ├── local/                       # EngramDatabase (v2 + MIGRATION_1_2), Entities, 5 DAOs, SessionManager
    │   ├── remote/                      # QuotesApiService, EngramBackendApiService, DTOs, RetrofitClient
    │   └── repository/                  # EngramRepository, QuotesRepository, AuthRepository, SyncRepository
    ├── model/                           # Domain models (MemoryNode, PalaceModels, RemoteQuote, AuthAndSyncModels)
    ├── navigation/                      # PresqueVuDestinations (12 routes + 5 BottomNav tabs)
    ├── notifications/                   # NotificationHelper (channels, permissions, event & worker alerts)
    ├── worker/                          # CloudSyncWorker, RecallReminderWorker, WorkScheduler
    ├── viewmodel/                       # PresqueVuViewModel, PresqueVuUiState, AuthViewModel, AuthUiState
    └── ui/
        ├── PresqueVuApp.kt              # Root Scaffold, NavHost, SnackbarHost, AuthRequiredDialog gate
        ├── screens/                     # 12 Compose screens (incl. AuthScreen, ProfileScreen, DiscoverScreen)
        ├── components/                  # Reusable Material 3 cards, dialogs, forms, AuthRequiredDialog
        └── theme/                       # Material 3 Color, Typography & Dark/Light Theme
```

---

## 7. Installation & Configuration Instructions

### Prerequisites
- **Android Studio** Ladybug / Meerkat / Narwhal or newer
- **JDK 17 or 21** & **Android SDK** (`minSdk 24`, `targetSdk 37`)
- **Python 3.10+** (standard library only—no third-party packages required for the backend)

### Step 1: Start the REST Backend Server
```bash
cd backend
python server.py
```
- Runs on `http://0.0.0.0:8080` by default (override via `ENGRAM_HOST`, `ENGRAM_PORT`, `ENGRAM_DB_PATH`, `ENGRAM_JWT_SECRET`).
- Automatically initializes a local SQLite database (`backend/engram_backend.db`) and a local JWT signing key (`backend/.engram_secret`, both gitignored).
- **Verify backend tests:**
  ```bash
  python -m unittest discover -s backend -v
  ```

### Step 2: Run the Android Application
1. Open the `Engram` root folder in **Android Studio** and let Gradle sync.
2. Select an Android Emulator or physical Android device (API 24+).
   - **USB-Connected Physical Device or Emulator (recommended):** Run `adb reverse tcp:8080 tcp:8080` so the default `http://127.0.0.1:8080/` URL tunnels directly to your local backend.
   - **Emulator without `adb reverse` / Same Wi-Fi:** Tap the gear icon (`Settings`) on **Sign In** or **Profile** and enter `http://10.0.2.2:8080/` (Emulator) or `http://<YOUR_PC_LAN_IP>:8080/` (Wi-Fi).
3. Click **Run 'app'** (`Shift + F10`).
4. Register your own user account via **Profile → Sign Up** (or continue exploring offline in **Guest Mode**).

### Step 3: Build & Run Automated Verification from Terminal
```powershell
# Run all Android JVM unit tests (ViewModel CRUD, Palace workflow, Retrofit API, Auth, Sync & Offline Cache)
.\gradlew testDebugUnitTest

# Assemble debug APK
.\gradlew assembleDebug
```
