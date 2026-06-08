# Omniverse Tracker — Core Systems & Technical Documentation

Welcome to the official developer and system documentation for **Omniverse Tracker**. This guide covers the architectural design, security schemes, background execution flows, UI composition, and data migration strategies of this modern Android application.

---

## 1. Executive Vision
**Omniverse Tracker** is an elite, gamified, high-performance Android application built with **Kotlin** and **Jetpack Compose**. It is engineered to track episodic, incremental, or progressive media streams—such as **Web Novels**, **Anime**, **TV Shows**, **Books**, **Video Games**, and **Software Development Projects**—with automated release estimations, dynamic cosmic countdowns, live AI text analysis, and immersive character-voiced notification agents.

The system is designed with a **Deep Slate Neon Theme**, using high contrast, geometric indicators, and smooth state-driven animations to deliver a premium user experience.

---

## 2. Architectural Blueprint
The software follows modern Google-recommended Android Architecture principles, combining **MVVM (Model-View-ViewModel)**, **Clean Architecture (Separation of concerns)**, the **Repository Pattern**, and structured **Unary Unidirectional Data Flows (UDF)**.

```
       ┌─────────────────────────────────────────────────────────┐
       │                     TRACKER SCREEN                      │
       │                   (Jetpack Compose UI)                  │
       └─────────────────────────┬───────────────────────────────┘
                                 │
                                 ▼ (Exposes Flow State, Triggers Actions)
       ┌─────────────────────────────────────────────────────────┐
       │                    TRACKER VIEWMODEL                    │
       │           (Manages StateFlows & Scope Jobs)             │
       └─────────────────────────┬───────────────────────────────┘
                                 │
                                 ▼ (Coordinates DB & Networking)
       ┌─────────────────────────────────────────────────────────┐
       │                 TRACKED ITEM REPOSITORY                 │
       │           (Singleton Source of Synchronous Data)        │
       └─────────────────────────┬─────────────────┬─────────────┘
                                 │                 │
                ┌────────────────┘                 └──────────────┐
                ▼                                                 ▼
┌───────────────────────────────┐                 ┌───────────────────────────────┐
│         ROOM DATABASE         │                 │         GEMINI CLIENT         │
│  (SQLite Local Persistence)   │                 │      (Retrofit API Calls)     │
└───────────────────────────────┘                 └───────────────────────────────┘
```

### Architectural Highlights
- **Reactive State Flow**: Component state variables represent read-only flows inside the UI (`TrackerScreen.kt`), collected with `collectAsStateWithLifecycle()` to maintain edge-state freshness and context safety.
- **Dependency Injection**: Streamlined constructors are injected via the main entry point to ensure loose coupling without excessive boilerplate.
- **Centralized Repositories**: Data orchestration between the network boundary (`TrackPredictor`) and the persistent Room DB cache (`AppDatabase`) is bound cleanly inside `TrackedItemRepository.kt`.

---

## 3. Core Database Schema & Migrations (Room DB)
Omniverse Tracker employs a localized SQLite data layer managed through **Room Database**. The schema consists of two primary tables:

### A. SQLite Table Schemas

#### 1. `tracked_items` (Table Name: `tracked_items`)
Stores the configuration, current progress, next release target, metadata payloads, status information, and a synopsis for each tracked item.
- `id` (TEXT, Primary Key, UUID-generated)
- `title` (TEXT, Not Null)
- `category` (TEXT, Not Null - *NOVEL, ANIME, SHOW, BOOK, GAME, DEV_PROJECT*)
- `currentMilestone` (INTEGER, Not Null - Current progress chapter/page/commit)
- `targetMilestone` (INTEGER, Nullable - Target boundary or absolute max)
- `releaseTimestamp` (INTEGER, Nullable - Millis epoch of predicted next release)
- `releaseIntervalMinutes` (INTEGER, Not Null - Refresh frequency code)
- `metadataJson` (TEXT, Not Null - Flexible JSON store representing platform, studio, etc.)
- `isPinned` (INTEGER, Not Null - Flag indexing status)
- `status` (TEXT, Not Null - *ONGOING, AIRING, COMPLETED, HIATUS*)
- `synopsis` (TEXT, Not Null - Informational description)
- `lastUpdated` (INTEGER, Not Null - Epoch update timestamp)

#### 2. `user_profile` (Table Name: `user_profile`)
Singleton state storing global configuration variables, active user statistics, and text drafts.
- `id` (INTEGER, Primary Key, Singleton row fixed at `1`)
- `totalExp` (INTEGER, Not Null)
- `userTitle` (TEXT, Not Null - Gamified tier identifier)
- `scratchpadText` (TEXT, Not Null - Encoded or raw concept drafting buffer)
- `isLightMode` (INTEGER, Not Null - Default `0`/False)

---

### B. Safe Auto-Migrations & Version Integration
Schema integrity is protected during updates using declarative Room **AutoMigrations**. The application was built progressively from **v1 to v3**:

```kotlin
@Database(
    entities = [TrackedItem::class, UserProfile::class],
    version = 3,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3)
    ],
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() { ... }
```

- **Migration 1 ➔ 2**: Introduced the `user_profile` table to support EXP gamification, system configurations, and note scratchpads.
- **Migration 2 ➔ 3**: Added the `isLightMode` field to `user_profile`. To ensure backward compatibility without throwing `IllegalStateException`, the field is configured globally in `UserProfile.kt` with a defined default column value constraints:
  ```kotlin
  @ColumnInfo(defaultValue = "0") 
  val isLightMode: Boolean = false
  ```
- **Schema Export Validation**: The build system is configured to output compiled schemas to `${projectDir}/schemas` during runtime compiles using Kotlin Symbol Processing (`ksp`), protecting database configurations against schema mismatch bugs.

---

## 4. Platform AI Integration (Gemini Core REST Client)
Omniverse Tracker utilizes Google’s advanced reasoning models via structured HTTP REST endpoints to ensure ultra-low latency and consistent schemas without heavy SDK wrappers.

### Services under `GeminiService.kt`
- **Low-Latency Client**: Designed with a robust `OkHttpClient` wrapper possessing a default timeout of 45 seconds to gracefully handle network issues.
- **Model Engine**: Uses `gemini-3.5-flash` to process structured, high-entropy requests.
- **Dynamic Schema Enforcement**: Leverages structured generation configurations (`generationConfig`) to define strict structural fields in the response. By passing a specific `responseSchema` representing expected JSON properties, we force the AI to return raw JSON matching:
  - `estimatedLatestChapterOrEpisode` (STRING)
  - `releaseIntervalMinutes` (INTEGER)
  - `predictedNextReleaseTimeIso` (STRING - ISO 8601 UTC)
  - `status` (STRING)
  - `synopsis` (STRING)
- **Fallback Simulators**: If the Gemini API key is missing or invalid (e.g. configured to typical placeholders), the client routes requests to a local rule-based scraper simulator matching popular titles (like *"Shadow Slave"*, *"Lord of the Mysteries"*, *"Solo Leveling"*, or *"Re:Zero"*), returning accurate metadata scenarios safely without crashing.

---

## 5. Background Tracking Cycles & Lifecycle Security

To maintain background countdown tracking while keeping the application fully compliant with UI-rendering constraints, the system implements a strict background-to-foreground coordination pattern.

### A. WorkManager Background Sync (`TrackingWorker`)
`TrackingWorker` is an offline-aware implementation extending `CoroutineWorker` which:
1. Regularly crawls active `NOVEL` and `ANIME` instances inside `AppDatabase`.
2. Employs `TrackPredictor` to pull the latest online metadata updates.
3. Detects if new chapters or episodes have been published (e.g., if predicted milestone indices exceed local milestones).
4. Dispatches character-voiced local system alerts via the `NotificationHelper`.
5. Updates the global `UserProfile` total experience points if a user catches up on updates.

### B. Lifecycle Protection Rules (Anti-`DeadObjectException`)
When WorkManager executes or the application state undergoes dynamic changes in the background, updating active references to a finished or stopped activity can dispatch callbacks to dead Window objects. This raises critical `DeadObjectException` exceptions in Android (associated with `WindowManager` thread pools trying to touch dead windows).

Omniverse Tracker resolves this risk through two concurrent patterns:

```
                  ┌──────────────────────────────────────────────┐
                  │                 MAIN ACTIVITY                │
                  └──────────────────────┬───────────────────────┘
                                         │
                         ┌───────────────┴───────────────┐
                         ▼ (Registers Lifecycle Hooks)   ▼ (Sets up Window Content)
       ┌───────────────────────────────────┐    ┌───────────────────────────────────┐
       │   ActivityLifecycleCallbacks     │    │        TrackerScreen               │
       ├───────────────────────────────────┤    ├───────────────────────────────────┤
       │ • onActivityStopped()             │    │ • collectAsStateWithLifecycle()   │
       │   ➔ Cancels/Prunes Background Jobs│    │   ➔ Keeps stream active ONLY      │
       │ • onActivityDestroyed()           │    │     during valid UI states        │
       │   ➔ Unregisters callback listener │    │   ➔ Releases hooks when background│
       │   ➔ Unbinds active UI references  │    └───────────────────────────────────┘
       └───────────────────────────────────┘
```

#### 1. Lifecycle Observers for Worker Processes
The `MainActivity.kt` registers a runtime lifecycle listener callback to handle background tasks when the Window leaves the focus state:
```kotlin
application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
  override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
  override fun onActivityStarted(activity: Activity) {}
  override fun onActivityResumed(activity: Activity) {}
  override fun onActivityPaused(activity: Activity) {}
  override fun onActivityStopped(activity: Activity) {
    if (activity === this@MainActivity) {
      // Unbind background observers/WorkManager connections immediately
      TrackingWorkerManager.cleanup(activity)
    }
  }
  override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
  override fun onActivityDestroyed(activity: Activity) {
    if (activity === this@MainActivity) {
      application.unregisterActivityLifecycleCallbacks(this)
      // Final memory scrub of resources
      TrackingWorkerManager.cleanup(activity)
    }
  }
})
```
By doing this, `TrackingWorkerManager.cleanup(activity)` immediately cancels active WorkManager queues and prunes reference maps when the UI closes.

#### 2. Lifecycle-Aware State Collectors
Inside `TrackerScreen.kt`, state values are monitored exclusively via lifecycle-aware state collectors:
```kotlin
val items by viewModel.trackedItems.collectAsStateWithLifecycle()
val filter by viewModel.selectedFilter.collectAsStateWithLifecycle()
val tickerTime by viewModel.timeTicker.collectAsStateWithLifecycle()
```
`collectAsStateWithLifecycle()` cancels flow collection on the background worker thread whenever the activity state drops below `STARTED` (e.g. during `onStop`), preventing the emission of updates to underlying Jetpack Compose views that are no longer supported by a valid live Window.

---

## 6. Functional Core Systems

### A. Dashboard & Celestial Metrics
The **Dashboard Tab** acts as the command center for monitoring tracking metrics:
- **Comprehensive Filtering**: Segment tracked streams instantly using Material 3 chips (`ALL`, `NOVEL`, `ANIME`, `SHOW`, `BOOK`, `GAME`, `DEV_PROJECT`).
- **Dynamic Pinning**: Elevate critical priorities to the top of the interface.
- **Celestial Metric Conversion Tools**: Convert simple minutes/hours countdowns into cosmic variables:
  - **Light Travel Meters**: Displays the precise distance (in meters) that light would travel in the exact time remaining before the projected episode or chapter drop ($D = \Delta t \times c$).
  - **Cosmic Expansion Factor**: Displays the fractional expansion scale of the physical universe during the remaining countdown period using Hubble’s Constant ($H_0 \approx 2.2 \times 10^{-18}$ s⁻¹).

### B. Scratchpad Tab (AI Philosophical Engine)
A dedicated digital notepad built to log reading notes, synopsis details, and development sprint records:
- **Markdown Text Editor**: Complete support for rich layout organization.
- **Gemini Analyze Concept**: Tapping **Analyze Concept** invokes the Gemini generative system to run a deep, logical breakdown on whatever note text is typed inside, expanding obscure concepts or analyzing complex plots.
- **Secure Storage Check**: Protects text formatting variables in local memory.

### C. Voice Room Tab (Custom Character Archetypes)
Simulates real-world character alert updates. Users can test and listen to alerts rewritten by Gemini to reflect distinctive personalities:
- 🛡️ **STOIC Archetype**: Highly disciplined, brief, calm warnings reminding the user to maintain rigorous cognitive focus.
- 👑 **ARROGANT Archetype**: Condescending, narcissistic, mocking the user's mortal delays, treating metadata alerts as an exclusive favor.
- 🌀 **CHAOTIC Archetype**: Energetic, eccentric, unpredictable, incorporating explosive sound effects and warnings that the physical universe is about to collapse if updates are left unread.

### D. Security Architecture (Biometric Privacy Shutter)
A robust data shutter protecting sensitive projects:
- **Private Segment Lock**: Certain workspace files (like `DEV_PROJECT` and `BOOK`) can trigger Secure Mode.
- **Biometric Authenticator Shutter**: Activating Secure Mode immediately redacts sensitive synopses, note texts, and title metadata under a lock, replacing them with a custom-styled, interactive passcode and biometric authorization shutter. Valid authentications safely retract the privacy curtain.

---

## 7. Build and Compilation Matrix

- **Minimum SDK (minSdk)**: `26` (Android O)
- **Target SDK (targetSdk)**: `34` (Android 14)
- **Primary Toolchain**: Android Gradle Plugin (AGP) using Gradle Kotlin DSL (`build.gradle.kts`).
- **Compiler Helpers**: KSP (Kotlin Symbol Processing) to compile database annotations with Room.
