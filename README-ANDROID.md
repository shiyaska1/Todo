# My To-Do — Native Android App (fully offline)

A native Android (Kotlin) rebuild of the original To-Do List concept — now
fully self-contained on the phone. **There is no server, no PHP backend,
and no network call anywhere in this app.** Every to-do, "common to-do"
template, attachment, and history entry is stored in a local SQLite
database (via Room) that lives entirely on the device. The app needs no
internet connection to work, and nothing it stores is ever sent anywhere.

It was first built against a PHP backend, then rebuilt as a native app
(instead of a PWA) so reminders fire reliably in the background, and was
then converted again to drop the server entirely and run 100% offline —
this file describes that final, offline state.

## Why native, and why offline

Android can freeze, throttle, or kill background web content (and even
background apps) to save battery, especially on Xiaomi/Oppo/Vivo/Samsung
"aggressive battery management" builds. A browser-based PWA's service
worker has no reliable way around this — only a native app has the tools
below. Running fully offline on top of that removes an entire class of
problems (no server to host, no internet dependency, no account/privacy
concerns about where the data goes) at the cost of the data staying on
one phone only (see "What this gives up", below).

1. **`AlarmManager.setAlarmClock()`** — the one alarm-scheduling API that is
   *exempt* from Doze/App Standby throttling, because Android treats the
   app as a real alarm-clock app. It also shows the small alarm-clock icon
   in the status bar as visible proof a reminder is armed.
2. **Battery-optimization exemption** — the literal "allow permission
   battery full" the user asked for, requested via
   `Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` during onboarding
   (and again any time from Settings).
3. **A foreground service + a 15-minute `WorkManager` periodic job**, as a
   double safety net — alarms don't survive reboot, and OEM battery
   managers can still kill a plain background process, so both re-check
   the local database and re-arm every alarm on a schedule, independent of
   the AlarmManager entries themselves. Neither needs, or waits for, a
   network connection.

## What this gives up

Being fully offline and single-device is a deliberate trade-off:

- **No backup off the phone.** If the phone is lost, factory-reset, or the
  app's data is cleared, the to-do data is gone — there is no server copy.
  (Android's own auto-backup, `android:allowBackup="true"`, is left on, so
  a normal phone-to-phone restore via Google's backup service still carries
  the database across — but that's Android's mechanism, not this app's.)
- **No second device / no web view.** This is a one-phone app now; the
  original browser-based version (PWA) is a separate, independent codebase
  and does not share data with this app.

## Project layout

Standard single-module Android Studio project:

```
MyTodoAndroid/
├── app/src/main/java/com/quicknet/mytodo/
│   ├── data/
│   │   ├── local/  — TodoEntity (Room table), TodoDao, AppDatabase
│   │   ├── TodoDto, TodoRepository (the only place that touches the DB), Prefs
│   ├── alarm/    — AlarmScheduler, AlarmReceiver, NotificationActionReceiver, BootReceiver
│   ├── service/  — TodoForegroundService, SyncWorker
│   ├── util/     — DateTimeUtils, BatteryOptimizationHelper, NotificationHelper
│   └── ui/       — MainActivity, OnboardingActivity, SettingsActivity, EditTodoActivity,
│                   TodayFragment, TemplatesFragment, HistoryFragment, ManageFragment, dialogs
├── app/src/main/res/        — layouts, drawables, strings
├── gradle/wrapper/          — Gradle 8.9 wrapper (jar verified against Gradle's own published SHA-256)
├── gradlew / gradlew.bat
└── .github/workflows/build.yml — CI build (see below)
```

## Version choices (and why)

| Component          | Version | Reason |
|---------------------|---------|--------|
| Android Gradle Plugin | 8.7.2 | Stable, well-documented baseline. AGP has since moved to a 9.x line with a new "built-in Kotlin" DSL, but that's unfamiliar territory I can't compile-check here, so I deliberately stayed one generation back on a combination with a long track record. |
| Gradle              | 8.9     | Matches the AGP 8.7.2 compatibility table. |
| Kotlin              | 1.9.24  | Conservative, widely-used. |
| Room (local database) | 2.6.1 | The standard, official Android library for on-device SQLite — a thin, well-tested layer over raw SQLite with compile-time-checked queries (via `kapt`, Room's annotation processor). |
| `compileSdk`/`targetSdk` | 35 | Current stable target. |
| `minSdk`            | 26 (Android 8.0) | Notification Channels require API 26 — targeting below that would mean a second code path with no channel, for a share of real-world devices that is effectively zero in 2026. |

## ⚠️ This project has not been compiled in this environment

The sandbox that generated this code has a network policy that blocks
`dl.google.com` and `repo.maven.apache.org` — the Android SDK and Maven
Central cannot be reached from here, so `./gradlew assembleDebug` cannot be
run locally to verify it compiles. To manage that risk:

- Every API used is a long-established, well-documented one (no bleeding-edge
  APIs, no unfamiliar DSLs).
- Every cross-file reference (view IDs ↔ ViewBinding fields, method
  signatures ↔ call sites, manifest entries ↔ class names, DAO queries ↔
  entity column names) was manually traced and double-checked file-by-file.
- The actual build happens on **GitHub Actions**, which has unrestricted
  internet access — see below.

If a build error does turn up on the first CI run, it will most likely be a
small, mechanical one (an import, a resource name); tell me the error output
and I'll fix it immediately.

## Building

### On GitHub Actions (recommended — this is what CI does automatically)

Every push to `main`/`master`, and manual runs from the **Actions** tab,
trigger `.github/workflows/build.yml`, which:
1. Sets up JDK 17 and the Android SDK.
2. Runs `./gradlew assembleDebug`.
3. Uploads the resulting APK as a downloadable build artifact named
   `mytodo-debug-apk`.

### On your own machine / Android Studio

1. Open the `MyTodoAndroid` folder in Android Studio (it will offer to
   sync Gradle automatically — this downloads the Gradle 8.9 distribution
   and all dependencies the first time).
2. Run ▶ on a device/emulator, or **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

## First-run setup (what the app asks the user for)

On first launch, `OnboardingActivity` explains that the app is fully
offline, then asks for:
1. **Battery optimization exemption** — opens Android's own system dialog;
   the app only requests it, Android's UI grants it.
2. **Notifications permission** (Android 13+) and **exact alarms
   permission** (Android 12+) — same pattern, OS dialogs only.

All three can also be revisited later from **Manage → Settings**.

## Feature list (all local)

| Feature | How it's implemented |
|---|---|
| Voice-typed to-do text | `RecognizerIntent.ACTION_RECOGNIZE_SPEECH` (the device's own speech engine — no network call this app makes itself) |
| Camera / gallery / video / voice-note attachments | Captured via Camera/gallery/video intents and `MediaRecorder`, then copied straight into this app's own private storage (`filesDir/attachments/`) — nothing is ever uploaded |
| Today list, date/time or manual sort | `RecyclerView` + `ItemTouchHelper` (up/down drag only); `TodoRepository` decides default vs. manual-drag ordering when reading from the database |
| Tick → grey/strikethrough → bottom | Local DB status flip + re-read, same visual behavior as before |
| Postpone with comment | `PostponeDialogFragment` |
| Auto carry-forward, archiving to History | Computed locally every time "Today" is opened — any pending to-do dated before today is moved onto today and its carried-forward count is bumped |
| "Common to-dos" copy to day/week/month/year/dates | `TemplatesFragment` + `CopyScopeDialogFragment`, resolved to concrete dates and inserted as new local rows |
| Delete by day/week/month/year/everything | `ManageFragment`, direct SQL deletes scoped by date |
| Per-entry notify toggle, repeating alarm | `AlarmManager.setAlarmClock()`, re-armed from the local database on every sync |

## മലയാളത്തിൽ ഒരു ചുരുക്കം

ഈ To-Do ആപ്പ് ഇപ്പോൾ പൂർണ്ണമായും ഓഫ്‌ലൈൻ ആണ് — സെർവറോ PHP ബാക്കെൻഡോ ഇല്ല, ഇന്റർനെറ്റ്
കണക്ഷൻ ആവശ്യമില്ല. എല്ലാ To-Do, Common To-Do, അറ്റാച്ച്മെന്റ് എന്നിവയും ഈ ഫോണിൽ തന്നെ
ഒരു ലോക്കൽ SQLite ഡാറ്റാബേസിൽ (Room ലൈബ്രറി വഴി) സേവ് ചെയ്യുന്നു. ഒന്നും എവിടേക്കും
അയക്കുന്നില്ല.

ഇൻസ്റ്റാൾ ചെയ്യുമ്പോൾ ആപ്പ് "ബാറ്ററി ഫുൾ പെർമിഷൻ" (battery optimization exemption),
നോട്ടിഫിക്കേഷൻ പെർമിഷൻ, എക്സാക്ട് അലാറം പെർമിഷൻ എന്നിവ ചോദിക്കും — ഇവ മൂന്നും അനുവദിച്ചാൽ
റിമൈൻഡറുകൾ കൃത്യസമയത്ത്, ബാക്ക്ഗ്രൗണ്ടിൽ ആയാലും, വരും.

ശ്രദ്ധിക്കുക: ഡാറ്റ ഈ ഫോണിൽ മാത്രമേ ഉള്ളൂ എന്നതിനാൽ, ഫോൺ നഷ്ടപ്പെട്ടാലോ factory reset
ചെയ്താലോ, ആ ഡാറ്റ തിരിച്ചുകിട്ടില്ല (Google-ന്റെ സ്വന്തം ഫോൺ ബാക്കപ്പ് ഫീച്ചർ ഓൺ ആണെങ്കിൽ
അത് വഴി restore ആകാമെങ്കിലും, അത് ആൻഡ്രോയിഡിന്റെ സിസ്റ്റം ഫീച്ചർ ആണ്, ഈ ആപ്പിന്റെ സ്വന്തം
ബാക്കപ്പ് അല്ല).

ഈ സാൻഡ്ബോക്സിൽ Android SDK/Gradle ഡൗൺലോഡ് ചെയ്യാൻ നെറ്റ്‌വർക്ക് നിയന്ത്രണം ഉള്ളതിനാൽ, കോഡ്
ഇവിടെ നേരിട്ട് കമ്പൈൽ ചെയ്ത് പരിശോധിക്കാൻ സാധിച്ചിട്ടില്ല. പകരം GitHub-ലേക്ക് പുഷ് ചെയ്ത്,
GitHub Actions വഴി (അവിടെ ഇന്റർനെറ്റ് നിയന്ത്രണമില്ല) APK ബിൽഡ് ചെയ്യുന്ന രീതിയാണ് സ്വീകരിച്ചത്.
