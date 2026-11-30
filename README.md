# Presque Vu (Tip-of-the-Tongue Memory Palace)

**Presque Vu** (French for *"almost seen"*, describing the universal *tip-of-the-tongue* phenomenon) is an Android application built in **Kotlin** using **Jetpack Compose**, **Material 3**, **MVVM Architecture**, and **Room Local Persistence**.

The application functions as a personal mental palace designed to store, organize, retrieve, and actively practice two critical classes of memory nodes—now persisted locally in SQLite via Room and structured into spatial **Memory Palace Rooms** with **Mastery Sealing Trials** and **Persistent Recall Analytics**:
1. **Vital Constants:** High-stakes personal facts we ought to know by heart without relying on internet access or physical cards: emergency contacts, building intercom codes, anniversary dates, and national identity numbers (IIN).
2. **Wordsmith Lexicon:** Expressive literary phrases, vivid descriptions, and sci-fi idioms across English (EN), Russian (RU), and Kazakh (KZ) to conquer writer's block and build active writing vocabulary.

---

## 📌 Quick Navigation for Evaluators

This repository encompasses all four project milestones. Evaluators may review each phase directly:

- **[👉 Jump to Phase 4: Task 4 — REST API Integration (Retrofit + Coroutines)](#-phase-4-task-4--rest-api-integration-with-retrofit--coroutines)** (DummyJSON Quotes REST API, Kotlin DTOs & Domain Models, `QuotesRepository`, ViewModel `Loading`/`Success`/`Error` StateFlow, `DiscoverScreen` `LazyColumn`, Pagination, Shuffle & One-Tap Save to Room Lexicon)
- **[👉 Jump to Phase 3: Task 3 — MVVM, Room Local Storage & Memory Palaces](#-phase-3-task-3--mvvm-room-local-storage--memory-palaces)** (Room Entities/DAOs/Repository, List & Detail Navigation, Validated Create/Edit Forms, Delete Confirmation Dialogs + Undo, Spatial Memory Palaces Workflow, Persistent Recall Progress & History)
- **[👉 Jump to Phase 2: Midterm Project Architecture & Features](#-phase-2-midterm-project-upgrade)** (Multi-screen Navigation, 15s Coroutines Timed Recall, Progressive Obfuscation, Wordsmith Sentence Practice, Reactive StateFlow)
- **[👉 Jump to Phase 1: Foundation & Core Concepts](#-phase-1-foundation-assignment)** (Original single-screen prototype, Data Model, Ephemeral vs. Persistent State Separation, Spoilers & Add Dialog)
- **[👉 Jump to Running Instructions & Tests](#-running-instructions--verification)**

---

## 🌐 Phase 4: Task 4 — REST API Integration with Retrofit & Coroutines

Task 4 connects Presque Vu to a live public REST API (**[DummyJSON Quotes API](https://dummyjson.com/quotes)**) using **Retrofit 2**, **Gson**, **OkHttp**, and **Kotlin Coroutines**, integrated strictly through the **Repository -> ViewModel -> Compose UI** architecture.

### 1. Network-to-UI Architecture

```
DiscoverScreen (State-Hoisted Compose UI — LazyColumn with stable keys)
        │   ▲
        │   │  StateFlow<PresqueVuUiState> -> DiscoverQuotesUiState (Loading | Success | Error)
        ▼   │
PresqueVuViewModel (viewModelScope coroutines: load, paginate, shuffle, save to Room Lexicon)
        │   ▲
        │   │  suspend fun fetchQuotesPage / fetchRandomQuotes -> Result<...>
        ▼   │
QuotesRepository (Interface) ──▶ NetworkQuotesRepository (Production: Dispatchers.IO + error mapping)
                             └─▶ FakeQuotesRepository (Unit Tests & Compose Previews)
        │
        ▼
RetrofitClient (OkHttpClient + HttpLoggingInterceptor + GsonConverterFactory)
        │
        ▼
QuotesApiService (Retrofit @GET("quotes") & @GET("quotes/random/{count}"))
        │
        ▼
https://dummyjson.com/quotes  ──▶ QuotesPageDto / QuoteDto ──▶ RemoteQuotesPage / RemoteQuote
```

### 2. Task 4 Requirements Checklist

| Requirement | Implementation in Presque Vu |
| :--- | :--- |
| **Connect to REST API with Retrofit** | `QuotesApiService` (`@GET("quotes")`, `@GET("quotes/random/{count}")`) configured in `RetrofitClient` with `OkHttpClient`, `HttpLoggingInterceptor`, and `GsonConverterFactory`, plus `INTERNET` / `ACCESS_NETWORK_STATE` permissions in `AndroidManifest.xml`. |
| **Kotlin Data Classes for API Response** | `QuotesPageDto` and `QuoteDto` (with `@SerializedName` annotations) in `data/remote/QuoteDtos.kt`, mapped cleanly via `.toDomain()` to domain models `RemoteQuotesPage` and `RemoteQuote`. |
| **Kotlin Coroutines for Async Requests** | `suspend` Retrofit functions executed on `Dispatchers.IO` inside `NetworkQuotesRepository` and orchestrated in `PresqueVuViewModel.viewModelScope` with structured cancellation. |
| **Loading, Success & Error States** | Modeled explicitly via `sealed interface DiscoverQuotesUiState` (`Loading`, `Success`, `Error`) and rendered in `DiscoverScreen` with a loading indicator, a retryable diagnostic error card (`UnknownHostException`, timeout, HTTP status), and a searchable quote feed. |
| **LazyColumn Display** | `DiscoverScreen` displays received quotes inside a `LazyColumn` with stable item keys (`key = { it.id }`), catalog/random filters, pagination (`Load More Quotes`), and one-tap **Save to Lexicon** persistence into Room. |
| **Repository & ViewModel Integration** | `DiscoverScreen` never touches Retrofit directly; `EngramApplication` injects `NetworkQuotesRepository` into `PresqueVuViewModel` via `ViewModelProvider.Factory`. |

---

## 🏛️ Phase 3: Task 3 — MVVM, Room Local Storage & Memory Palaces

Task 3 upgrades Presque Vu into a full offline-first **MVVM + Room** Android application with complete CRUD workflows, list-to-detail navigation, validated forms, confirmation dialogs with Undo restore, and a multi-step **Memory Palaces & Recall Progress** feature backed by relational Room tables.

### 1. MVVM & Room Local Persistence Architecture

```
Compose UI Screens (State Hoisted, collectAsStateWithLifecycle())
        │   ▲
        │   │  StateFlow<PresqueVuUiState> (combined Room Flows + UI filters)
        ▼   │
PresqueVuViewModel (ViewModel + viewModelScope + Undo snapshots + Snackbar feedback)
        │   ▲
        │   │  Flow<List<...>> & suspend CRUD methods
        ▼   │
EngramRepository (Interface) ──▶ RoomEngramRepository (Production)
                              └─▶ InMemoryEngramRepository (Unit Tests / Previews)
        │
        ▼
EngramDatabase (Room SQLite: "engram_palace.db")
 ├── MemoryNodeDao    ──▶ ConstantEntity ("constants"), LexiconEntity ("lexicon_items")
 ├── PalaceDao        ──▶ PalaceRoomEntity ("palace_rooms"),
 │                        PalaceNodeLinkEntity ("palace_node_links" FK CASCADE)
 └── RecallSessionDao ──▶ RecallSessionEntity ("recall_sessions")
```

- **5 Room `@Entity` Tables & Relational Schema:**
  - `ConstantEntity` & `LexiconEntity` (with pure-Kotlin length-prefixed `@TypeConverter` for `practiceHistory: List<String>`).
  - `PalaceRoomEntity` storing user-defined spatial rooms, target mastery goals, and passed trial counts.
  - `PalaceNodeLinkEntity` junction table with composite primary key `(roomId, nodeId, nodeType)` and `@ForeignKey(..., onDelete = ForeignKey.CASCADE)` linking Constants and Lexicon phrases to Palace Rooms with custom spatial locus cue notes.
  - `RecallSessionEntity` storing every completed Active Recall drill and Palace Mastery Trial with score, accuracy, sentences written, and duration.
- **Reactive Room `Flow` Updates:** Every mutation (create, edit, mastery bump, sentence log, room assignment, trial completion, delete, or undo) writes to Room and automatically propagates across all screens via `Flow` -> `StateFlow` -> `collectAsStateWithLifecycle()` without manual refresh.
- **One-Time First-Launch Seeding:** Initial sample data is seeded only once via a persisted `SharedPreferences` flag inside a Room transaction, ensuring user edits and deletions strictly persist across application restarts.

### 2. Complete CRUD, List/Detail Navigation, Validation & Confirmation

| Requirement | Implementation in Presque Vu |
| :--- | :--- |
| **List & Detail Screens** | Tapping any card in `ConstantsVaultScreen`, `LexiconScreen`, or `PalacesScreen` navigates via Navigation Compose to `ConstantDetailScreen`, `LexiconDetailScreen`, or `PalaceDetailScreen`. |
| **Stable Item Keys** | All `LazyColumn` collections (`ConstantsVaultScreen`, `LexiconScreen`, `PalacesScreen`, `PalaceDetailScreen`, `ProgressHistoryScreen`) declare explicit stable `key = { ... }` selectors. |
| **Validated Create & Edit Forms** | `AddMemoryDialog` (both Create & Edit for Constants and Lexicon) and `PalaceRoomFormDialog` validate required fields, minimum/maximum character lengths, and inline `isError` + `supportingText` messages while preserving drafts across rotation via `rememberSaveable`. |
| **Delete Confirmation + Undo** | Deleting any Constant, Lexicon item, Palace Room, or Recall Session triggers a Material 3 `DeleteConfirmationDialog` (`AlertDialog`), followed by a `SnackbarHost` confirmation with a working one-tap **Undo** restore action. |
| **Empty States & Clear Feedback** | Dedicated empty states guide the user across Vault, Lexicon, Palaces, Palace Detail, and Recall History screens, alongside instant `SnackbarHost` action confirmations. |

### 3. Additional Feature: Spatial Memory Palaces & Persistent Recall Progress

Presque Vu implements the **Method of Loci** through user-defined **Memory Palace Rooms** integrated with **Persistent Recall Session Analytics**:

1. **User-Defined Palace Rooms & Relational Assignments (`PalacesScreen` & `PalaceDetailScreen`):**
   - Users create custom spatial rooms (name, locus description, emblem icon, target mastery goal `3/5`–`5/5`).
   - Users link any combination of **Vital Constants** and **Wordsmith Lexicon** items into one or more rooms (either from `PalaceDetailScreen`'s multi-select node picker or from a node's Detail screen) and attach custom **Spatial Locus Anchor Notes** (e.g., *"Glowing keypad above the coat stand"*).
2. **4-Stage Mastery Sealing Workflow with Status Transitions & Conditions:**
   - **Stage 1 — `Unfurnished` (`EMPTY`):** Room has 0 linked nodes; drills remain locked until at least 1 node is assigned.
   - **Stage 2 — `In Training` (`LEARNING`):** Room has linked nodes, with some below Mastery `3/5`; users launch room-scoped **Palace Room Drills** to build retention.
   - **Stage 3 — `Trial Ready` (`READY_FOR_TRIAL`):** Condition satisfied when every linked node reaches Mastery `>= 3/5`; prompts the user to take a **15s Timed Palace Mastery Trial**.
   - **Stage 4 — `Mastered` (`MASTERED`):** Condition satisfied when the user passes a Timed Mastery Trial with **`>= 80%` accuracy** and reaches the room's target average mastery — persistently sealing the room in Room storage (`passedTrialCount`, `lastTrialPassedAt`).
3. **Persistent Recall Progress & Session History (`ProgressHistoryScreen`):**
   - Every completed drill (Global Untimed, 15s Timed Challenge, Palace Room Drill, or Palace Mastery Trial) automatically inserts a `RecallSessionEntity` into Room.
   - Displays live aggregate statistics (**Total Drills**, **Average Accuracy %**, **Best Score %**, **Total Sentences Written**), a **Mastery Level 0–5 Distribution** bar breakdown, and a chronological session history list with individual delete and clear-history confirmation dialogs.

### 📸 Phase 3 Additional Feature Screenshots

<p align="center">
  <img src="screenshots/06_memory_palaces_screen.png" width="30%" alt="Memory Palaces Rooms & Workflow Badges" />
  &nbsp;&nbsp;&nbsp;&nbsp;
  <img src="screenshots/07_palace_detail_workflow.png" width="30%" alt="Palace Room Detail, Mastery Sealing Workflow & Spatial Anchors" />
  &nbsp;&nbsp;&nbsp;&nbsp;
  <img src="screenshots/08_recall_progress_history.png" width="30%" alt="Persistent Recall Progress Statistics & Session History" />
</p>

1. **`06_memory_palaces_screen.png` — Memory Palaces Hub:** Shows user-defined spatial rooms with relational Constant/Lexicon counts, live workflow status badges (`In Training`, `Trial Ready`, `Mastered`), mastery progress bars, and the Recall Log overview banner.
2. **`07_palace_detail_workflow.png` — Palace Room Detail & Mastery Sealing Workflow:** Shows the 4-stage Mastery Sealing Workflow stepper, room-scoped `Mastery Trial` and `Drill Room` actions, node assignment controls, and linked memory nodes with editable spatial locus cues.
3. **`08_recall_progress_history.png` — Recall Progress & Session History:** Shows persistent Room analytics (total drills, average accuracy, best score, sentences written), the Mastery Level 0–5 distribution chart, and the chronological completed drill history log.

---

## 🚀 Phase 2: Midterm Project Upgrade

The midterm project upgraded Presque Vu into a multi-screen architecture using **Jetpack Compose Navigation**, **Kotlin Coroutines**, and **Reactive StateFlow** (`collectAsStateWithLifecycle`). All Phase 2 features remain fully functional in Phase 3:

### 1. Navigation Architecture (9 Functional Screens)
Built with a `Scaffold` combining a Material 3 `NavigationBar` (4 Bottom Tabs), `SnackbarHost`, and a `NavHost`:

| Screen | Route | Purpose & Key Components |
| :--- | :--- | :--- |
| **`DashboardScreen`** | `"dashboard"` | **Home hub:** Displays the "Daily Sync" retention summary card, "Phrase of the Day" spotlight card with shuffle toggle, quick-jump cards (Vault, Wordsmith, Memory Palaces, Recall History), and drill CTA buttons. |
| **`ConstantsVaultScreen`** | `"constants_vault"` | **Vital Vault Tab:** Categorized vault of phone numbers, addresses, dates, and IDs with live search, filter chips, masked spoiler cards, edit/delete actions, and FAB. |
| **`LexiconScreen`** | `"lexicon"` | **Wordsmith Tab:** Multilingual quote & sci-fi expression bank with language/tag filter chips (`#Sci-Fi`, `#Atmosphere`, `EN`, `RU`, `KZ`), practice history, edit/delete actions, and FAB. |
| **`PalacesScreen`** | `"palaces"` | **Memory Palaces Tab:** Spatial rooms list with workflow status badges, mastery progress bars, Recall Log banner, and room creation FAB. |
| **`ConstantDetailScreen`** | `"constant_detail/{constantId}"` | **Constant Detail:** Full value reveal, mnemonic cue, Quick Recall Check, Palace Room memberships picker, Edit, and Delete confirmation. |
| **`LexiconDetailScreen`** | `"lexicon_detail/{lexiconId}"` | **Lexicon Detail:** Full quote, context, source attribution, Palace Room memberships, validated inline sentence composer, full practice log, Edit, and Delete confirmation. |
| **`PalaceDetailScreen`** | `"palace_detail/{roomId}"` | **Palace Detail:** 4-stage Mastery Sealing Workflow, Room Drill & Mastery Trial launch, multi-select Node Assignment dialog, and editable Spatial Locus Cues. |
| **`ProgressHistoryScreen`** | `"progress_history"` | **Progress & History:** Aggregate accuracy stats, Mastery 0–5 distribution chart, and persistent Recall Session log with confirmation delete. |
| **`ChallengeScreen`** | `"challenge/{isTimedMode}?roomId={roomId}"` | **Recall & Practice Arena:** Hosts 15s timed challenges, untimed drills, and Palace Mastery Trials, logging every finished session to Room. |

### 2. Core Phase 2 Features (Preserved & Persisted in Room)
- **⚡ 15s Timed Recall & Progressive Obfuscation:** Coroutine countdown (`LaunchedEffect` + `delay(100L)`) with smooth color shift (`>8s` -> `4s–8s` -> `<4s`) and progressive masking (`+7 (701) 555-____`), grading answers and persisting updated mastery in Room.
- **✍️ Wordsmith Sentence Practice:** Prompts users to compose an original sentence using each phrase and persists sentences into Room's `lexicon_items` table while incrementing mastery.

### 📸 Phase 2 Core Interface Screenshots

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

---

## 🏛️ Project Architecture & File Structure

```
com.example.engram/
├── EngramApplication.kt                 # Application singleton providing Room DB, RoomEngramRepository & NetworkQuotesRepository
├── MainActivity.kt                      # Edge-to-edge ComponentActivity creating PresqueVuViewModel via Factory
├── data/
│   ├── local/
│   │   ├── EngramConverters.kt          # Pure-Kotlin length-prefixed Room TypeConverters
│   │   ├── EngramDatabase.kt            # RoomDatabase (5 entities, version 1)
│   │   ├── EngramEntities.kt            # ConstantEntity, LexiconEntity, PalaceRoomEntity,
│   │   │                                # PalaceNodeLinkEntity (FK CASCADE), RecallSessionEntity + mappers
│   │   ├── InitialSeedData.kt           # First-launch seed dataset for nodes, rooms, links & sessions
│   │   ├── MemoryNodeDao.kt             # Complete CRUD + Flow queries for Constants & Lexicon
│   │   ├── PalaceDao.kt                 # Complete CRUD + Flow queries for Palace Rooms & Node Links
│   │   └── RecallSessionDao.kt          # Flow queries & CRUD for persistent Recall Sessions
│   ├── remote/
│   │   ├── QuoteDtos.kt                 # Retrofit/Gson DTOs (QuotesPageDto, QuoteDto) & domain mappers
│   │   ├── QuotesApiService.kt          # Retrofit REST interface (@GET quotes & quotes/random/{count})
│   │   └── RetrofitClient.kt            # OkHttpClient, logging interceptor & Retrofit Gson builder
│   └── repository/
│       ├── EngramRepository.kt          # Local repository interface & RoomEngramRepository implementation
│       ├── InMemoryEngramRepository.kt  # In-memory implementation for unit tests & Compose previews
│       └── QuotesRepository.kt          # Remote QuotesRepository, NetworkQuotesRepository & FakeQuotesRepository
├── model/
│   ├── MemoryNode.kt                    # MemoryNode interface, ConstantCategory, ConstantItem, LexiconItem
│   ├── PalaceModels.kt                  # PalaceRoom, PalaceNodeLink, PalaceRoomSummary, PalaceStatus,
│   │                                    # RecallMode, RecallSessionRecord
│   └── RemoteQuote.kt                   # RemoteQuote & RemoteQuotesPage domain models
├── navigation/
│   └── PresqueVuDestinations.kt         # Screen sealed class (10 routes) & 5 Bottom Navigation tabs
├── viewmodel/
│   ├── PresqueVuUiState.kt              # Immutable reactive UI state, DiscoverQuotesUiState (Loading/Success/Error)
│   └── PresqueVuViewModel.kt            # Combines Room Flows + Retrofit API coroutines into StateFlow, Undo & CRUD
├── ui/
│   ├── PresqueVuApp.kt                  # Root Scaffold, SnackbarHost (Undo), NavigationBar, 10-route NavHost
│   ├── PresqueVuScreen.kt               # Compatibility entrypoint delegating to PresqueVuApp
│   ├── screens/
│   │   ├── DashboardScreen.kt           # Home: Daily Sync, Spotlight, Quick Jumps, Recall CTAs
│   │   ├── ConstantsVaultScreen.kt      # Vault List (LazyColumn with stable keys + Delete confirmation)
│   │   ├── ConstantDetailScreen.kt      # Constant Detail: reveal, quick recall check, rooms, edit/delete
│   │   ├── LexiconScreen.kt             # Lexicon List (LazyColumn with stable keys + Delete confirmation)
│   │   ├── LexiconDetailScreen.kt       # Lexicon Detail: quote, inline sentence composer, rooms, edit/delete
│   │   ├── PalacesScreen.kt             # Additional Feature: Memory Palaces list & analytics overview
│   │   ├── PalaceDetailScreen.kt        # Additional Feature: 4-stage workflow, node assignment, locus cues
│   │   ├── DiscoverScreen.kt            # Task 4: Retrofit REST API Quotes feed (Loading/Error/Success LazyColumn)
│   │   ├── ProgressHistoryScreen.kt     # Additional Feature: persistent stats, mastery chart & drill history
│   │   └── ChallengeScreen.kt           # 15s Coroutine timer, obfuscation, sentence practice & room trials
│   ├── components/
│   │   ├── AddMemoryDialog.kt           # Validated Create & Edit modal form for Constants & Lexicon
│   │   ├── PalaceRoomFormDialog.kt      # Validated Create & Edit modal form for Palace Rooms
│   │   ├── DeleteConfirmationDialog.kt  # Reusable Material 3 deletion confirmation AlertDialog
│   │   ├── ConstantItemCard.kt          # Clickable spoiler card with peek, edit, delete & mastery dots
│   │   ├── LexiconItemCard.kt           # Clickable quote card with context, practice history, edit & delete
│   │   ├── SearchHeader.kt              # Reusable search field & scrollable FilterChip bar
│   │   ├── MasteryIndicator.kt          # 5 animated dots reflecting mastery level (0..5)
│   │   └── MemoryStatsBanner.kt         # Memory retention banner and progress indicator
│   └── theme/
│       ├── Color.kt                     # Twilight indigo, memory amber & semantic category accents
│       ├── Theme.kt                     # Material 3 dynamic and custom Dark/Light color schemes
│       └── Type.kt                      # Material 3 Typography scale
```

---

## 🧱 Phase 1: Foundation Assignment

*The original foundational milestone establishing the domain models, custom composables, and state lifecycle distinctions:*

- **Ephemeral UI state (`remember`):** Spoiler peek toggle (`isRevealed`) and card expansion (`isExpanded`) intentionally reset upon rotation to enforce active recall.
- **Configuration-resilient drafts (`rememberSaveable`):** Form drafts in `AddMemoryDialog` and `PalaceRoomFormDialog`, active quiz indices, and confirmation dialog state survive screen rotation seamlessly.
- **Persistent MVVM + Room state (`ViewModel` + `StateFlow` + `EngramDatabase`):** All memory nodes, practice history sentences, Memory Palace Rooms, spatial node assignments, and Recall Session logs persist across navigation, configuration changes, and full app restarts.

---

## 🛠️ Running Instructions & Verification

### Requirements
- Android Studio Ladybug / Meerkat / Narwhal or newer
- JDK 17 or 21
- Android SDK 35/37 (`minSdk 24`)

### Terminal Commands
```powershell
# Compile debug sources (runs KSP for Room DAOs & compiles all Compose screens)
.\gradlew compileDebugSources

# Run unit tests (verifies ViewModel CRUD, Undo, Palace workflow transitions, and TypeConverters)
.\gradlew testDebugUnitTest

# Assemble debug APK
.\gradlew assembleDebug
```

### Running in Android Studio
1. Open the project root directory (`Engram`) in Android Studio.
2. Allow Gradle sync to complete.
3. Select an Android Emulator or physical device running Android 7.0 (API 24) or higher.
4. Click **Run 'app'** (`Shift + F10`).
