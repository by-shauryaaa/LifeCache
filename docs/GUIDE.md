# LifeCache: Build Guide

> **What this file is:** the reference for how LifeCache should be built. It collects everything planned and decided before the build started, frozen on **Dec 1, 2026** after a final external review.
>
> **This file is static. Do not edit it.** If the build makes a different choice, say so in [`docs/PROGRESS.md`](PROGRESS.md). Where the two disagree, the newer `docs/PROGRESS.md` entry wins.
>
> [`docs/PLAN.md`](PLAN.md) is the locked record of *how* these decisions were reached, including reviewer feedback.

---

## 1. Project at a glance

| | |
|---|---|
| **What** | An Android app that rebuilds past events from scattered personal data on the phone into an experience graph. It always shows what is direct evidence and what is inferred. |
| **Hackathon problem** | SNH-AD-05 "LifeCache: Personal Experience" |
| **Team** | One developer, new to Android, working with AI coding agents |
| **Build window** | Tue Dec 1 to Sat Dec 5, 2026 |
| **Submission** | Sun Dec 6, 2026: live demo + GitHub repo |
| **Demo phone** | Realme P3x, Android 16 |
| **Package** | `com.lifecache.app` |

## 2. The problem

People produce photos, screenshots, voice notes, locations, calendar events, messages, documents and app activity. It is all stored as separate files.

**Challenge:** build an **on-device** system that rebuilds an event from these scattered signals into a time-ordered experience graph.

**Example question:** *"What happened during my college presentation last Thursday?"*

Expected reconstruction:

| Time | Event |
|---|---|
| 09:12 | Arrived at campus |
| 09:40 | Opened presentation |
| 10:03 | Recorded audio |
| 10:21 | Captured photograph |
| 10:45 | Shared document |
| 11:15 | Left venue |

The system **must distinguish direct evidence from AI-generated inference.**

**The prototype must demonstrate:**
1. Multimodal data ingestion
2. Temporal event alignment
3. Event clustering
4. Evidence confidence
5. Missing-event inference
6. Contradiction handling
7. Timeline reconstruction

## 3. Judging criteria and how we score on each

| Criterion | Weight | How LifeCache earns it |
|---|---|---|
| Technical implementation | 25% | A real multi-source ingestion pipeline. A deterministic engine with explainable math. A typed experience graph. On-device LLM with a citation check. Automated tests. |
| Innovation & originality | 20% | Provenance on every claim. Citation-gated on-device AI. Contradictions shown, not hidden, with live recalculation. Privacy that can be proven. |
| Problem solving & impact | 20% | The exact example question answered from the developer's **real** phone data. |
| User experience | 15% | A clear visual split between evidence and inference, a "Why?" drawer, polish from Figma frames. |
| Scalability & feasibility | 10% | Incremental sync with watermarks, dirty-day rebuilds, stay-point compression, offline search, bounded AI context, no backend. |
| Presentation & demo | 10% | A scripted 3-minute demo, a mirrored screen, a seeded backup mode, a recorded backup video. |

## 4. Constraints and environment

- **On-device only.** No cloud APIs, no network calls. The app has **no `INTERNET` permission**.
- **Phone:** Realme P3x, Android 16, budget MediaTek chip.
  - **Gemini Nano is not supported.**
  - Realme UI aggressively kills background work.
- **Dev PC:** Windows 11 on **ARM64 (Snapdragon X Plus)**.
  - The installed Android Studio ("Android Studio2", 2026.2.2) and its bundled JDK 25 are **x64 builds** running under emulation.
  - The only JDK on PATH is Microsoft JDK 25 (ARM64).
- **Toolchain at start:**
  - AGP 8.13.2, Kotlin 2.0.21, Gradle 8.13. compileSdk/targetSdk 36, minSdk 29.
  - Gradle 8.13 cannot run on JDK 25, so the Gradle JDK must be **JDK 21**.
  - The KSP plugin version must match the Kotlin version exactly (e.g. `2.0.21-x.y.z`). If Kotlin is upgraded, KSP is upgraded with it.
- **`targetSdk 36` (Android 16)** forces edge-to-edge drawing, with no opt-out.
- **Developer:** first Android project. Every Android-specific step should be explained when it's done.

## 5. Non-negotiable principles

1. **Evidence and inference are never mixed.** Every item is stored and shown as one or the other.
2. **Every claim is traceable.** Each event, inference and contradiction links back to the observations that produced it.
3. **Reconstruction is deterministic code.** Clustering, scoring, inference and contradiction detection are rules and math, not an LLM.
4. **The app works fully without AI.** The template narrative is the primary answer. The LLM summary is optional and must pass a citation check.
5. **Nothing leaves the phone.** No `INTERNET` permission, no system Geocoder, no Google Play services, no cloud anything.
6. **Real demo data is never lost.** After Thursday Dec 3, the app is **never uninstalled** from the demo phone, and the signing key never changes.
7. **The app builds and runs on the phone at the end of every day.**
8. **The example question works end to end** on both seeded and real data. Protect this over adding breadth.

## 6. Decisions register

| # | Topic | Decision | Reason |
|---|---|---|---|
| 1 | Reconstruction | Deterministic engine; LLM only for the narrative summary | Explainable, testable, can't hallucinate evidence |
| 2 | Primary answer | Template narrative, built in under 100 ms | Instant and always works on a budget phone |
| 3 | LLM | Gemma 3 1B int4 (`.task`, ~550 MB) via MediaPipe `tasks-genai`. CPU vs. GPU decided by benchmark. Optional. | Gemini Nano is not supported on this phone |
| 4 | LLM go/no-go | Smoke test on Day 2 night with hard thresholds (§11) | Find problems early and don't talk ourselves into a slow model |
| 5 | Model delivery | Copied onto the phone over `adb` for development and the demo. An "Import AI model" picker (background copy + progress) is added on Day 5 for judges. | No internet permission; judges without the model still get a full app |
| 6 | Network | No `INTERNET` permission, removed from the merged manifest with `tools:node="remove"` | Privacy that can be checked |
| 7 | Place names | Local `KnownPlace` table + "Name this place". **No Geocoder.** | Geocoder sends coordinates to Google |
| 8 | Location API | Android's own `LocationManager` (GPS provider). **No Play services location.** | No extra dependencies or hidden permissions |
| 9 | Data sources (MVP) | Photos, screenshots, voice notes (MediaStore), calendar, app usage, location tracker | Highest signal for the example scenario |
| 10 | Messages | **Stretch goal** (NotificationListener, then WhatsApp export import) | Not needed for the demo; "shared document" is covered by an inference rule |
| 11 | Documents | **Dropped** | Android 11+ blocks reading other apps' files in Downloads |
| 12 | Location tracking | Manual "Start tracking" foreground service, started **Thursday morning**, compressed into stay points | Android `targetSdk 36` rules + Realme background killing; no overnight runs |
| 13 | Sync | `SyncOrchestrator` on "Sync now" and app resume. WorkManager wrapper added on Day 5. | Keeps WorkManager debugging out of Day 2 |
| 14 | Dependency injection | Wired by hand (`AppContainer`), no Hilt | Less setup for a first-time Android developer |
| 15 | Images | Coil 3 `coil-compose` only, no `coil-network-*` | No networking code added |
| 16 | Search | Room FTS4, always filtered by the active dataset | Offline keyword search; demo mode never shows real data |
| 17 | Seed vs. real data | A `dataset` column (`DEMO` / `REAL`) on every table, including `KnownPlace` and resolutions. A "Demo mode" toggle picks the dataset. | Real Dec 3 data and seeded data never mix |
| 18 | Seed dates | Seeded days are placed relative to today (latest Thursday + the Wednesday before). On every app start, if that Thursday has changed, the DEMO dataset is **re-seeded**. Seed observation IDs come from the JSON, not from timestamps. | "Last Thursday" works in demo mode on any day of the week |
| 19 | Observation IDs | **Deterministic**, never random or auto-increment. Real data: built from `dataset:source:sourceUri:startTime`. Seed data: from the JSON. | Contradiction keys and saved resolutions survive rebuilds and re-syncs |
| 20 | Graph | Typed `Edge` table. Mini-graph in event detail. Full-screen graph is a stretch goal. | The problem asks for an "experience graph" |
| 21 | User resolutions | Separate `ContradictionResolution` table keyed by `dataset` + a deterministic hash | Survives dirty-day rebuilds; demo clicks never touch real data |
| 22 | Signing | One keystore, kept **outside the repo**, signs both debug and release builds. Updates are installed in place (`adb install -r` / Android Studio Run). `isMinifyEnabled = false`. | Switching keys forces an uninstall, which would wipe Thursday's data. R8 could break Room/serialization/MediaPipe. |
| 23 | Data backup | Thursday night: copy the database off the phone to a git-ignored folder on the PC | UsageStats and location history can't be recovered once lost |
| 24 | Design | Plain UI built on tokens + components. Figma frames applied later. | Figma changes stay in one place |
| 25 | Figma timing | Tokens + frames by **end of Day 3**, tokens earlier if ready | Original agreement; reviewers were split |
| 26 | Repo | **Private until submission**, public on Dec 6 if required | Everyone agreed on this |
| 27 | License | MIT for the code. Gemma attribution in the README if Gemma is used. | Standard for a hackathon repo |
| 28 | JDK | Native ARM64 JDK 21 (Microsoft Build of OpenJDK) as the Gradle JDK | Fixes the broken path; native speed |
| 29 | Progress tracking | Every agent and the developer logs what they did in `docs/PROGRESS.md` | Several agents work on this project one after another |

## 7. Architecture

```
On-phone sources ──► Ingestors ──► Observation store ──► Reconstruction engine ──► Experience graph ──► Screens
 Photos/screenshots   one per        Room, with           1 Align                    nodes + typed edges      Home / Ask
 Voice notes          source,        per-source sync      2 Cluster (2-pass)                                  Timeline
 Calendar             incremental    watermarks           3 Score (per-modality)                              Event + mini-graph
 App usage events                                         4 Infer                                             "Why?" drawer
 Location tracker                    KnownPlace table     5 Flag contradictions                               Sources

 Question ─► DateParser (code) + FTS keyword match ─► engine query ─► Template narrative (primary, instant)
                                                                   └► Gemma summary (optional, async) ─► citation check ─► shown or hidden
```

### 7.1 Package layout

```
com.lifecache.app
├── LifeCacheApp.kt            Application class, creates AppContainer
├── di/AppContainer.kt          hand-wired dependencies
├── data/
│   ├── db/                     Room entities, DAOs, LifeCacheDatabase, converters
│   └── repo/                   repositories the UI talks to
├── ingest/                     Ingestor interface, MediaStoreIngestor, CalendarIngestor,
│                               UsageIngestor, location/ (tracker service, stay points),
│                               SeedIngestor, SyncOrchestrator
├── engine/                     PURE KOTLIN, no android.* imports, unit-tested on the JVM:
│                               Aligner, Clusterer, Scorer, InferenceRules,
│                               ContradictionRules, GraphBuilder, Reconstructor
├── query/                      DateParser, QueryEngine, TemplateNarrator
├── ai/                         LlmRunner, CitationChecker, ModelImporter
├── designsystem/               tokens (LcColors, LcType, LcSpacing, LcShapes), theme, components/
└── ui/                         navigation + screens: onboarding, home, timeline, event, why, sources
```

**Rule:** `engine/` and `query/` must stay free of Android imports, so they can be tested quickly on the PC.

### 7.2 Tech stack
- Kotlin, Jetpack Compose, Material 3 (restyled through our own tokens)
- Room + KSP (version matched to Kotlin), Room FTS4
- Navigation Compose, kotlinx.serialization, ExifInterface, Coil 3 (`coil-compose`)
- Android `LocationManager` (no Play services)
- MediaPipe LLM Inference (`tasks-genai`)
- WorkManager (Day 5 only)
- JUnit for engine, query and evaluation tests

## 8. Data model

```kotlin
// Raw evidence
Observation(
  id,                       // DETERMINISTIC: "REAL:PHOTO:<sourceUri>:<startTime>" or the seed JSON id
  dataset,                  // DEMO | REAL
  source,                   // PHOTO, SCREENSHOT, AUDIO, CALENDAR, APP_USAGE, LOCATION (+ MESSAGE if added)
  startTime, endTime?,      // epoch MILLIS, UTC
  dayKey,                   // "YYYY-MM-DD", local date of startTime
  timeUncertaintySec,
  lat?, lng?, accuracyM?, placeId?,
  title, text?,             // e.g. "PowerPoint" (app name, never a file name we can't see)
  appCategory?,             // SLIDES, DOCS, MESSAGING, VIDEO, ... for app usage
  sourceUri,                // link back to the original item
  reliability               // 0..1
)                           // index: (dataset, dayKey), (dataset, startTime)
KnownPlace(id, dataset, label, lat, lng, radiusM)

// Generated by the engine. Rebuilt per dirty day. Index (dataset, dayKey) on each.
Event(id, dataset, dayKey, title, start, end, placeId?, confidence)
Inference(id, dataset, dayKey, kind, start, end, ruleId, explanation, confidence)
Contradiction(id, dataset, dayKey, key, kind, explanation)   // key = hash(kind + sorted observation IDs)
Edge(dataset, dayKey, fromId, toId, type)                     // PK (dataset, fromId, toId, type)
                                                              // type: SUPPORTS, CONTRADICTS, DERIVED_FROM, DURING, FOLLOWED_BY

// User state. Never deleted by rebuilds.
ContradictionResolution(dataset, key, trustedObservationId, resolvedAt)   // PK (dataset, key)
SyncState(source, watermark)

// Search
ObservationFts (FTS4: title, text, place label) joined to Observation by rowid,
always queried with WHERE dataset = :activeDataset
```

**Migrations:**
- Until Thursday Dec 3, the database may use destructive migration, since nothing on the phone is precious yet.
- **From Thursday on, it holds real demo data.** Any schema change must use a real Room migration. Back up the database first (§13).

## 9. Data sources

### 9.1 MVP sources

**Photos & screenshots (MediaStore + EXIF)**
- Permissions: `READ_MEDIA_IMAGES` + `ACCESS_MEDIA_LOCATION`.
- **Detect partial access:** if the user picks "Select photos", Android grants `READ_MEDIA_VISUAL_USER_SELECTED` but **not** `READ_MEDIA_IMAGES`. Onboarding checks `READ_MEDIA_IMAGES` specifically and asks for "Allow all".
- Call `MediaStore.setRequireOriginal(uri)` before reading EXIF, or GPS comes back redacted. Wrap it in `try/catch` (`SecurityException`, `UnsupportedOperationException`) so one bad item never stops ingestion.
- Timestamp priority: EXIF `DateTimeOriginal`, then `DATE_TAKEN` (ms), then `DATE_MODIFIED` (**seconds**, so ×1000).
- A screenshot is any item whose `RELATIVE_PATH`/`BUCKET_DISPLAY_NAME` contains "Screenshots". Screenshots have no EXIF capture time or GPS.

**Voice notes (MediaStore audio)**
- Permission: `READ_MEDIA_AUDIO`.
- Store start time + duration from Recorder app files.
- No transcription in the MVP.

**Calendar (CalendarContract)**
- Permission: `READ_CALENDAR`.
- Event location strings are matched to `KnownPlace` labels.

**App usage (`UsageStatsManager.queryEvents()`)**
- Special access in Settings (Usage access).
- Use `queryEvents()`, **not** `queryUsageStats()`, which returns only totals.
- Pair `ACTIVITY_RESUMED` / `ACTIVITY_PAUSED` into sessions. If a pause is missing, end the session at the next app's `ACTIVITY_RESUMED`, or at `SCREEN_NON_INTERACTIVE` / `KEYGUARD_SHOWN`.
- Declare `QUERY_ALL_PACKAGES`, needed for app labels on Android 11+.
- A hard-coded package → category map drives the rules.
- History is only kept a few days, so **ingest the same day**.

**Location tracker (foreground service, `LocationManager`)**
- Manifest: `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, `foregroundServiceType="location"`.
- Permissions: `ACCESS_FINE_LOCATION` must be granted **before** `startForeground()`. `POST_NOTIFICATIONS` makes the tracking notification visible, so you can see it's still alive.
- Started only from the screen (the "Start tracking" toggle), never from the background.
- Uses the GPS provider of Android's `LocationManager`.
- Samples are compressed into **stay points**, one observation each, snapped to the `KnownPlace` within its radius.

### 9.2 Stretch sources (only after the core loop works)
- **Messages via NotificationListenerService:** incoming only. Store sender, time and a short preview. Filter OTP/bank messages. APKs installed from a file manager need "Allow restricted settings" in App Info.
- **WhatsApp `.txt` chat export importer.**
- **Voice transcription** and an **in-app recorder.**

### 9.3 Seeded demo data
- `assets/seed/*.json`, **synthetic only**. `SeedIngestor` loads it into `dataset = DEMO` through the same pipeline as real data.
- Times in the JSON are given as day offset + clock time. On each app start, if the anchor date ("latest Thursday") has changed, the DEMO dataset is deleted and re-seeded.
- **Demo Thursday:** the full example day. It includes:
  - a GPS gap (for presence fill)
  - a venue mismatch: calendar "Room 204" vs. photo GPS "Seminar Hall"
  - a slides → WhatsApp handoff
  - its own DEMO `KnownPlace` rows
- **Ghost-event day (the Wednesday before):** a calendar "Lab session" while the stay point is the hostel and YouTube is active.

## 10. Reconstruction engine

### 10.1 Align
- Convert everything to UTC milliseconds and set `dayKey` from local time.
- Pick the best timestamp per item and set `timeUncertaintySec` (EXIF ≈ 0; file modified time larger).
- EXIF without a time-zone offset: assume the device time zone and raise the uncertainty.

### 10.2 Cluster (two passes, anchors first)
1. **Anchors:** stay points (from GPS samples and EXIF locations, snapped to known places) and calendar events.
2. **Attach:** location-less observations (app usage, audio, screenshots) go to the anchor they overlap in time. Leftovers are grouped by time gap alone.

### 10.3 Score (per-modality noisy-OR)

```
per source type:  r_mod = min(0.95, 1 − (1 − r_max) · 0.9^(min(n,5) − 1))
across types:     confidence = 1 − Π(1 − r_mod)
penalty:          − 0.25 per unresolved contradiction, clamped to [0.05, 0.99]
```

| Source / signal | Starting reliability |
|---|---|
| Photo with EXIF GPS | 0.85 |
| Location stay point | 0.80 |
| Voice recording | 0.75 |
| App usage session | 0.70 |
| Photo/screenshot without GPS | 0.65 |
| Calendar slot (intent, not proof) | 0.50 |

These weights are tunable constants, kept in one config object and revisited after the real Thursday data. The "Why?" drawer shows the per-source breakdown.

### 10.4 Inference rules
Each rule creates an `Inference` with its `ruleId`, explanation, confidence and `DERIVED_FROM` edges.

| Rule | Condition | Result |
|---|---|---|
| Presence fill | GPS gap, same place before and after | Likely still at that place |
| Attendance | Calendar slot + evidence at that place around that time | Likely attended |
| Presenting | `SLIDES` app active + audio recorded during the slot | Likely presenting |
| Shared document | `MESSAGING`/mail app in the foreground **≤ 5 min** after a `SLIDES`/`DOCS` app pauses, during or right after an anchored event | Likely shared document, **0.58** (medium). The drawer shows the exact handoff. |
| Travel | Consecutive stay points at different places | Travel segment |

### 10.5 Contradictions
Shown, never silently resolved. The user picks the trusted source, and confidence recalculates live.

| Type | Condition |
|---|---|
| Venue mismatch | Calendar location vs. photo EXIF / stay point beyond a distance threshold |
| Ghost event | Calendar event, but the stay point is elsewhere and unrelated apps (e.g. `VIDEO`) are active |
| Impossible overlap | Two distant places at overlapping times |
| Clock mismatch | EXIF time vs. file time beyond a threshold (**screenshots exempt**) |

### 10.6 Incremental rebuilds
1. After each sync, mark the `(dataset, dayKey)` pairs touched by new observations as dirty.
2. For each dirty day, delete its generated rows by `dataset + dayKey`.
3. Rebuild the day and re-apply matching `ContradictionResolution` rows.

## 11. Query, narrative and AI

- **DateParser (code):** relative dates such as "last Thursday", "yesterday morning", "on Monday".
- **Keyword match (FTS4):** event titles, calendar text, app names, place labels. Always filtered to the active dataset.
- **TemplateNarrator:** builds a short paragraph from the event's graph in under 100 ms. Every sentence links to its evidence. This is the **primary answer**.
- **Gemma summary (optional):**
  - Runs after the timeline is already on screen, or behind an "AI summary" button.
  - Input: only the matched events' evidence list (bounded size). It must cite `[ev:ID]` for each claim.
  - `CitationChecker`: every cited ID exists, and every time and place in the text matches a cited item.
  - Fails or takes longer than 20 s: the summary is hidden.
- **Gemma go/no-go (Day 2 night):** test both CPU and GPU. **GO only if** all of these hold:
  - cold model load ≤ 8 s
  - a ~60-token summary finishes in ≤ 15 s
  - 3 runs in a row complete with no crash or out-of-memory error

  Prefer CPU if it passes, since GPU can crash on MediaTek/Mali.
- **Evaluation:** about 10 questions with known answers, written as **automated JUnit tests** against the seeded days. Each test asserts the expected event IDs, date bounds, and key evidence/inference IDs. Run before each evening tag.

## 12. UI and design system

### 12.1 Tokens and components
- **Tokens:** `LcColors`, `LcType`, `LcSpacing`, `LcShapes`. These are the only places colors, fonts, spacing and shapes are defined.
- **Components:** `EvidenceCard`, `InferenceCard`, `ContradictionBanner`, `ConfidenceBadge`, `TimelineRail`, `SourceChip`, `AskBar`. Each one is built on the day its screen needs it (§21).
- **Screens use only tokens and components.** Figma work changes tokens first, then component internals, never screens directly.
- **Edge-to-edge (required on Android 16):** every screen uses `Scaffold` inner padding, plus `statusBarsPadding()`, `navigationBarsPadding()` and `imePadding()` where relevant, so headers and the Ask bar never sit under the system bars or keyboard.

### 12.2 Visual grammar
| Kind | Look |
|---|---|
| Evidence | Solid rail segment, solid border, raw media thumbnail where available |
| Inference | Dashed rail segment, tinted border, "Derived from N signals" chip, confidence label |
| Contradiction | Warning banner, both sources side by side, "Pick which is right" |

### 12.3 Screens
1. **Onboarding & permissions:** explains each permission before asking, detects partial photo access, links to special-access settings (Usage access), asks for notifications, and has the "Start tracking" toggle.
2. **Home:** Ask bar, recent days and events.
3. **Day timeline:** the day's events and observations on the rail.
4. **Event reconstruction:** evidence vs. inference, contradiction banners, the template narrative, the optional AI summary, and a **mini experience graph** (Compose `Canvas`).
5. **"Why?" drawer:** source chips, reliability bars, a time-uncertainty indicator, rule ID and explanation, the provenance chain.
6. **Sources:** per-source counts, last sync, toggles, "Sync now", "Start tracking", "Import AI model" (Day 5), known places, the Demo mode toggle.
7. *(Stretch)* full-screen interactive graph.

### 12.4 Figma handoff
- The developer delivers tokens (colors, type scale, radius, spacing) and frames by end of Day 3.
- **Day 4:** apply tokens, then the three signature components (`EvidenceCard`, `InferenceCard`, `ContradictionBanner`).
- **Day 5:** apply the rest, plus motion.

## 13. Demo scenario (real data)

**By Wednesday night:**
- Create a calendar event "College presentation", **Thu Dec 3, 10:00–11:00**, with a location that matches a `KnownPlace` label.
- Put a slide deck on the phone.
- Turn camera location tags on.
- Turn off battery restrictions for LifeCache and lock it in Recents.
- Do a short tracking test walk (≈15 min) and confirm a stay point is saved.

**Thursday morning:**
1. Start tracking in LifeCache just before leaving. Not the night before.
2. Travel to campus.
3. Open the deck (PowerPoint/Slides).
4. Record audio in the Recorder app.
5. Take a photo.
6. Switch straight to WhatsApp and share the deck (within 5 minutes of leaving the slides app).
7. Leave campus, then stop tracking.

**Thursday evening:**
1. Open LifeCache, tap "Sync now", and check the timeline. UsageStats history doesn't last long.
2. **Back up the database** to a git-ignored folder on the PC. For the debug build:

   ```
   adb exec-out run-as com.lifecache.app cat databases/lifecache.db > backup/lifecache-2026-12-03.db
   ```

   Also copy the `-wal`/`-shm` files if they exist.

**From Thursday to submission:** install updates in place only (Android Studio Run or `adb install -r`). **Never uninstall** and never change the signing key.

## 14. Privacy and security rules

- No `INTERNET` permission. **Check it:**
  - `apkanalyzer manifest permissions <apk>` shows no `android.permission.INTERNET`, or
  - `app/build/intermediates/merged_manifest/<variant>/.../AndroidManifest.xml` doesn't contain it.

  Run the check on Day 1 and on the release build.
- No Geocoder, no Play services, no other network-backed system services.
- All data stays in the app's private storage (Room).
- **The repo only ever contains synthetic data.** `.gitignore` excludes databases, backups, exports, `*.task` model files, keystores and `local.properties`.
- Per-source toggles. OTP/bank filters if messages are ever added.
- **Demo proof:** `INTERNET` is an install-time permission, so it doesn't appear on the normal Permissions screen. Show it through App Info → Permissions → ⋮ → **All permissions** (confirm the exact Realme UI path on Day 1). Back it up with the `apkanalyzer` output in the README.

## 15. Scalability and feasibility story (for README and pitch)

- **Incremental sync:** per-source watermarks, never a rescan.
- **Dirty-day rebuilds:** engine cost grows with one day of data, not with all history.
- **Stay-point compression:** thousands of GPS samples become a few intervals.
- **Room FTS4:** instant offline keyword search.
- **Bounded AI context:** only matched events go to the model, so latency doesn't grow with history.
- **No backend:** $0 per user, no server to scale, nothing to breach.
- **Measured targets (D5.3):** 5,000 synthetic observations over 60 days; a single dirty-day rebuild < 200 ms; an FTS query < 50 ms.

## 16. Android gotchas checklist

- [ ] KSP version matches the Kotlin version exactly
- [ ] `MediaStore.setRequireOriginal(uri)` (in `try/catch`) before EXIF, plus `ACCESS_MEDIA_LOCATION`
- [ ] Partial photo access detected by checking `READ_MEDIA_IMAGES` specifically
- [ ] `DATE_ADDED`/`DATE_MODIFIED` are seconds; `DATE_TAKEN`, UsageStats and Calendar are milliseconds
- [ ] Screenshots detected by path; exempt from clock-mismatch
- [ ] `UsageStatsManager.queryEvents()`, not `queryUsageStats()`; unclosed sessions closed by the next app or screen-off; same-day ingestion
- [ ] `QUERY_ALL_PACKAGES` declared for app labels
- [ ] Location FGS: type `location`, `FOREGROUND_SERVICE_LOCATION`, permission granted first, started from the screen, `LocationManager` (no Play services)
- [ ] `POST_NOTIFICATIONS` requested so the tracking notification is visible
- [ ] Edge-to-edge handled on every screen (`Scaffold` padding + system-bar/IME insets)
- [ ] `INTERNET` removed with `tools:node="remove"`; checked with `apkanalyzer` / merged manifest
- [ ] No Geocoder
- [ ] Large file copies (model import) run off the main thread with progress
- [ ] Realme: battery background allowed, app locked in Recents
- [ ] One keystore for debug + release; updates installed in place; never uninstall after Thursday
- [ ] Release build: `isMinifyEnabled = false`, signed with the local keystore (not committed)
- [ ] "Restricted settings" only matters for APKs installed from a file manager or browser, and only for NotificationListener

## 17. Engineering conventions

### 17.1 Progress logging (mandatory for every agent and the developer)
- Read the latest entries in `docs/PROGRESS.md` before starting work.
- After finishing anything, add an entry under today's date: `[HH:MM] [WHO] : what was done and what happened`, in plain language. Follow the instructions at the top of that file.
- Record results, not only actions: worked or failed, numbers, error messages.
- If you did something differently from this guide, say so in your entry and why.

### 17.2 Git
- Commit after every working step, with a short message saying what works now.
- Each evening, tag the build that runs on the phone: `demo-ready-day1` … `demo-ready-day5`.
- Push at least daily to the private GitHub repo.
- Never commit personal data, databases, backups, model files, keystores, or `local.properties`.

### 17.3 Code
- Kotlin, Compose, one feature per package as in §7.1.
- `engine/` and `query/` are pure Kotlin with unit tests. Run them before committing engine changes (`./gradlew testDebugUnitTest`).
- Constants (weights, thresholds, time windows) live in one config object with comments. No magic numbers scattered around.
- Evidence and inference are always shown through the shared components, so the visual grammar stays consistent.

## 18. Safeguards and cut list

| Risk | Safeguard |
|---|---|
| Late change breaks the app | Commit each working step, daily `demo-ready` tags, daily push |
| Broken at end of day | Rule: builds and runs on the phone every evening |
| Real Thursday data lost | Never uninstall after Thursday; one signing key; in-place updates; Thursday-night database backup |
| Demo mode shows nothing on demo day | Seed data re-seeded automatically when "latest Thursday" changes |
| Live demo fails | Demo mode (seeded data) + a recorded backup video |
| Notifications pop up on stage | Do Not Disturb on, longer screen timeout, rehearsed |
| LLM slow, crashes or hallucinates | Template narrative is primary; Day 2 go/no-go thresholds; citation check; 20 s timeout |
| `INTERNET` sneaks back in | `tools:node="remove"` + `apkanalyzer` / merged-manifest checks |
| Realme kills background work | Manual foreground tracking, visible notification, battery exemption, Recents lock, "Sync now" |
| UsageStats history expires | Ingest Thursday's data Thursday evening |
| Empty photo GPS | `setRequireOriginal` + camera location tags checked by Wednesday |
| Permission denied or partial | Every source optional; partial photo access detected; engine works with whatever exists |
| Engine regressions | Unit tests and evaluation tests before commits |
| Personal data in repo | Synthetic-only `assets/`, strict `.gitignore` |

**Stretch (not scheduled):** full-screen graph, messages, WhatsApp import, voice transcription, in-app recorder.

**Cut order if behind:**
1. Gemma summary
2. Mini-graph (keep graph data in the "Why?" drawer)
3. Ghost-event rule
4. Voice notes source
5. Location tracker (fall back to photo EXIF + calendar locations)

**Never cut:** evidence/inference separation, the "Why?" drawer, per-modality confidence, the example question working end to end.

## 19. Demo script (3 minutes)

**Setup:** phone mirrored to the laptop with `scrcpy` over USB, Do Not Disturb on, screen timeout extended, Gemma model pre-loaded, app on the Home screen.

| Time | What's shown | Criteria |
|---|---|---|
| 0:00–0:20 | App Info → Permissions → ⋮ → All permissions: no network access. One-line pitch. | Innovation, Impact |
| 0:20–1:10 | Ask the example question on real Thursday data. Instant timeline: solid evidence vs. dashed inferences (presence fill, likely presenting, likely shared document 58%). AI summary with citations if Gemma passed its test. | Technical, UX |
| 1:10–1:55 | Mini-graph, then tap an inference to open the "Why?" drawer (rule, uncertainty, per-source breakdown). | Technical, UX |
| 1:55–2:35 | Switch to Demo mode, ghost-event day: conflict banner, low confidence, pick the trusted source, live recalculation. | Innovation, Demo |
| 2:35–3:00 | Sources screen: watermarks, dirty-day rebuilds, offline search, $0 backend. | Scalability |

## 20. Setup before building

- [ ] Native ARM64 **JDK 21** installed and set as the Gradle JDK (Android Studio: Settings → Build Tools → Gradle → Gradle JDK, and `.gradle/config.properties` `java.home`)
- [ ] Phone: Developer options on (tap Build number 7×), USB debugging on, USB data cable, "Allow USB debugging" accepted. "Disable permission monitoring" if installs are blocked.
- [ ] Private GitHub repo created (GitHub CLI is already signed in)
- [ ] Local signing keystore created outside the repo (Day 1)
- [ ] Hugging Face account + Gemma license accepted (by Day 2 night)
- [ ] `scrcpy` installed on the PC (by Day 5)

---

## 21. Day-by-day breakdown

Mention the checklist IDs (e.g. `D2.4`) in `docs/PROGRESS.md` entries.

### Day 1 · Tue Dec 1 · Foundation
**Goal:** the app builds, installs on the phone, and shows the seeded timeline.

- [ ] **D1.1** Install ARM64 JDK 21 and set it as the Gradle JDK (Studio + command line)
- [ ] **D1.2** First successful build of the untouched template
- [ ] **D1.3** `git init`, check `.gitignore` (databases, backups, exports, `*.task`, keystores, `local.properties`), first commit, private GitHub repo, push
- [ ] **D1.4** Add and update dependencies (Compose BOM, Room + matching KSP, Navigation, serialization, Coil 3, ExifInterface). Still builds.
- [ ] **D1.5** Remove `INTERNET` with `tools:node="remove"`. Check that the merged manifest has no `android.permission.INTERNET`.
- [ ] **D1.6** Create the package structure from §7.1, including `AppContainer` and the `Application` class
- [ ] **D1.7** Room schema exactly as §8: deterministic IDs, `dataset`/`dayKey`, indexes, `Edge` primary key, resolutions with `dataset`, FTS table. DAOs and database.
- [ ] **D1.8** Design tokens + theme, with only `EvidenceCard`, `TimelineRail` and `SourceChip` (plain style). Edge-to-edge handled.
- [ ] **D1.9** Navigation shell with every screen from §12.3 (placeholders allowed)
- [ ] **D1.10** Seeded JSON (Demo Thursday + ghost-event day, including DEMO known places), `SeedIngestor` with re-seeding when the anchor Thursday changes, and a Demo mode toggle
- [ ] **D1.11** Timeline screen shows the seeded observations with `EvidenceCard` on `TimelineRail`
- [ ] **D1.12** Local keystore created and used for debug builds. Phone connected, app installed and running. Exact Realme path to "All permissions" confirmed and noted in PROGRESS.
- [ ] **D1.13** PROGRESS updated, commit, tag `demo-ready-day1`, push

### Day 2 · Wed Dec 2 · Ingestion
**Goal:** real phone data lands in the database, and the Gemma decision is made.

- [ ] **D2.1** Permission onboarding: rationale screens, runtime permissions (photos with partial-access detection, media location, audio, calendar, location, notifications), and a link to Usage access settings
- [ ] **D2.2** MediaStore ingestor: photos, screenshots, audio. `setRequireOriginal` in `try/catch`, unit conversion, screenshot detection, deterministic IDs.
- [ ] **D2.3** Calendar ingestor
- [ ] **D2.4** UsageStats ingestor: `queryEvents` sessions with implicit session ends, `QUERY_ALL_PACKAGES`, category map
- [ ] **D2.5** Location tracker: manual foreground service with `LocationManager` and a visible notification, stay points, REAL `KnownPlace` seeding and "Name this place"
- [ ] **D2.6** `SyncState` watermarks + `SyncOrchestrator` (on "Sync now" and app resume)
- [ ] **D2.7** Sources screen: counts, last sync, toggles, Sync now, Start tracking
- [ ] **D2.8** Check on the phone, and note in PROGRESS:
  - photos, calendar and app usage counts are above zero, with correct local times
  - at least one photo has non-null EXIF GPS
  - at least one stay point is saved, from the test walk
- [ ] **D2.9** Gemma smoke test on CPU and GPU, using the model copied over `adb`. Log load time, tokens/s, memory and crashes, and the GO/NO-GO against the §11 thresholds.
- [ ] **D2.10** Phone prep (§13): camera location tags on, battery background allowed, locked in Recents, Dec 3 calendar event created, deck on the phone, test walk done
- [ ] **D2.11** PROGRESS updated, commit, tag `demo-ready-day2`, push

### Day 3 · Thu Dec 3 · Engine + real scenario
**Goal:** the example timeline is correct on seeded data, and real Thursday data is captured and backed up.

- [ ] **D3.1** Morning: act out the demo scenario (§13), with tracking started just before leaving
- [ ] **D3.2** `Aligner`: timestamp choice, UTC, `dayKey`, uncertainty
- [ ] **D3.3** `Clusterer`: two-pass, anchors first
- [ ] **D3.4** `Scorer`: per-modality noisy-OR, weights, contradiction penalty
- [ ] **D3.5** Inference rules: presence fill, attendance, presenting, shared document, travel
- [ ] **D3.6** Contradiction rules: venue mismatch, ghost event, impossible overlap, clock mismatch; deterministic keys; resolutions re-applied
- [ ] **D3.7** `GraphBuilder` edges + dirty-day rebuild by `dataset + dayKey`
- [ ] **D3.8** Unit tests on both seeded days pass (`./gradlew testDebugUnitTest`)
- [ ] **D3.9** Event reconstruction screen with `InferenceCard`, `ContradictionBanner` and `ConfidenceBadge` built, following the visual grammar
- [ ] **D3.10** Evening: "Sync now" on the phone, check the real Thursday timeline, and note in PROGRESS what was and wasn't captured
- [ ] **D3.11** Evening: back up the database to the PC (§13). From now on, no uninstalls and only real migrations.
- [ ] **D3.12** Figma tokens + frames received from the developer
- [ ] **D3.13** PROGRESS updated, commit, tag `demo-ready-day3`, push

### Day 4 · Fri Dec 4 · Ask + explain + visuals
**Goal:** ask the example question, get an instant cited answer, tap through to the evidence.

- [ ] **D4.1** `DateParser` with unit tests
- [ ] **D4.2** Room FTS4 keyword search, filtered by the active dataset
- [ ] **D4.3** `TemplateNarrator` with evidence links
- [ ] **D4.4** `AskBar` + Ask flow end to end on seeded and real data
- [ ] **D4.5** "Why?" drawer: source chips, reliability bars, uncertainty, rule, provenance chain
- [ ] **D4.6** Contradiction resolution UI with live confidence recalculation, saved across rebuilds
- [ ] **D4.7** Mini experience graph in Compose `Canvas`
- [ ] **D4.8** Apply Figma: tokens + the three signature components only
- [ ] **D4.9** *(If Gemma got GO on D2.9)* AI summary: async, `CitationChecker`, 20 s timeout, using the model pre-loaded over `adb`
- [ ] **D4.10** The 10 evaluation questions pass as automated JUnit tests
- [ ] **D4.11** PROGRESS updated, commit, tag `demo-ready-day4`, push

### Day 5 · Sat Dec 5 · Polish + demo
**Goal:** submission-ready.

- [ ] **D5.1** Rest of the Figma polish: remaining screens, motion, empty/loading/error states, dark theme
- [ ] **D5.2** *(If Gemma got GO)* "Import AI model" picker with background copy and progress
- [ ] **D5.3** WorkManager worker around `SyncOrchestrator`
- [ ] **D5.4** Large-data test: 5,000 synthetic observations over 60 days. Dirty-day rebuild < 200 ms, FTS query < 50 ms. Edge cases: no permissions, empty days, missing model.
- [ ] **D5.5** README:
  - a table near the top mapping each of the 7 expected outputs to its code file and screen
  - 3–4 screenshots or a short GIF, and a link to the backup video
  - build/run instructions and the `./gradlew testDebugUnitTest` command
  - the `apkanalyzer` proof that `INTERNET` is absent
  - architecture, privacy, scalability, limitations, future work
  - Gemma attribution if used
- [ ] **D5.6** `LICENSE` (MIT) added. Signed release APK built (`isMinifyEnabled = false`, local keystore), `apkanalyzer` check passes, attached to a GitHub Release with a note that the Gemma model is optional.
- [ ] **D5.7** Demo rehearsed three times against §19, with `scrcpy` mirroring, Do Not Disturb and a long screen timeout. Backup video recorded.
- [ ] **D5.8** PROGRESS updated, commit, tag `demo-ready-day5`, push

### Day 6 · Sun Dec 6 · Submit
**Goal:** submitted, with no new features.

- [ ] **D6.1** Final check **without uninstalling**: install the final build in place, confirm the real Thursday data is still there, Demo mode shows last Thursday, and the model is loaded
- [ ] **D6.2** Repo made public (if required); README, LICENSE and Release checked
- [ ] **D6.3** Submission made; final tag `submission`; PROGRESS closed out

## 22. Day 6 scope change (addendum, Sun Dec 6)

Added on Sun Dec 6, 01:30, after the DEV's review of the Day 4 build on real data. Only this section was added; §1–§21 are unchanged. Where this section disagrees with them, it wins.

### 22.1 Why
On real days the app reads like a list. Most apps fall into `OTHER` (laundry, payment, clock and ride apps). Grouping uses only time and place. Two of the five rules (R3, R4) were written for the demo story and misfire on real days: Drive followed by WhatsApp became "likely shared a document". Photos are never shown. Gemma is NO-GO (D2.9) and no other LLM will be tried, so the fix is a broader deterministic engine. It stays explainable: every conclusion is a named rule with its evidence.

### 22.2 Deadline and submission
- Hard deadline: **Dec 6, 23:59**. Internal cutoff: **18:00**. After that, only the DEV's submission work.
- The DEV sleeps 5–6 hours during the day. The polished design arrives by **12:00**.
- Submission form (SNH'26) needs:
  - Problem Statement, Proposed Solution and Technologies Used text
  - a Google Drive link to the PPT/PDF in the hackathon's format
  - the public GitHub repo with README, MIT LICENSE, signed release APK and proof that `INTERNET` is absent
  - a demo video, 5 minutes max
- README, LICENSE, release APK, the perf number and PPT/demo prep are **protected time**. Features don't eat into them.

### 22.3 Approved scope (D6.A–D6.E)
- [ ] **D6.A App purposes.**
  - New `AppCategory` values: PAYMENT, RIDE, FOOD, SHOPPING, SERVICE (laundry, vending, utilities), NAVIGATION, ALARM, CALLS, MEETING, MUSIC, FITNESS, SYSTEM.
  - A package map covering common Indian and everyday apps. Examples:
    - UPI and payments: slice, PhonePe, Paytm, GPay, MobiKwik, Wallet
    - rides: Rapido, Uber, Ola, metro apps
    - food: Swiggy, Zomato, Blinkit, Burger King
    - shopping: Amazon, Flipkart, Myntra, AJIO
    - service: Laundry Crew, Justvend
    - other: Clock, dialer, Meet/Zoom
  - Unknown packages fall back to Android's own app category.
  - SYSTEM apps are dropped by the engine: captive portal, IntentResolver, Play services, launcher and settings noise.
  - Stored as the enum name (TEXT), so there's no schema change.
  - **Re-categorising saved rows:** `GraphRebuilder` only rewrites generated rows, and `engine/` can't call `ApplicationInfo`. So one pure-Kotlin resolver, `engine/AppPurposes.categoryOf(sourceUri, title, stored)`, decides in this order: package map → stored value if it isn't OTHER (the old map or the ingest-time `ApplicationInfo` fallback) → package/title keywords → OTHER.
    - `Reconstructor.buildDay` applies it before clustering and drops SYSTEM apps.
    - On the engine-version bump, `GraphRebuilder.ensureCurrent()` writes it back to `observation.appCategory`, so the narrator and UI agree. It never replaces a stored value with OTHER.
    - `UsageIngestor` uses the same resolver.
- [ ] **D6.B Everyday rules, high precision only.** 12 rules in total. Each new or changed rule gets a positive and a negative unit test on synthetic data.
  - Kept: R1 presence fill, R2 attendance, R5 travel.
  - **R3 presenting (tightened):** only inside a calendar slot, with a slides app or a talk-like title, as now. Never inferred from app switches alone.
  - **R4 shared document (tightened):** fires only when all of these hold:
    - the docs/slides app was used ≥ 2 min
    - a chat/mail app opened ≤ 3 min after it closed
    - it happened inside a calendar slot or a located visit
    - it isn't part of app-hopping (the chat app wasn't also in use just before the document)
    - Confidence lowered to 0.50.
  - **R6 paid for:** a service/food/shopping/ride app, then a payment app within 15 min. Says "Likely paid for laundry (Laundry Crew) via slice", "ordered food", "paid for a ride" or "bought something on AJIO".
  - **R7 ride:** a ride app plus a payment, or a ride app followed by a location change → "Likely took a Rapido ride". Opening the app alone is not a ride.
  - **R8 alarms / wake-up:** ≥ 2 Clock sessions within 90 min between 04:00 and 11:00 → "Alarms 07:40–08:30, likely up around 08:30".
  - **R9 call:** dialer in the foreground ≥ 1 min → "Likely on a call (N min)".
  - **R10 online meeting:** a meeting app during a calendar slot → "Likely joined online". This also counts toward that slot's confidence.
  - **R11 up late:** ≥ 20 min of phone use after 00:30 → "Up late on the phone until 02:10".
  - **R12 navigation:** a navigation app used during a travel segment, added as supporting evidence to R5.
- [ ] **D6.C Group by purpose.**
  - Leftover phone activity becomes events with a meaning:
    - an errand: the app plus its payment, e.g. "Laundry · Laundry Crew + slice", "Rapido ride", "Shopping · AJIO, The Souled Store"
    - "Morning alarms"
    - "Working on documents" (docs/slides ≥ 10 min)
  - Background apps (messaging, social, video, browser, music, unknown) never become events on their own. On the timeline they fold into compact "Phone use · Instagram, WhatsApp (45 min)" rows, which have no confidence score.
  - **Constraint:** folded apps are still observations. They still attach to overlapping calendar slots and stays as evidence, and still feed the contradiction rules, so the Demo ghost event (`GHOST_EVENT`) and all 45 existing tests keep passing.
- [ ] **D6.D Show photos.**
  - Real photo and screenshot thumbnails (Coil, `content://` URIs, no network) on:
    - the Event screen's evidence rows
    - "Took a photo" lines in Ask answers
    - a small strip on event cards
  - Demo photos use a few bundled synthetic sample images.
- [ ] **D6.E On hold: ML Kit image labels and OCR.** Only if D6.A–D, the design, README/LICENSE/APK and PPT/demo prep are all done with time to spare. It must be the 100% bundled offline model, and `INTERNET` must stay absent.

### 22.4 Dropped and changed items from §21
- **Dropped:**
  - D5.2 (AI model import)
  - D5.3 (WorkManager): the app already syncs on open and on "Sync now"
  - D4.9 (AI summary)
  - the llama.cpp / other-LLM try
- **D5.4:** run the perf test once and report the real number honestly in the README. No tuning to hit 200 ms.
- **D4.8 + D5.1:** apply the DEV's polished design after 12:00.
- **D6.1:** there is no model to check.
- The original Day 6 rule, "no new features", is replaced by this section until 18:00.

### 22.5 Acceptance checks
- `./gradlew testDebugUnitTest` passes: the 45 existing tests plus the new rule tests.
- A local harness (`RealDataHarness`, skipped unless `LIFECACHE_REAL_DIR` points at a TSV export outside the repo) runs the engine on the DEV's backed-up database. On those real days:
  - no ACTIVITY event longer than 2 hours
  - the laundry → payment, ride → payment and vending → payment pairs each give an R6 inference
  - the morning Clock clusters give R8
  - every R4 that fires is listed and checked by hand
- **Privacy:** nothing from `backup/` or the export is ever committed. Tests use synthetic data only.
- The app builds and installs in place (`adb install -r`, DB backed up first), and the DEV checks a real day on the phone.

### 22.6 Order of work (Sun Dec 6)
1. **01:30–08:00 (CC, DEV asleep):** D6.A → D6.B → D6.C → harness check on the backup → D6.D. Each step is committed when its tests pass.
2. **DEV awake:** install on the phone, check real days and the Demo example question. Tag `demo-ready-day4` + `demo-ready-day6-engine`, push.
3. **12:00–15:00:** apply the design (D4.8 + D5.1).
4. **15:00–16:30:**
   - D5.4 perf number
   - D5.5 README
   - D5.6 LICENSE, signed release APK, `apkanalyzer` no-INTERNET proof, GitHub Release
5. **16:30–18:00:**
   - drafts of the Problem / Solution / Technologies text
   - PPT outline in the hackathon format
   - demo-video script and shot list (§19 updated)
   - D6.1 final in-place install check
6. **After 18:00 (DEV):** record the video, finish the PPT and upload it to Drive, make the repo public, submit, tag `submission`.

**Cut order if behind:**
1. D6.D demo sample images
2. R11, R12
3. the phone-use rows' polish
4. D6.D card strips (keep the Event-screen thumbnails)

**Never cut:** README, LICENSE, release APK, no-INTERNET proof, the 45 tests passing.
