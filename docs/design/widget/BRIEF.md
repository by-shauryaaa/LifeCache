# Build brief: LifeCache home screen widget (Option A: Sky)

For Antigravity (AGY). The DEV chose this design on 2026-12-08.

**Look:** [sky.png](sky.png) is the target: six states, each at 4×2, 2×2 and 4×4. Exact sizes and colours are in [project/Main.dc.html](project/Main.dc.html) (1 px = 1 dp). Ignore options B and C.

## Before you start

1. Read the latest entries in `docs/PROGRESS.md`. Never edit `docs/GUIDE.md`.
2. Run `git status`. This brief was written while a lot of work was uncommitted, some of it still changing. **Don't start until the DEV says that work is finished and committed.** Never discard or overwrite changes you didn't make.
3. Don't commit, push or install on the phone unless the DEV says so. Back up the database before any install, as earlier log entries did. Never uninstall the app: that wipes real data.

## Hard rules

- No network: the merged manifest must still have no `INTERNET` permission.
- **Use plain `AppWidgetProvider` + `RemoteViews`, not Glance.** Glance runs its updates through WorkManager, which Realme UI may kill, and adds dependencies. The layout is mostly one drawn bitmap anyway. Add no libraries.
- Don't change the engine, database schema, or existing screens beyond the edits listed below.
- The widget never shows guesses or conflicts.

## 1. Which state to show

Put this in a pure function in `widget/WidgetState.kt` (plain data in, plain data out, no Android types) so it can be unit tested. Check in this order:

| # | State | When | Pill | Title | Second line | Tap opens |
|---|---|---|---|---|---|---|
| 1 | Hidden | new `hideWidget` setting is on | lock icon, "Private" | Your day is hidden | Tap to open | Home |
| 2 | Now | `currentPlace` is not null | mint, dot, "Now" | At {label}, or "At an unnamed place" | Since {HH:mm} | today |
| 3 | Nothing yet | no days | "Welcome" | Start your first day | Tap to allow access | Sources |
| 4 | Not updated today | newest day is before today | sync icon, `relativeDay(date)` | newest moment | Tap to catch up | Home (opening the app syncs) |
| 5 | Latest | anything else | "Latest" | newest moment | {start} to {end} | today |

- In states 4 and 5, if the day has no usable moment, the title is `relativeDay(date)`.
- In Demo mode with no days yet, show "Loading" and open Home instead of state 3.
- In Demo mode, add "Demo" to the pill ("Now, demo"), so made-up data is never passed off as real. Demo mode is **on** by default.
- Show "Since 14:05", never "over an hour": the widget isn't redrawn every minute.
- The mockup's "Now, dark mode" row is state 2 at night, not a separate state.

## 2. Data

Get everything from `(applicationContext as LifeCacheApp).container`, using `.first()` on the flows:

- `timelineRepository.days`, `.currentPlace`, `.places`, `.openConflicts`, `.dayGraph(dayKey)`
- `settings.demoMode`
- `momentsOf(day, labels, conflicts)` in `ui/screens/Moments.kt`: newest first. Keep only `kind == Tone.RECORDED && time <= now`.
- `bestImages(day.observations).take(2)`: the stamps.
- The 4×4 list is the next three moments, skipping the one used as the title.

**When Hidden, don't read days, places or photos at all.** Real titles must never reach the `RemoteViews`, including content descriptions.

## 3. Sizes

Choose by the size actually given, in dp: height ≥ 280 and width ≥ 280 → **large**; otherwise width ≥ 280 → **wide**; otherwise **small**.

| | Small (2×2) | Wide (4×2) | Large (4×4) |
|---|---|---|---|
| Stamps | 1 | 2 | 2 |
| Ask | none | blue 48 dp circle, bottom right | full-width "Ask about your days" bar, 44 dp |
| Moments | none | none | 3 rows: time, green dot on a line, title |

- "Nothing yet": wide has a mint arrow instead of Ask; large has one sentence and a blue "Allow access" button. Both go to Sources.
- "Hidden": lock stamps, and grey bars instead of the rows. Ask still works.
- Titles: up to 2 lines, then an ellipsis. Rows: 1 line.
- Android 12+ (API 31): read `OPTION_APPWIDGET_SIZES`, build one `RemoteViews` per size, and pass `RemoteViews(Map<SizeF, RemoteViews>)`. Older: use `OPTION_APPWIDGET_MIN_WIDTH` × `MAX_HEIGHT`. Rebuild in `onAppWidgetOptionsChanged`.

`res/xml/widget_info.xml`: min and min-resize 110×110 dp, target 4×2 cells, `resizeMode="horizontal|vertical"`, `updatePeriodMillis="1800000"` (30 minutes, the shortest Android allows), home screen only, plus a preview image (don't use real personal data in it).

## 4. Drawing

- **One background bitmap per size** (sky, hills and tilted stamps), drawn on an `android.graphics.Canvas` at the exact widget size, so nothing stretches. Draw the rounded corners (26 dp) into it. On large it fills the top 168 dp, with only the top corners rounded.
- **Text, pill, rows and buttons are real views** in XML layouts (`widget_small/wide/large.xml`), using only views `RemoteViews` supports. They use the phone's system font, as planned.
- Cap drawing at 2 px per dp, and load photos at stamp size. `RemoteViews` fails if its bitmaps get too big.
- **Sky:** colours from the existing `Sky` enum, `Sky.at(hour)`: morning, afternoon, evening, night. Get the hill shapes from `scene()` in [build.mjs](build.mjs), not Home's, which has different proportions. The front hill must stay behind all white text.
- **Stamps:** paper `#EBD9A9`, holes punched along all four edges. Copy the hole spacing from `holes()` in `Thumbnail.kt`.
- **Photos:** `content://` URIs → `contentResolver.loadThumbnail(...)`, inside `runCatching` (photo deleted, or permission removed). Demo URIs like `seed:coffee/…` → the `DEMO_PICTURES` map in `Thumbnail.kt` (make it `internal`). No photo → a date stamp, as on Home.
- **Large lower half:** follows the system light/dark theme through `values/` and `values-night/` colours. The sky follows the clock, not the theme.

## 5. Taps

- `MainActivity`: set `launchMode="singleTop"`, handle the intent in `onCreate` (only when `savedInstanceState == null`) and in `onNewIntent`, and pass a one-time destination to `AppNavHost`.
- The activity is exported, so **accept only a fixed list**: Home, Ask, Sources, or a day whose key parses with `LocalDate.parse`. Never navigate to a raw route string from an intent.
- Keep Home at the bottom of the back stack.
- `PendingIntent`s: `FLAG_IMMUTABLE | FLAG_UPDATE_CURRENT`, with a different request code per destination, or they overwrite each other.
- Rows open the same place as the main area. Add content descriptions to everything tappable.

## 6. When it refreshes

One entry point, `LifeCacheWidget.refresh(context)`, which does nothing when no widget is placed. Call it:

- from `onUpdate` and `onAppWidgetOptionsChanged`, with `goAsync()`, always calling `finish()`, and giving up after 8 seconds
- in `MainActivity.onResume`, after `syncNow()` finishes and after `ensureSeeded()` finishes
- in `MainActivity.onStop`, which covers anything changed in the app
- in `LocationTrackerService`, after the rebuild in `stopTracking()`, and from `onLocationChanged` after the insert, at most once every 10 minutes

If building the widget fails, log it and leave the last version up. Never crash the app.

## 7. Privacy switch

Add `hideWidget` to `AppSettings`, the same way as `simpleDay`, default **off**. On the Sources screen, under Demo mode, add a `PlainRow` with an `LcSwitch`: title "Hide widget details", subtitle "Covers your day on the home screen". Flipping it refreshes the widget immediately.

## Done when

- [ ] `./gradlew assembleDebug testDebugUnitTest` passes (`gradlew.bat` on Windows), with every existing test still passing.
- [ ] New unit tests cover: every state, the order of the checks, guesses, conflicts and future events left out, Hidden containing no real data, and the size choice.
- [ ] No `INTERNET` in the APK: `apkanalyzer manifest permissions app/build/outputs/apk/debug/app-debug.apk`
- [ ] On the Realme P3x, once the DEV allows the install:
  - [ ] resizing between 2×2, 4×2 and 4×4 matches `sky.png`, with no stretching or cut-off text
  - [ ] light and dark theme, and Demo mode on and off
  - [ ] Ask, the main area and "Allow access" open the right screen, with the app closed and already open
  - [ ] the privacy switch hides everything straight away
  - [ ] swiping the app away leaves the widget showing
- [ ] Logged in `docs/PROGRESS.md` as `[HH:MM] [AGY] :`, saying what was and wasn't checked on the phone.

**If time runs short,** build in this order: wide with states 2 to 5, taps, Hidden, small, large. Drop large first. Don't ship without Hidden.
