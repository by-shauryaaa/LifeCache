<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" width="112" alt="LifeCache app icon" />

  <h1>LifeCache: Personal Experience Reconstruction</h1>

  <p>
    An offline-first Android app that rebuilds what happened in your day from the traces on your phone,
    and always shows what is evidence and what is a guess.
  </p>

  <p>
    <img src="https://img.shields.io/badge/Android-min%20SDK%2029-3DDC84?logo=android&logoColor=white" alt="Android min SDK 29" />
    <img src="https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.0.21" />
    <img src="https://img.shields.io/badge/Jetpack%20Compose-BOM%202025.10.01-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose BOM 2025.10.01" />
    <a href="https://github.com/by-shauryaaa/LifeCache/releases/latest">
      <img src="https://img.shields.io/badge/Release-v1.0-0A7564" alt="Release v1.0" />
    </a>
  </p>

  <p><strong>SNH-AD-05 submission, App Development track</strong></p>
</div>

---

**[Download the latest APK](https://github.com/by-shauryaaa/LifeCache/releases/latest)** (Android 10 or newer · Zero `INTERNET` permission · Everything stays on your phone)

## The Problem

Your photos, screenshots, voice recordings, calendar slots, location fixes, and app sessions each hold one piece of your day—but they sit in separate silos. Answering a simple question like *"What happened during my college presentation last Thursday?"* means opening five different apps and stitching timestamps together by hand.

**LifeCache** automatically joins those traces into a single, explainable **experience graph**. For every event and every claim, you can tap **Why?** to inspect the exact sensor evidence behind it, see how confident the app is, and settle places where sources disagree.

## Try It in 60 Seconds

1. Install the APK from [Releases](https://github.com/by-shauryaaa/LifeCache/releases/latest) (Android may prompt you to allow installs from your browser or file manager).
2. Open the app — it starts in **Demo mode** with eight synthetic days ending today, so no permissions are needed to explore.
3. Tap the **Ask** tab and try *"What happened during my college presentation last Thursday?"*
4. Open the presentation event, tap an evidence card or guess to inspect **Why?**, and resolve a flagged conflict to watch the day rebuild live.
5. To run on your own phone data, open **Settings** (gear button on Home), switch off **Demo mode**, grant the sources you want, and tap **Sync now**.

## What It Does

| Requirement (`SNH-AD-05`) | How LifeCache Implements It |
|---|---|
| **Multimodal ingestion** | Reads photos (with EXIF location), screenshots, voice recording metadata, calendar events, app usage sessions, and live GPS/network location stays. Every source can be toggled individually. |
| **Temporal alignment** | Normalizes timestamps and spans onto a unified daily timeline (`dayKey`), preserving clock precision per source. |
| **Event clustering** | Two-pass clustering turns stay-point place visits and calendar slots into event anchors, attaching overlapping media and app sessions. |
| **Evidence confidence** | Computes multi-source agreement using a capped Noisy-OR formula weighted by each modality's reliability. |
| **Missing-event inference** | 11 deterministic rules infer higher-level context (e.g., *likely attended*, *likely presenting*, *likely paid for a ride/errand*, *morning alarms*, *joined online*). |
| **Contradiction handling** | 4 conflict rules flag ghost events, venue mismatches, impossible travel overlaps, and clock skews. Users choose which source is right and the day rebuilds immediately. |
| **Timeline & Q&A reconstruction** | Renders each day as a winding **Trail** or **Simple** list, a swipeable **Days** month photo-stamp calendar, natural-language **Ask** answers, and a **Home Screen Widget**. |

## How It Works

```mermaid
flowchart LR
    S["Photos, screenshots, recordings,<br/>calendar, app usage, location"] --> O["Observations<br/>(Room + FTS4)"]
    O --> C["Align & cluster<br/>(visits + calendar slots)"]
    C --> R["Score confidence,<br/>11 inferences, 4 conflict rules"]
    R --> G["Typed Experience Graph"]
    G --> U["Home, Days, Ask,<br/>Why? & Sky Widget"]
    U -- "User resolves conflict" --> R
```

- **Evidence or Guess?** Direct observations and derived inferences are stored in separate Room tables and visually separated across the entire UI: **evidence** is solid emerald, **inferences** are dashed amber, and **conflicts** are red.
- **Deterministic Rules, Not Hallucinations.** We tested a small on-device language model and found it unreliable on mid-range hardware. LifeCache's pure-Kotlin engine uses named, testable rules instead—so every conclusion cites exact observation IDs and identical inputs always produce the identical graph.
- **Noisy-OR Confidence.** Independent corroborating sources reinforce each other while capping repeat signals from the same modality:

```text
per source type:  r = min(0.95, 1 − (1 − reliability) × 0.9^(min(n, 5) − 1))
combined:         confidence = 1 − Π(1 − r)   (reduced when unresolved conflicts exist)
```

## App Surfaces

- **Home & Dynamic Sky**: A time-of-day drawn sky (morning, afternoon, evening, night) showing your live tracked place or latest recorded moment, answerable prompt chips, recent moments, unresolved conflicts, and earlier day stamps.
- **Floating Pill Navigation**: Minimal 3-tab floating navigation bar (**Home**, **Days**, **Ask**).
- **Days Calendar**: Vertical-pager month sheets with a perforated photo-stamp collage and per-day activity indicators.
- **Timeline (Trail & Simple)**: Swipe horizontally between days; switch between the visual **Trail** map and a compact **Simple** list.
- **Ask**: Offline natural-language parser (`DateParser` + Room FTS4 + `TemplateNarrator`) answering queries like *"last Thursday"* or *"When did I buy a ticket?"* with cited timelines.
- **Settings**: Data & sync controls, **System / Light / Dark** app theme selector, per-source permission toggles, live location tracker & local place naming, and widget privacy lock.
- **Home Screen Widget**: Responsive `2×2`, `4×2`, and `4×4` Sky widget built with `RemoteViews` and an optional **Hide widget details** privacy lock.

<p align="center">
  <img src="app/src/main/res/drawable-nodpi/widget_preview.png" width="320" alt="LifeCache Sky home screen widget preview" />
</p>

## Privacy & Security

- **No `INTERNET` permission.** Both `INTERNET` and `ACCESS_NETWORK_STATE` are explicitly stripped from the merged manifest via `tools:node="remove"` in [AndroidManifest.xml](app/src/main/AndroidManifest.xml). Verify directly on any built APK:
  ```bash
  aapt2 dump permissions app/build/outputs/apk/debug/app-debug.apk
  ```
- **No cloud backup.** `android:allowBackup="false"` and `android:fullBackupContent="false"` ensure personal data is never synced to Google Drive.
- **No Geocoder or Play Services Location.** Place names use a local `KnownPlace` table labeled by you; location tracking uses Android's `LocationManager` directly.
- **Clean dataset isolation.** `DEMO` and `REAL` records are partitioned across every table, index, search index, and saved conflict resolution.

## Performance

Only days touched by new or resolved observations are rebuilt (`dirty` day tracking), keeping sync cost constant regardless of history length. On a Realme P3x (Android 16), **18 real days** rebuilt in **919 ms** (~**51 ms/day**).

## Architecture & Tech Stack

| Package (`app/src/main/java/com/lifecache/app`) | Responsibility |
|---|---|
| `ingest` | MediaStore (photos/screenshots/audio), CalendarContract, UsageStatsManager, LocationManager foreground service, stay-point compression, watermark `SyncOrchestrator` |
| `engine` | Pure-Kotlin deterministic pipeline (zero `android.*` imports): alignment, clustering, Noisy-OR scoring, 11 inference rules, 4 contradiction rules |
| `query` | Offline date/keyword `DateParser`, `QueryEngine`, and citation-backed `TemplateNarrator` |
| `data` | Room 2.6.1 SQLite database (10 entities + FTS4), repositories, `GraphRebuilder`, `AppSettings` |
| `ui`, `designsystem` | Jetpack Compose screens, Manrope typography, Material Symbols Rounded SVG paths, light/dark tokens |
| `widget` | `AppWidgetProvider` + Canvas-rendered Sky `RemoteViews` |

## Build & Test

Requires **JDK 17+** (JDK 21 recommended for Gradle 8.13) and **Android SDK API 36**.

```bash
git clone https://github.com/by-shauryaaa/LifeCache.git
cd LifeCache
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

On Windows, use `gradlew.bat`. All **91 unit tests** run on the JVM and cover the reconstruction engine, everyday inference rules, stay points, natural-language query parsing, demo seed integrity, and widget state resolution.

## Known Limits

- Location history is recorded only when you turn live tracking on.
- Media ingestion reads capture timestamps, file names, and photo EXIF coordinates—it does not run OCR or transcribe audio contents.
- OEM battery savers may pause background widget refreshes until the app is next opened.

## License

Released under the [MIT License](LICENSE). Bundled Manrope font is licensed under the SIL Open Font License, and icon paths are adapted from Google Material Symbols (Apache 2.0).

Built by **Shaurya Mani Tripathi** (with AI coding assistance logged in [docs/PROGRESS.md](docs/PROGRESS.md)).
