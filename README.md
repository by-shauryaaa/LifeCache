# LifeCache

**An Android app that rebuilds what happened in your day from the traces on your phone, and always shows what is evidence and what is a guess.**

Built for hackathon problem **SNH-AD-05, "LifeCache: Personal Experience"**. Everything runs on the phone. The app has no internet permission.

**[Download the app](https://github.com/by-shauryaaa/LifeCache/releases/latest)** (Android 10 or newer)

## The problem

Your photos, calendar, recordings, location and app activity each hold a piece of your day, but they are stored separately. Answering *"What happened during my college presentation last Thursday?"* means piecing them together yourself.

LifeCache joins them into a timeline of events. For every event you can ask **Why?** and see the evidence behind it, how confident the app is, and where sources disagree.

## Try it

1. Install the APK from [Releases](https://github.com/by-shauryaaa/LifeCache/releases/latest). Android will ask you to allow installing from your browser or file manager.
2. Open it. It starts in **Demo mode**, with eight invented days ending today, so it needs no permissions.
3. Open **Ask** and try *"What happened during my college presentation last Thursday?"*
4. Open the presentation event, then tap a piece of evidence to see **Why?**
5. To use your own data, open **Settings**, turn off Demo mode and allow the sources you want.

## What it does

| Required by the problem | How LifeCache does it |
|---|---|
| Multimodal ingestion | Photos, screenshots, voice recordings, calendar, app usage and location. Each can be switched off. |
| Temporal alignment | Every signal goes onto one timeline, with an estimate of how exact its time is |
| Event clustering | Place visits and calendar slots become anchors, and other signals attach to them |
| Evidence confidence | A score from each source's reliability and how many independent sources agree |
| Missing-event inference | 11 kinds of inference, such as "likely attended" or "likely paid for a ride", each with its reasons |
| Contradiction handling | 4 kinds of conflict. You choose which source is right, and the day is rebuilt. |
| Timeline reconstruction | Each day as a trail or a list, a month calendar, and plain-language answers |

There is also a resizable home screen widget, with a privacy switch that hides your day.

## How it works

```mermaid
flowchart LR
    S["Photos, screenshots, recordings,<br/>calendar, app usage, location"] --> O["Observations<br/>(Room database)"]
    O --> C["Align and cluster"]
    C --> R["Score confidence,<br/>infer, find conflicts"]
    R --> G["Experience graph"]
    G --> U["Timeline, Ask,<br/>Why? and widget"]
    U -- "you settle a conflict" --> R
```

**Evidence or guess?** Direct evidence and inferences are stored as different things and look different: evidence is solid green, inferences are dashed amber, conflicts are red.

**Rules, not a language model.** We tested a small on-device model and it wasn't good enough on our phone. The engine uses named rules instead, so every conclusion can be explained and the same data always gives the same answer.

**Confidence.** Independent sources strengthen each other, using a noisy-OR:

```
per source type:  r = min(0.95, 1 − (1 − reliability) × 0.9^(min(n, 5) − 1))
combined:         confidence = 1 − Π(1 − r)
```

An unresolved conflict lowers the score.

## Privacy

- **No internet permission.** It is removed in [AndroidManifest.xml](app/src/main/AndroidManifest.xml), so Android itself stops the app from connecting. Check it with:
  ```
  aapt2 dump permissions LifeCache-v1.0.apk
  ```
- **No cloud backup.** Your data isn't copied to Google Drive.
- **No real data in this repository.** The demo days and places are invented.

## Performance

Only days with new data are rebuilt, so the cost doesn't grow with your history. On a Realme P3x, 18 real days were rebuilt in 919 ms, about 51 ms a day (measured on 8 December 2026).

## Build it

You need JDK 17 or newer and the Android SDK (API 36).

```
git clone https://github.com/by-shauryaaa/LifeCache.git
cd LifeCache
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

On Windows, use `gradlew.bat`. The 91 unit tests cover the engine, the questions, the demo data and the widget.

| Folder in `app/src/main/java/com/lifecache/app` | What's in it |
|---|---|
| `ingest` | Reads each source |
| `engine` | Clustering, scoring, inference and conflicts |
| `query` | Understands questions and writes answers |
| `data` | Room database and repositories |
| `ui`, `designsystem` | Screens and the shared look |
| `widget` | Home screen widget |

**Built with** Kotlin, Jetpack Compose, Room, Coroutines and Coil. AI coding agents (Claude Code and Antigravity) helped build it; [docs/PROGRESS.md](docs/PROGRESS.md) is the full log.

## Limits

- Location is recorded only while you turn tracking on.
- It knows when a recording or photo was made, but doesn't listen to or look inside it.
- Some phones stop background work, so the widget can be out of date until you open the app.

## License

[MIT](LICENSE). The Manrope font is under the SIL Open Font License, and the icons are Google's Material Symbols (Apache 2.0).
