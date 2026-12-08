# My To-Do — Native Android App

A native Android (Kotlin) rebuild of the To-Do List PWA, built specifically
so reminders fire reliably in the background — something a browser-based
PWA cannot fully guarantee on Android, no matter how the notification code
is written. This app talks to the **exact same PHP backend** (`api/api.php`)
the PWA already uses; nothing on the server needs to change.

## Why a native app was needed

Android can freeze, throttle, or kill background web content (and even
background apps) to save battery, especially on Xiaomi/Oppo/Vivo/Samsung
"aggressive battery management" builds. A PWA's service worker has no
reliable way around this. A native app has three real tools instead:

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
   managers can still kill a plain background process, so both re-sync
   today's list and re-arm every alarm on a schedule, independent of the
   AlarmManager entries themselves.

## Project layout

Standard single-module Android Studio project:

```
MyTodoAndroid/
├── app/src/main/java/com/quicknet/mytodo/
│   ├── data/     — TodoDto, Retrofit API, Prefs, Repository (shared backend contract)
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
  signatures ↔ call sites, manifest entries ↔ class names) was manually
  traced and double-checked file-by-file.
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

On first launch, `OnboardingActivity` asks for:
1. **Server address** — the same URL the PWA's backend is installed at
   (e.g. `https://yourdomain.com/todo/todo-app/`).
2. **Battery optimization exemption** — opens Android's own system dialog;
   the app only requests it, Android's UI grants it.
3. **Notifications permission** (Android 13+) and **exact alarms
   permission** (Android 12+) — same pattern, OS dialogs only.

All three can also be revisited later from **Manage → Settings**.

## Feature parity with the PWA

| PWA feature | Android equivalent |
|---|---|
| Voice-typed to-do text | `RecognizerIntent.ACTION_RECOGNIZE_SPEECH` (same underlying Google speech engine) |
| Camera / gallery / video / voice-note attachments | Camera + `FileProvider`, gallery/video pickers, `MediaRecorder` |
| Today list, date/time or manual sort | `RecyclerView` + `ItemTouchHelper` (up/down drag only) |
| Tick → grey/strikethrough → bottom | Same logic, server-driven |
| Postpone with comment | `PostponeDialogFragment` |
| Auto carry-forward, archiving to History | Unchanged — handled entirely server-side, same as the PWA |
| "Common to-dos" copy to day/week/month/year/dates | `TemplatesFragment` + `CopyScopeDialogFragment` |
| Delete by day/week/month/year/everything | `ManageFragment` |
| Per-entry notify toggle, repeating alarm | `AlarmManager.setAlarmClock()`, re-armed on every sync |

## മലയാളത്തിൽ ഒരു ചുരുക്കം

ഈ To-Do PWA, ആൻഡ്രോയിഡിന്റെ ബാക്ക്ഗ്രൗണ്ട് റസ്ട്രിക്ഷൻസ് കാരണം നോട്ടിഫിക്കേഷൻ/അലാറം കൃത്യ
സമയത്ത് വരാതിരിക്കാൻ സാധ്യതയുള്ളതിനാൽ, ഒരു യഥാർത്ഥ നേറ്റീവ് ആൻഡ്രോയിഡ് ആപ്പ് ആയി വീണ്ടും
നിർമ്മിച്ചിരിക്കുന്നു. അതേ PHP ബാക്കെൻഡ് തന്നെ ഉപയോഗിക്കുന്നു — സെർവറിൽ മാറ്റമൊന്നും വേണ്ട.
ഇൻസ്റ്റാൾ ചെയ്യുമ്പോൾ ആപ്പ് "ബാറ്ററി ഫുൾ പെർമിഷൻ" (battery optimization exemption),
നോട്ടിഫിക്കേഷൻ പെർമിഷൻ, എക്സാക്ട് അലാറം പെർമിഷൻ എന്നിവ ചോദിക്കും — ഇവ മൂന്നും അനുവദിച്ചാൽ
റിമൈൻഡറുകൾ കൃത്യസമയത്ത്, ബാക്ക്ഗ്രൗണ്ടിൽ ആയാലും, വരും.

ഈ സാൻഡ്ബോക്സിൽ Android SDK/Gradle ഡൗൺലോഡ് ചെയ്യാൻ നെറ്റ്‌വർക്ക് നിയന്ത്രണം ഉള്ളതിനാൽ, കോഡ്
ഇവിടെ നേരിട്ട് കമ്പൈൽ ചെയ്ത് പരിശോധിക്കാൻ സാധിച്ചിട്ടില്ല. പകരം GitHub-ലേക്ക് പുഷ് ചെയ്ത്,
GitHub Actions വഴി (അവിടെ ഇന്റർനെറ്റ് നിയന്ത്രണമില്ല) APK ബിൽഡ് ചെയ്യുന്ന രീതിയാണ് സ്വീകരിച്ചത്.
