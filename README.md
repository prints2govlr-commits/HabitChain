# HabitChain: Android habit tracker

A native Android app (Kotlin + Jetpack Compose + Room) inspired by HabitBull's success chains. It adds a colour for each habit, 3-stage tap tracking and financial-style analytics. Everything is stored on the phone and works offline.

## Build the APK

### Option A: Android Studio (recommended)
1. Install [Android Studio](https://developer.android.com/studio). The default setup includes the Android SDK.
2. **File → Open** and select this `HabitChain` folder. Wait for "Gradle sync" to finish. The first sync downloads the libraries and takes a few minutes.
3. Plug in your phone with USB debugging on and press **Run ▶**. Or choose **Build → Build App Bundle(s) / APK(s) → Build APK(s)**. The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

If sync complains about the Java version, open **Settings → Build, Execution, Deployment → Build Tools → Gradle** and set *Gradle JDK* to 17 or 21. If Studio offers to upgrade the Android Gradle Plugin, you can accept or skip it. The pinned versions build as they are.

### Option B: no Android Studio (GitHub builds it for you)
1. Create a GitHub repository and push this folder to it.
2. Open the **Actions** tab. The *Build APK* workflow runs on every push.
3. Download **HabitChain-debug-apk** from the finished run, copy it to your phone and install it. You need to allow "Install unknown apps".

Requirements: minSdk 26 (Android 8.0+), targetSdk 35.

## Architecture

```
app/src/main/java/com/habitchain/tracker/
├── HabitApp.kt              Application: database, repository, notification channel
├── MainActivity.kt          Navigation: Habits · Weekly · Stats tabs, detail, edit
├── data/
│   ├── Entities.kt          Habit (colour, goal type, target days, person, prompts, reminder)
│   │                        Entry (habitId + epochDay → stage 0-3 + note)
│   ├── HabitDao.kt          Room queries (Flows for live UI)
│   ├── AppDatabase.kt       Room database "habitchain.db"
│   └── HabitRepository.kt   Tap cycling (mutex-protected), save/delete
├── domain/
│   ├── Stats.kt             Success/partial/missed, streaks, momentum score, trend,
│   │                        day-of-week, daily & weekly candles
│   └── Samples.kt           Starter habits (+ optional demo history)
├── ui/
│   ├── AppViewModel.kt      State for all screens, export, person filter
│   ├── theme/Theme.kt       Light/dark theme, 12-colour habit palette, stage opacities
│   ├── components/Chain.kt  ChainDay circle, MonthCalendar, WeekChain
│   ├── components/Common.kt Cards, stat tiles, person filter, export menu, note dialog
│   ├── charts/Charts.kt     The six charts, drawn on Compose Canvas (no chart library)
│   └── screens/             Home, EditHabit, HabitDetail, Weekly, Stats
├── notify/                  WorkManager reminders + 9 PM streak-at-risk guard
└── export/Exporter.kt       CSV log and PDF report, shared via the Android share sheet
```

Pattern: a single-activity MVVM app. Room exposes `Flow`s, the ViewModel turns them into `StateFlow`s, and the Compose screens recompose when data changes. The charts are hand-drawn on `Canvas`, so the app has no third-party chart dependency.

## Features and where they live

| Brief | Implementation |
|---|---|
| Unlimited habits, colour per habit | `EditHabitScreen`: 12 named colours (Crimson Red, Amber Yellow, Emerald Green, Royal Blue, Purple, Teal, Orange…) plus a free hue slider, with a live chain preview |
| Accent bar, rings, chains in the habit's colour | `HomeScreen.HabitCard` (left bar), `ChainDay` (circles and connectors), every chart |
| Ongoing / Fixed challenge / Person | Goal-type chips. Challenges offer 21, 25, 30, 40, 66 or 90 days or a custom length, with a countdown and progress bar. Person habits get filter chips on every tab and a "People" summary on Stats |
| 3-stage multi-tap | Tap cycles 0 → 30 % tint → 65 % shade → solid → 0. Only 100 % days join the chain. Missed days show a soft red tint. Long-press opens a dialog to set the exact stage and write a note |
| Stage meanings | Optional labels per habit (e.g. 4 / 8 / 10 pages). They appear in the legend, history, notifications and CSV |
| Daily / Monthly / 90-Day reports | Timeframe chips on the habit dashboard and Stats (plus All time) |
| Detail dashboard | Successful, partial and missed counts with %, current and best streak, full history log with notes |
| 1 Trend line | 7-day rolling average effort (raw daily values in the Daily view) |
| 2 Donut | Successful vs partial vs missed |
| 3 Candlestick | Weekly candles: open = last week's average (baseline), close = this week's average, high = peak day. Daily view: open = yesterday, close = today. Green/red bodies, dashed 100 % target line |
| 4 Heatmap | GitHub-style grid for 90 days or 1 year in shades of the habit colour |
| 5 Day-of-week bars | Sun–Sat average effort, with the strongest and weakest day highlighted |
| 6 Momentum gauge | 0–100 = 50 % × 30-day effort + 30 % × streak (capped at 21 days) + 20 % × 7-day consistency |
| Smart reminders | Per-habit time. The message changes with streak length and today's progress, and no reminder is sent once today is complete. A 9 PM guard warns when a 2+ day streak is at risk |
| Reflection prompts | Per-habit question, shown in the note dialog, the "Today's check-in" button and the reminder |
| Export | Share icon → CSV (every day, including misses, with notes) or PDF (per-habit summary + 90-day heatmap strip) |

## Notes
- Android may delay reminders by a few minutes because WorkManager scheduling is battery-friendly rather than exact.
- Tapping a day before a habit's start date moves the start date back, so you can back-fill history.
- The release build is signed with the debug key so it installs directly. Use your own keystore before publishing to the Play Store.
