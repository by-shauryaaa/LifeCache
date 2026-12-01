# LifeCache: Progress Log

A plain-language running log of what happened, when, and who did it.

**How to add to it:**
- Read the latest entries before you start working.
- When you finish something, add a line under today's date, at the bottom. Start a new `## YYYY-MM-DD (Day)` heading when the date changes.
- Format: `[HH:MM] [WHO] : what you did`. Use the machine clock (IST). Write `≈` before a time you're estimating afterwards.
- Write the body however makes sense: a sentence, a paragraph, or a list. Say what was done, what the result was (worked, failed, numbers, errors), and anything the next person should know.
- If you did something differently from [`GUIDE.md`](GUIDE.md), say so plainly in your entry and why.
- Don't edit or delete earlier entries. If something was wrong, add a new entry saying so.
- Never paste personal data (photos, message text, home coordinates) or secrets.

**Who's who:** add yourself here the first time you log.

| Abbreviation | Who |
|---|---|
| DEV | Developer |
| CC | Claude Code (Opus 5.5) |

---

## 2026-12-01 (Tue)

- **[10:35] [DEV]** : Created the project in Android Studio from the "Empty Activity" Compose template. Package `com.lifecache.app`, AGP 8.13.2, Kotlin 2.0.21, Gradle 8.13, minSdk 29, targetSdk 36. No git repo yet.

- **[≈10:50] [CC]** : Looked over the project. It's the untouched template ("Hello Android") and has never been built. The Compose BOM (`2024.09.00`) is much older than the other libraries and should be updated.

- **[≈11:00] [CC]** : Read the hackathon problem (SNH-AD-05) and proposed the approach:
  - build everything around provenance: every claim traces back to evidence
  - plain-code reconstruction engine, AI only for writing the final answer
  - a seeded demo day, plus acting out the real scenario on Thursday Dec 3
  - a 5-day plan

  The developer confirmed: solo, Realme P3x on Android 16, submission Dec 6 (live demo + GitHub repo), Figma frames later, plus the judging weights.

- **[≈11:10] [CC]** : Checked the dev setup.
  - git 2.51, GitHub CLI 2.102 (signed in), Android SDK platform 36, build-tools 35.0.0 and 36.1.0.
  - No phone connected.
  - The project's Gradle JDK pointed to a missing `Android Studio1\jbr` folder, so it can't build.

- **[11:22] [DEV]** : Android Studio re-pointed the Gradle JDK to `Android Studio2\jbr`, which is JDK 25 (x64). Gradle 8.13 can't run on JDK 25, so the project still won't build. (Spotted later by CC from the file timestamp.)

- **[11:32] [CC]** : Published a private visual explainer, "LifeCache System Map", with three diagrams: the whole system, one Thursday traced through the engine, and how the AI answer is checked. https://claude.ai/artifact/LrTTzJsEMGvXJC9Hkb73RY. An earlier inline diagram didn't render for the developer, so this replaced it.

- **[≈11:40] [CC]** : Wrote `docs/PLAN.md` v1, a self-contained plan for other models to review.

- **[≈11:55] [CC]** : Updated PLAN.md to v2 after two reviews from other models.
  - Accepted: per-source confidence math, an explicit graph, two-pass clustering, a lighter Day 2, testing the AI early, template answers first, a local place table instead of Geocoder, blocking the internet permission, and several Android gotchas.
  - Rejected: watching the Downloads folder, since Android 11+ blocks it.
  - Confirmed the PC is ARM64 (Snapdragon X Plus), and that Android Studio and its bundled JDK are x64 builds running emulated.

- **[12:10] [CC]** : Updated PLAN.md to v2.1 after a second-round review.
  - Conflict resolutions now survive rebuilds.
  - App-name lookup fix, MediaStore seconds vs. milliseconds.
  - Coil 3 confirmed offline-safe, Gemma tested on CPU and GPU, WorkManager pushed to Day 5.
  - Capped scoring with starting weights, a stricter "shared document" rule, and a 3-minute demo script.

- **[≈12:15] [CC]** : Tried to install JDK 21 (ARM64) with winget. The developer stopped it before it ran: they'd only asked whether we could start. **JDK 21 is not installed.** Waiting on the developer to decide how to install it.

- **[12:22] [CC]** : Created `docs/GUIDE.md` (the static build guide with all decisions and Day 1–6 checklists) and a first version of this log.

- **[12:38] [CC]** : Rewrote this log in the simpler format the developer asked for (date, then `[time] [who] : what happened`). Then went through the final external review of GUIDE.md.

- **[12:41] [CC]** : Patched GUIDE.md with the final review and froze it. Nearly everything in the review was right. Main changes:
  - **Protecting Thursday's real data:**
    - The old Day 6 "fresh install" step would have deleted it. Now it's "install the update in place, never uninstall".
    - One signing key for debug and release builds.
    - A database backup to the PC on Thursday night.
  - **Data model:**
    - Observation IDs are now deterministic (needed for saved conflict choices to stick).
    - Demo data re-seeds itself when "last Thursday" changes, so demo mode works on any day.
    - Demo/real split added to known places, conflict choices and search.
    - `dayKey` plus indexes on observations; a proper key on graph edges.
  - **Android 16:**
    - Notification permission for the tracker.
    - Edge-to-edge screens.
    - Detecting "Select photos" partial access.
    - try/catch around photo GPS reads.
    - Closing app sessions that never got a pause event.
    - `LocationManager` instead of Play services.
    - KSP version must match Kotlin.
  - **Schedule:**
    - Removed "start tracking before bed Wednesday". Tracking starts Thursday morning, with a short test walk Wednesday.
    - Day 1 builds only 3 components.
    - The model import screen moved to Day 5. Day 4 Figma covers tokens + 3 cards only.
  - **Verifiable checks:**
    - Exact commands for the no-internet check.
    - Hard go/no-go numbers for Gemma (load ≤ 8 s, summary ≤ 15 s, 3 runs without crash).
    - The 10 evaluation questions run as automated tests.
    - Concrete large-data targets.
  - **Demo & submission:**
    - The internet permission only shows under App Info → Permissions → ⋮ → All permissions, so the privacy proof uses that path (the exact Realme path gets confirmed on Day 1).
    - scrcpy screen mirroring and Do Not Disturb for the demo.
    - README rubric table, MIT license, and a GitHub Release with the APK.

- **[12:41] [CC]** : Locked PLAN.md with a banner at the top saying it's frozen and that GUIDE.md wins where they differ. Planning is done. Next is Day 1, starting with D1.1 (installing JDK 21), which is still waiting on the developer.

- **[12:55] [CC]** : Day 1 setup done (D1.1, D1.2, D1.3). The developer said go.
  - **D1.1 Java:** installed Microsoft OpenJDK **21.0.13** (ARM64) with winget, at `C:\Program Files\Microsoft\jdk-21.0.13.103-hotspot`. Pointed the project's Gradle JDK at it in `.gradle/config.properties` (Android Studio reads this file). For command-line builds, set `JAVA_HOME` to that folder first. If Android Studio ever shows a Gradle JDK error, check Settings → Build Tools → Gradle → Gradle JDK points to this JDK 21.
  - **D1.2 First build:** `./gradlew assembleDebug` → **BUILD SUCCESSFUL in 3m 17s** (first run, with downloads). The debug APK is ~27 MB. One harmless warning: "Unable to strip libandroidx.graphics.path.so".
  - **D1.3 Git + GitHub:**
    - `git init` on branch `main`.
    - `.gitignore` extended to exclude databases, backups, AI model files, keystores and APKs.
    - Added `.gitattributes` so `gradlew` keeps Unix line endings (otherwise it breaks for anyone cloning on Mac/Linux).
    - First commit `e8a76fb`.
    - Private repo created and pushed: https://github.com/by-shauryaaa/LifeCache
  - Left `docs/reviewer_1.md` (a copy of an external review the developer put in docs) **out of git** until the developer says whether it belongs in the repo.
  - Next: D1.4 (dependencies).
