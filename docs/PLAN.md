# LifeCache: Build Plan (v2.1)

> 🔒 **LOCKED on 2026-12-01. Do not edit.** This is the historical record of how the plan was reached, including all reviewer feedback.
> The build follows [`GUIDE.md`](GUIDE.md), and what actually happens is logged in [`PROGRESS.md`](PROGRESS.md).
> A few details here were changed by the final review of GUIDE.md: deterministic IDs, re-seeding demo data, one signing key/no uninstall, `LocationManager`, `POST_NOTIFICATIONS`, edge-to-edge, and stricter checklists. **Where this file and GUIDE.md differ, GUIDE.md wins.**

> A solo hackathon entry for problem **SNH-AD-05 "LifeCache: Personal Experience"**.
> Build window: **Tue Dec 1 to Sat Dec 5, 2026**. Submission: **Sun Dec 6, 2026** (live demo plus GitHub repo).
> This file is written so another reviewer, human or AI, can critique the plan without any other context.
> **v2** includes changes from two independent reviews. **v2.1** adds a second-round review. See §13 for what was accepted, adjusted or rejected, and why.

---

## 1. The problem (as given)

People produce a lot of scattered personal data: photos, screenshots, voice notes, locations, calendar events, messages, documents and app activity. It all sits in separate files.

**Challenge:** build an **on-device** system that rebuilds an event from these scattered personal signals into a time-ordered experience graph.

**Example:** the user asks *"What happened during my college presentation last Thursday?"* The system could reconstruct:

```
09:12 Arrived at campus
09:40 Opened presentation
10:03 Recorded audio
10:21 Captured photograph
10:45 Shared document
11:15 Left venue
```

The system **must tell direct evidence apart from AI-generated inference.**

**Expected output:** a working mobile prototype that demonstrates:
1. Multimodal data ingestion
2. Temporal event alignment
3. Event clustering
4. Evidence confidence
5. Missing-event inference
6. Contradiction handling
7. Timeline reconstruction

## 2. Judging criteria

| Criterion | Weight |
|---|---|
| Technical implementation | 25% |
| Innovation & originality | 20% |
| Problem solving & impact | 20% |
| User experience | 15% |
| Scalability & feasibility | 10% |
| Presentation & demo | 10% |

## 3. Constraints

- **Solo developer**, new to Android development, building with an AI coding assistant.
- **Phone:** Realme P3x on Android 16, a budget MediaTek phone. **Gemini Nano is not supported.** Realme UI is known for aggressively killing background apps.
- **Dev PC:** Windows 11 on **ARM64 (Snapdragon X Plus)**. The installed Android Studio and its bundled JDK are x64 builds running under emulation. The only JDK on PATH is JDK 25 (ARM64).
- **Starting point:** a fresh Android Studio "Empty Activity" Compose project with package `com.lifecache.app`.
  - Kotlin, Jetpack Compose, Material 3. AGP 8.13.2, Kotlin 2.0.21, Gradle 8.13. minSdk 29, targetSdk 36.
  - It has never been built: its Gradle JDK points to a deleted Android Studio folder, and JDK 25 is too new for Gradle 8.13.
- **Design:** start with a plain, lightweight UI. The developer supplies Figma work to polish it (timing in §6).
- **"On-device"** is read as mandatory. No cloud APIs, no network calls, and personal data never leaves the phone.

## 4. Core idea and positioning

The thing that will set this entry apart is **provenance**: every claim the app shows can be traced back to the raw evidence behind it, and inferred claims are visually and structurally separate from evidence. The pitch calls this **citation-gated, on-device AI** on top of a deterministic **experience graph**.

Design principles:
1. **Reconstruction is deterministic code, not an LLM.** Clustering, confidence, inference and contradiction detection are explainable algorithms and rules.
2. **The output is a real graph.** Typed nodes and edges, not just grouped lists, because the problem statement asks for an "experience graph".
3. **The template narrative is the primary answer path.** It's instant and always works. The on-device LLM is an optional "AI summary" that loads in the background and must pass a citation check.
4. **Privacy you can prove.**
   - The app ships **without the `INTERNET` permission**, and this is enforced in the merged manifest.
   - No system Geocoder, which would send coordinates off-device.
   - Place names come from a local table.

## 5. Architecture

```
On-phone sources ──► Ingestors ──► Observation store (Room) ──► Reconstruction engine ──► Experience graph ──► Screens
 Photos/screenshots   one per        uniform rows,                1 Align                    nodes: observation,      Ask bar
 Voice notes          source,        per-source sync              2 Cluster (2-pass)          event, inference,        Timeline
 Calendar             incremental    watermarks                   3 Score (per-modality)      contradiction            Event detail + mini-graph
 App usage events                                                 4 Infer                    edges: SUPPORTS,         "Why?" drawer
 Location (tracker)                  KnownPlace table             5 Flag contradictions      CONTRADICTS, DERIVED_FROM,
                                                                                             DURING, FOLLOWED_BY
                         Question parser (code + FTS) ──► engine query
                                                              │
                         Template narrative (primary, instant) ◄┤
                         Gemma 3 1B "AI summary" (optional, async) → citation check → shown or hidden
```

### 5.1 Tech stack
- Kotlin, Jetpack Compose, Material 3 (used as a base and restyled through our own design tokens)
- Room (SQLite) with an FTS4 table for keyword search
- One `SyncOrchestrator` class runs all ingestors, triggered by "Sync now" and when the app comes back on screen. It gets wrapped in a WorkManager `CoroutineWorker` on Day 5 for background sync.
- Navigation Compose, ExifInterface, kotlinx.serialization
- **Coil 3 `coil-compose` only** for thumbnails. No `coil-network-*` modules, so it adds no networking.
- **MediaPipe LLM Inference (`tasks-genai`)** running **Gemma 3 1B int4** (~550 MB `.task` file). CPU and GPU backends are both benchmarked.
- Dependencies wired by hand (no Hilt), to save setup time
- JUnit tests for the engine (pure Kotlin, run on the PC, not the phone)

### 5.2 Data model (simplified)

```kotlin
Observation(
  id, source,               // PHOTO, SCREENSHOT, AUDIO, CALENDAR, APP_USAGE, LOCATION (+ MESSAGE if added)
  startTime, endTime?,      // epoch millis, normalized to UTC
  timeUncertaintySec,       // EXIF ≈ 0, file modified time ≈ larger
  lat?, lng?, accuracyM?, placeId?,
  title, text?,             // e.g. "PowerPoint" (app name, not file name), "College presentation"
  sourceUri,                // link back to the original item
  reliability               // 0..1, by source and metadata quality
)
KnownPlace(id, label, lat, lng, radiusM)       // pre-seeded demo places + "Name this place" on any stay point

// Generated by the engine. Every row carries dayKey ("2026-12-03") so a dirty-day re-run
// can delete and rebuild exactly that day's rows with no orphaned edges.
Event(id, dayKey, title, start, end, placeId?, confidence)
Inference(id, dayKey, kind, start, end, ruleId, explanation, confidence)
Contradiction(id, dayKey, key, kind, explanation)   // key = hash(kind + sorted observation IDs)
Edge(dayKey, fromId, toId, type)                    // SUPPORTS, CONTRADICTS, DERIVED_FROM, DURING, FOLLOWED_BY

// User choices. Never deleted by re-runs.
ContradictionResolution(key, trustedObservationId, resolvedAt)
SyncState(source, watermark)                   // last-ingested timestamp/cursor per source
```

The `Edge` table is the experience graph. Every event, inference and contradiction is connected to the observations behind it, and that's what the "Why?" drawer and mini-graph draw from.

**User choices survive re-runs.** When the engine rebuilds a day, it re-creates contradictions with the same deterministic `key`. Then it re-applies any matching `ContradictionResolution`. Tapping "Sync now" never erases a conflict you already resolved.

### 5.3 Data sources (ingestors)

**MVP (Day 2), five sources.** Photos, screenshots and voice notes share one MediaStore code path.

| Source | Android API | Notes / risks |
|---|---|---|
| Photos & screenshots | MediaStore + EXIF | Needs `ACCESS_MEDIA_LOCATION` **and** `MediaStore.setRequireOriginal(uri)` before reading EXIF, otherwise GPS comes back redacted. User must choose "Allow all" rather than limited photo access. Camera location tagging must be on before Thursday. **Units:** `DATE_ADDED`/`DATE_MODIFIED` are in *seconds*, while `DATE_TAKEN` is in milliseconds, so everything is converted to millis inside the ingestor. **Screenshots** are detected by `RELATIVE_PATH`/`BUCKET_DISPLAY_NAME` containing "Screenshots". |
| Voice notes | MediaStore audio (`READ_MEDIA_AUDIO`) | Picks up system Recorder files: start time and duration. No transcription in the MVP. |
| Calendar | CalendarContract | Only sees events synced to the device. Event location strings are matched to `KnownPlace` labels. |
| App activity | `UsageStatsManager.queryEvents()` | **Not** `queryUsageStats()`, which returns only totals. We parse `ACTIVITY_RESUMED` / `ACTIVITY_PAUSED` into sessions. Returns package/app names, not file names. Android keeps event history only for a few days, so Thursday's data is ingested **Thursday evening**. Special access is granted in Settings. **Package visibility:** looking up app names for other apps fails on Android 11+ unless the app declares `QUERY_ALL_PACKAGES`, which is fine for a sideloaded prototype. A small hard-coded **category map** (`SLIDES`, `DOCS`, `MESSAGING`, `VIDEO`, …) by package name drives the rules, so they don't depend on display names. |
| Location | Foreground service with a **manual "Start tracking" toggle** | `targetSdk 36` needs `FOREGROUND_SERVICE_LOCATION`, `foregroundServiceType="location"`, and runtime `ACCESS_FINE_LOCATION` granted **before** `startForeground()`. It must be started while the app is on screen, not from WorkManager. GPS samples are compressed into **stay points**, and each stay point is stored as **one observation**, not dozens of raw samples. No 24/7 background tracking, so we don't fight Realme's battery manager. |

**Stretch (only after the core loop works):**
- **Messages via `NotificationListenerService`:** sender, time and short preview, with OTP/bank filters. It captures **incoming** messages only. On APKs installed from a file manager or browser (not `adb`), Android's "Restricted settings" blocks notification access until the user allows it in App Info → ⋮ menu.
- **WhatsApp chat export importer:** the user exports a `.txt` file and opens it in LifeCache.
- **Voice transcription** and an **in-app recorder**.
- **Documents:** dropped. Since Android 11, apps can't read other apps' files in Downloads without "All files access", and the Downloads root can't be picked through the folder picker. "Shared document" is covered by an inference rule instead (§5.4).

### 5.4 Reconstruction engine (deterministic)

1. **Align.**
   - Normalize everything to UTC.
   - Pick the best timestamp per item: EXIF original, then MediaStore date taken, then file modified time.
   - Give each item a time uncertainty. EXIF without a time-zone offset is assumed to be in the device time zone, with higher uncertainty.
2. **Cluster (two passes, anchors first).**
   - *Pass 1:* build **stay points** from GPS samples and EXIF locations, snapped to a `KnownPlace` where one is within range. Add **calendar events** as anchors.
   - *Pass 2:* attach location-less observations (app usage, audio, screenshots) to the anchor they overlap in time. Leftover observations are grouped purely by time gap.

   This avoids splitting events wrongly when location-less signals sit between geotagged ones.
3. **Score (per-modality noisy-OR).**
   - First, within each source type: `r_mod = min(0.95, 1 − (1 − r_max)·0.9^(min(n,5)−1))`. Extra items add a little, but `n` is capped at 5 and each source tops out at 0.95.
   - Then combine across **distinct** source types: `1 − Π(1 − r_mod)`.
   - Subtract **0.25 per unresolved contradiction**, clamped to `[0.05, 0.99]`, so resolving a conflict visibly moves the badge (e.g. 62% → 87%).

   Ten burst photos can't fake 99.99%, and "4 independent sources agree" is literally true. The UI shows the breakdown.

   **Starting reliability weights** (tunable constants, shown in the "Why?" drawer):

   | Source / signal | r | Why |
   |---|---|---|
   | Photo with EXIF GPS | 0.85 | Deliberate action + hardware time and place |
   | Location stay point | 0.80 | Strong presence signal, some indoor drift |
   | Voice recording | 0.75 | Deliberate recording with a duration |
   | App usage session | 0.70 | OS-verified app focus, but no file-level proof |
   | Photo/screenshot without GPS | 0.65 | Timestamped, but no place |
   | Calendar slot | 0.50 | Records *intent*, not proof, which is what makes ghost events catchable |
   | Inference rules | own value per rule | e.g. "likely shared document" = 0.58 |
4. **Infer.** Rules only. Each result stores its `ruleId`, explanation and `DERIVED_FROM` edges.
   - *Presence fill:* a GPS gap with the same place right before and after means *likely still there*.
   - *Attendance:* a calendar slot plus evidence at that place around that time means *likely attended*.
   - *Presenting:* slides app active plus audio recorded during the slot means *likely presenting*.
   - *Likely shared document:* a `MESSAGING` or mail app comes to the foreground **within 5 minutes** after a `SLIDES`/`DOCS` app pauses, **during or right after an anchored event**. Scored as **medium confidence (0.58)** and labeled that way. The "Why?" drawer shows the exact handoff, e.g. "PowerPoint active 09:40–10:43 → WhatsApp opened 10:45 (2 min later)". This covers the problem statement's "10:45 Shared document" step honestly, as an inference rather than a claim.
   - *Travel:* consecutive stay points at different places means an inferred travel segment.
5. **Flag contradictions.** Shown, never silently resolved. The user picks which source is right, and confidence is **recalculated live**.
   - *Venue mismatch:* calendar location vs. photo EXIF or stay point.
   - *Ghost event:* the calendar says you were at an event, but your location was elsewhere and unrelated apps (e.g. YouTube) were active.
   - *Impossible overlap:* two distant places at overlapping times.
   - *Clock mismatch:* EXIF time vs. file time beyond a threshold. **Screenshots are exempt**, since they have no EXIF capture time.

**Incremental by design:** after each sync, the engine re-runs only on **"dirty days"**, the days touched by new observations. It deletes and rebuilds that day's generated rows (by `dayKey`), then re-applies saved contradiction resolutions. Cost grows with one day of data, not with all history.

### 5.5 Query + narrative

- **Question parsing.**
  - Relative dates ("last Thursday", "yesterday morning") are parsed **in code**.
  - Keywords are matched through **Room FTS4** against event titles, calendar entries, app names and place labels.
  - No LLM is needed to understand the question.
- **Template narrative (primary).** Built in under 100 ms from the event's graph. Every sentence links to its evidence.
- **Gemma "AI summary" (optional).**
  - Loads in the background after the timeline is already on screen, or behind an "AI summary" button.
  - Gets only the evidence list for the matched events (bounded context, so latency doesn't grow with history) and must cite `[ev:ID]` for every claim.
  - **Citation check:** every cited ID must exist, and every time and place in the text must match a cited item. If the check fails or it takes longer than 20 s, the summary isn't shown.
- **Model delivery:** an "Import AI model" button opens a file picker for the `.task` file, which is copied into app storage **in the background with a progress bar**, so copying 550 MB doesn't freeze the app. No internet is needed. A judge who installs the APK without the model still gets the complete app. For the live demo, the model is copied in ahead of time over `adb`.
- **Backend:** MediaPipe can run on CPU or GPU. GPU can crash on some MediaTek (Mali) phones. Both are benchmarked on Day 2 night. If CPU writes a short summary in about 10–15 s, it's locked to CPU for stability.
- **Evaluation:** about 10 questions with known correct answers, run against the seeded data.

### 5.6 UI / design system

- **Tokens** (`LcColors`, `LcType`, `LcSpacing`, `LcShapes`) and **components**: `EvidenceCard`, `InferenceCard`, `ContradictionBanner`, `ConfidenceBadge`, `TimelineRail`, `SourceChip`, `AskBar`.
- **Visual grammar:**
  - **Evidence:** solid rail, solid border, raw media thumbnail.
  - **Inference:** dashed rail, tinted border, a "Derived from N signals" chip.
  - **Contradiction:** a warning banner with "Pick which is right".
- Screens use only these components, so Figma changes land in tokens and components, not screens.
- **Screens:**
  1. Onboarding and permissions, explaining why each permission is needed. "Start tracking" lives here and in Sources.
  2. Home: Ask bar and recent events
  3. Day timeline
  4. Event reconstruction: evidence and inferred items visually distinct, plus a **mini experience graph** drawn in Compose `Canvas` (evidence → SUPPORTS → event ← CONTRADICTS ← conflict)
  5. "Why?" drawer: source chips, reliability bars, a time-uncertainty indicator, and the provenance chain
  6. Sources: per-source counts, last sync, toggles, "Sync now", "Import AI model", known places
  7. *(Stretch)* Full-screen interactive graph

### 5.7 Datasets

- **Seeded demo data (JSON, synthetic only)**, loaded through a fake ingestor into the **same pipeline**:
  - *Demo Thursday:* the presentation day, with a deliberate GPS gap (presence fill) and a venue mismatch.
  - *A ghost event day:* a calendar "Lab session" while the location is the hostel and YouTube is active.

  Used for development, unit tests, the eval questions, and a "Demo mode" backup.
- **Real Thursday Dec 3:** the developer acts out the example scenario on their own phone:
  - a calendar event, location tracking started, travel to campus
  - open the deck, record audio, take a photo, switch to WhatsApp to share the deck, leave

  The live demo asks *"What happened during my college presentation last Thursday?"* against real data.
- **Repo hygiene:** only synthetic JSON is ever committed. No personal photos, exports or databases.

## 6. Day-by-day plan

| Day | Date | Focus | Done when |
|---|---|---|---|
| 1 | Tue Dec 1 | **Foundation.** Install JDK 21 (ARM64) as the Gradle JDK and get the first build. `git init` + private GitHub repo. Update dependencies. **Strip `INTERNET` with `tools:node="remove"` and check the merged manifest.** Room schema incl. `Edge`, `KnownPlace`, `SyncState`. Design tokens + core components (plain style). Navigation shell. Seeded JSON (both days) + fake ingestor. | App runs on the phone and shows the seeded timeline |
| 2 | Wed Dec 2 | **Ingestion.** Permission onboarding. Ingestors: MediaStore (photos, screenshots, audio, with `setRequireOriginal`), calendar, app usage (`queryEvents`), location tracker (manual foreground service, stay points). Watermarks + `SyncOrchestrator` (runs on "Sync now" and when the app comes back on screen, no WorkManager yet). Sources screen. **Night:** 45-minute Gemma smoke test on CPU and GPU (load time, tokens/s, memory, crashes) to decide whether Gemma stays in. **Start tracking before bed.** | Real phone data lands in the store, and the Gemma decision is made |
| 3 | Thu Dec 3 | **Morning:** act out the demo scenario. **Engine:** align, two-pass clustering, per-modality scoring, inference rules, contradiction rules, graph edges, dirty-day re-runs. Unit tests on seeded data. Event reconstruction screen with the evidence/inference visual grammar. **Evening:** ingest Thursday's real data (UsageStats retention). *Developer: Figma tokens + frames (send tokens earlier if they're ready).* | Example timeline correct on seeded data, real Thursday data captured and stored |
| 4 | Fri Dec 4 | **Ask + explain.** Date parser + FTS keyword match. Template narrative. "Why?" drawer. Contradiction resolution with live confidence recalculation. Mini-graph. Apply Figma tokens, then components. If the smoke test passed: Gemma "AI summary" + citation check + model import. | Ask the question, get an instant cited answer, tap through to evidence |
| 5 | Sat Dec 5 | **Polish + demo.** Finish Figma polish, motion, empty/loading/error states, dark theme. Wrap `SyncOrchestrator` in a WorkManager worker (~20 min). Test with larger data and edge cases. README (architecture, scalability, privacy, limitations). Release APK + merged-manifest check. Demo script incl. the live privacy proof. Record a backup video. | Submission-ready, everything pushed |
| — | Sun Dec 6 | **Submit only.** Make the repo public if required. No new features. | Submitted |

## 7. Checkpoints and cut list

| End of | Must be true | If not, cut |
|---|---|---|
| Day 1 | App builds and shows the seeded timeline on the phone, `INTERNET` absent from the merged manifest | Second seeded day (ghost event) |
| Day 2 | Photos, calendar and app usage are ingested, tracking runs. Gemma go/no-go decided. | Voice notes source. Gemma, if the smoke test failed. |
| Day 3 | Example timeline is correct on seeded data, real Thursday data is stored | Extra contradiction rules (keep venue mismatch) |
| Day 4 | Ask, then get an instant cited answer with a "Why?" drawer | Mini-graph (keep the graph data in the "Why?" drawer). Gemma summary. |
| Day 5 | Release APK, README, backup video, all pushed | Nothing new, polish only |

**Stretch from the start (not scheduled):** full-screen graph, messages (NotificationListener), WhatsApp export importer, voice transcription, in-app recorder.
**Cut order if behind:** Gemma summary → mini-graph → ghost-event rule → voice notes → location tracker (fall back to photo EXIF + calendar locations).
**Never cut:** the evidence/inference distinction, the "Why?" drawer, per-modality confidence, the example query working end to end.

## 8. Safeguards

| Risk | Safeguard |
|---|---|
| A late change breaks the app | Commit every working step. Tag `demo-ready-dayN` each evening. Push daily. |
| Ending a day broken | Rule: the app builds and runs on the phone at the end of every day. |
| Live demo fails | "Demo mode" toggle for the seeded data, plus a pre-recorded backup video. |
| LLM is slow, crashes or hallucinates | Template narrative is the primary path. Gemma is tested on Day 2 night, runs in the background, and must pass the citation check. A 20 s timeout hides it. |
| A dependency re-adds `INTERNET` | `tools:node="remove"` in the manifest. Check the merged manifest on Day 1 and on the release build. |
| Realme kills background work | No 24/7 background reliance. Manual foreground-service tracking, a battery exemption, the app locked in Recents, and a "Sync now" button. |
| UsageStats history expires | Ingest Thursday's events the same evening. They're stored in our own database after that. |
| EXIF GPS comes back empty | `setRequireOriginal` plus a check that camera location tagging is on, done Wednesday. |
| User denies a permission | Every source is optional. The engine works with whatever data is present. |
| Engine changes break the example | Unit tests on the seeded data run before commits. |
| Personal data leaks into the repo | Only synthetic JSON in `assets/`. `.gitignore` excludes databases and exports. |

## 9. Setup before building

- [ ] **PC:** install a native **ARM64 JDK 21** (Microsoft Build of OpenJDK 21) and set it as the Gradle JDK. This fixes the broken path and avoids x64 emulation for builds. Then confirm with a build.
- [ ] **PC:** git, GitHub CLI (signed in) and Android SDK 36 are already installed.
- [ ] **Phone:** turn on Developer options and USB debugging. Turn on "Disable permission monitoring" if installs get blocked. Use a USB data cable.
- [ ] **Phone (by Wed):**
  - Camera → location tags **on**.
  - Settings → Battery → LifeCache → allow background activity.
  - Lock LifeCache in Recents.
- [ ] **AI model (Day 2 night):** Hugging Face account, accept the Gemma license, download Gemma 3 1B int4 (`.task`).
- [ ] **Demo prep (by Thu morning):** calendar event "College presentation", Dec 3, 10:00–11:00, with a location matching a known place. A slide deck on the phone. Tracking started before leaving.
- [ ] **Figma:** tokens + frames by end of Day 3. Tokens (colors, type, radius) earlier if they're ready.

## 10. Open decisions

1. **Messages:** **defer to stretch**. Every review agrees, and "shared document" is covered by the cross-app rule. Developer to confirm.
2. **GitHub repo visibility:** **private until submission**, then public on Dec 6. Every review agrees. Developer to confirm.
3. **Figma timing:** reviewers split (R1: tokens by Day 2; R2: keep Day 3). Default is back to the original agreement: **Day 3**, with tokens welcome earlier.
4. ~~LLM runtime~~ **Resolved:** MediaPipe `tasks-genai`, CPU vs. GPU benchmarked Day 2 night.

## 11. Demo script (3 minutes, draft)

| Time | What's shown | Judging criteria it targets |
|---|---|---|
| 0:00–0:20 | **Privacy proof:** open App Info → Permissions and show there's no network access. One-line pitch: an offline experience graph that never blurs evidence with inference. | Innovation, Impact |
| 0:20–1:10 | **The real question** on real Thursday data. Instant timeline. Point out solid evidence cards (stay point, PowerPoint session, recording, photo) vs. dashed inference cards (presence fill, likely presenting, likely shared document at 58%). Show the AI summary with citations if Gemma passed its test. | Technical, UX |
| 1:10–1:55 | **Provenance:** the mini-graph, then tap an inferred card to open the "Why?" drawer (rule, time uncertainty, per-source confidence breakdown). | Technical, UX |
| 1:55–2:35 | **Live contradiction:** switch to the seeded ghost-event day. The conflict banner shows low confidence. Tap the trusted source and the badge and graph update live. | Innovation, Demo |
| 2:35–3:00 | **Scalability close:** Sources screen with sync watermarks, dirty-day re-runs, offline search, $0 backend. | Scalability |

## 12. Questions for the next review

1. Are the starting reliability weights and the 0.25 contradiction penalty sensible, or will real data make every event look 99%?
2. Does the demo script spend its 3 minutes on the right things?
3. Anything in v2.1 that still looks like a trap for a first-time Android developer?

## 13. Review log

### v2 → v2.1 (Reviewer 2, second round)

| Suggestion | Verdict | Note |
|---|---|---|
| Dirty-day re-runs would erase contradiction resolutions | **Accepted** | Separate `ContradictionResolution` table keyed by a deterministic hash, plus `dayKey` on every generated row. A real bug in v2. |
| `QUERY_ALL_PACKAGES` for app names + category map | **Accepted** | Without it, app-name lookups fail on Android 11+. |
| MediaStore seconds vs. milliseconds; screenshot detection; screenshots exempt from clock-mismatch | **Accepted** | Easy to get wrong and hard to spot later. |
| Coil 3 `coil-compose` is safe offline | **Accepted** | Networking is a separate module we don't add. |
| Benchmark Gemma on CPU and GPU; background model copy with progress | **Accepted** | |
| Defer WorkManager; use one `SyncOrchestrator` first | **Accepted** | Removes a debugging risk from Day 2. The wrapper lands on Day 5. |
| Cap `n` in the per-source formula; stay point = one observation | **Accepted** | Both fixes applied. |
| Concrete reliability weights and a 0.25 penalty | **Accepted as starting values** | Tunable constants, revisited after real Thursday data. |
| Tighten "shared document" to ≤5 min, anchored, 0.58 confidence | **Accepted** | Turns a weak rule into a calibrated, honest one. |
| 3-minute demo script | **Accepted as a draft** | §11. Rehearse and adjust on Day 5. |
| Keep Figma on Day 3 | **Default restored** | Conflicts with R1's earlier advice. The developer decides. |

### v1 → v2

| Suggestion | From | Verdict | Note |
|---|---|---|---|
| Make the experience graph explicit (typed edges + mini-graph) | R2 | **Accepted** | `Edge` table, mini-graph on Day 4. The full-screen graph stays a stretch goal. |
| Per-modality aggregation before noisy-OR | R1, R2 | **Accepted** | Formula in §5.4. |
| Two-pass, anchor-first clustering | R2 | **Accepted** | Makes v1's "calendar anchors" explicit and handles location-less signals. |
| Day 2 overloaded, cut sources | R2 | **Accepted** | Five sources on one shared MediaStore path. Messages, documents and the recorder moved to stretch. |
| Gemma smoke test early | R1, R2 | **Accepted** | Day 2 night, with a go/no-go. |
| Template narrative as the primary path, Gemma async | R1, R2 | **Accepted** | Plus "Import AI model" so judges without the model still get a full app. |
| Local `KnownPlace` table instead of Geocoder | R1, R2 | **Accepted** | Main reason is privacy: Geocoder sends coordinates to Google's servers. |
| Strip `INTERNET` from merged manifest | R2 | **Accepted** | `tools:node="remove"` + manifest checks. |
| `queryEvents()` not `queryUsageStats()`; app names, not files | R1, R2 | **Accepted** | Plus same-evening ingestion because of retention. |
| Foreground-service rules for `targetSdk 36` | R1, R2 | **Accepted** | Manual "Start tracking" toggle. |
| `MediaStore.setRequireOriginal` for EXIF GPS | R1, R2 | **Accepted** | Plus a camera location-tag check. |
| Native ARM64 JDK 21 | R1 | **Accepted** | Confirmed: the PC is a Snapdragon X Plus (ARM64), and Studio's bundled JDK is x64. |
| "Likely shared document" via cross-app sequence | R1, R2 | **Accepted** | As an inference rule, labeled honestly. |
| Watch `MediaStore.Downloads` for exported files | R2 | **Rejected** | Since Android 11, other apps' files in Downloads aren't visible without "All files access". The cross-app rule covers it. |
| Ghost-event contradiction | R2 | **Accepted** | As a second seeded day plus a rule. |
| Interactive contradiction resolution with live confidence | R1, R2 | **Accepted** | Day 4. |
| Visual grammar: solid evidence vs. dashed inference | R2 | **Accepted** | §5.6. |
| Live privacy proof via App Info → Permissions | R2 | **Accepted** | In the demo script. |
| Scalability: watermarks, dirty-day re-runs, FTS, stay points, bounded LLM context, $0 backend | R1, R2 | **Accepted** | All are cheap and also real implementation choices. |
| Figma tokens + 3 cards earlier (Day 2) | R1 | **Proposed** | Needs the developer's agreement (§10). |
| Skip messages entirely vs. NotificationListener + WhatsApp import | R2 vs. R1 | **Deferred** | Moved to stretch. Both options are listed in §5.3. |
| "Restricted settings" applies to USB installs | R1 | **Corrected** | It applies to APKs installed from a file manager or browser, not to `adb`/Android Studio installs. Noted for judges installing the APK. |
| Specific token/s numbers for Gemma on MediaTek | R1, R2 | **Not adopted as fact** | To be measured on Day 2 night. |
