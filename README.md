# ScrollStop: free Short-video blocker for Android

ScrollStop blocks **YouTube Shorts, Instagram Reels, Facebook Reels, TikTok** (and optionally
Snapchat Spotlight and Shorts/Reels websites in browsers) on the phone it is installed on,
while the rest of each app keeps working.

* 100% free: no ads, no purchases, no account, no server.
* **No INTERNET permission** (removed explicitly in the manifest, even if a library adds it).
* English (default) and Urdu (RTL, Noto Nastaliq Urdu font bundled).
* Kotlin, Jetpack Compose, Material 3, single activity, MVVM (ViewModel + StateFlow),
  manual DI (`AppContainer` in `ScrollStopApp.kt`), DataStore + Room, WorkManager.

![ScrollStop](docs/feature-graphic.png)

## Download

**[Download the latest APK (Releases)](https://github.com/nadeem0091/ScrollStop/releases/latest)**: Android 8.0 or newer.

1. Download `ScrollStop-x.y.z.apk` on the phone and open it (allow "Install unknown apps" if asked).
2. Open ScrollStop and follow the steps: turn on the Accessibility service, then tap **Allow** on the
   "Keep ScrollStop running" banner so the phone does not put it to sleep.
3. Optional: set a 6-digit parent PIN in Settings. Changing settings or uninstalling then needs the PIN.

If Play Protect says "App blocked", turn off *Scan apps with Play Protect* in the Play Store
for the install, then turn it back on. Sideloaded apps that use Accessibility get this warning.

| Home | App settings | Settings | Stats |
|---|---|---|---|
| ![](docs/screenshot-1-home.png) | ![](docs/screenshot-2-detail.png) | ![](docs/screenshot-3-settings.png) | ![](docs/screenshot-4-stats.png) |

### Features

* Per app: **Always block**, **Daily limit**, **Reduce slowly** (e.g. 15 min allowed, 15 min break), or off.
* Night / study schedule and a self-control cooldown before protection can be turned off.
* Parent mode: 6-digit PIN, uninstall needs the PIN, optional hidden app icon (dial `*#*#7867#*#*` to open).
* Silent blocking: no message, the Short just closes.
* Stats: blocks today, streak, time saved. Everything stays on the phone.

---

## 1. Build

Requirements: Android Studio (bundled JDK 21) and the Android SDK. The build downloads
SDK platform **37.2** automatically (Compose 1.13 needs compileSdk ≥ 37.1).

```bash
# Windows (Git Bash) – use Android Studio's JDK
export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"

./gradlew assembleDebug          # debug APK
./gradlew testDebugUnitTest      # unit tests
./gradlew lintDebug              # lint
./gradlew assembleRelease        # release APK (signed if keystore.properties exists)
./gradlew bundleRelease          # .aab for Google Play
```

Outputs:

| Build | Path |
|---|---|
| Debug APK | `app/build/outputs/apk/debug/app-debug.apk` (package `com.scrollstop.app.debug`) |
| Release APK | `app/build/outputs/apk/release/app-release.apk` (or `app-release-unsigned.apk`) |
| Play bundle | `app/build/outputs/bundle/release/app-release.aab` |

### Release signing

1. Create a keystore once (keep it safe, you need the same one for every update):
   `keytool -genkeypair -v -keystore scrollstop-release.jks -alias scrollstop -keyalg RSA -keysize 2048 -validity 10000`
2. Copy `keystore.properties.example` to `keystore.properties` in the project root and fill in the passwords.
3. `./gradlew assembleRelease` or `bundleRelease`.

`keystore.properties` and `*.jks` are git-ignored.

### Install on a phone

1. On the phone: **Settings → About phone → tap "Build number" 7 times** → Developer options → turn on **USB debugging**.
2. Connect USB, then: `adb install -r app/build/outputs/apk/debug/app-debug.apk`
   (or copy the APK to the phone and open it; allow "Install unknown apps").
3. Open ScrollStop → follow onboarding → **Agree** → **Open Settings** → find ScrollStop →
   switch it ON.
4. **Android 13+ sideloaded apps:** the switch may be grey ("Restricted setting"). Open
   *App info → ⋮ → Allow restricted settings*, then switch it on. (Not needed for Play Store installs.)

---

## 2. Project structure

```
app/src/main/java/com/scrollstop/app/
 ├─ MainActivity.kt, ScrollStopApp.kt (AppContainer = manual DI)
 ├─ ui/            MainViewModel, ScrollStopNavHost (navigation, dialogs)
 │   ├─ onboarding/ permission/ home/ appdetail/ stats/ settings/
 │   ├─ components/ (cards, PIN pad, dialogs)   └─ theme/ (colors, Nastaliq typography)
 ├─ service/       ShortsBlockerService (engine), NodeSnapshot, ScreenDumper (debug)
 ├─ detection/     DetectionRules.kt  ← edit this when apps change, ScreenDetector.kt
 ├─ data/          Models, BlockPolicy (pure decision logic), PrefsRepository (DataStore),
 │                 StatsDatabase (Room), StatsRepository
 ├─ security/      PinManager (SHA-256 + salt, lockout), ScrollStopDeviceAdminReceiver
 └─ util/          ProtectionStatus, Notifier, ProtectionCheck (boot + WorkManager), LocaleHelper
```

### How blocking works

1. `ShortsBlockerService` only receives events from the packages listed in `DetectionRules`
   (set at runtime; `res/xml/accessibility_service_config.xml` holds the same list as a fallback).
2. Checks are throttled to one per 300 ms per package, with a trailing check after a burst.
3. `ScreenDetector` scores the screen with the rules (ids, selected tab, descriptions).
   Only lookups by id/text are used, no full tree walk.
4. `BlockPolicy` decides: ALLOW / ALLOW_COUNTING (daily limit) / BLOCK. Schedules override limits.
5. BLOCK = `GLOBAL_ACTION_BACK`, checked again after 450 ms → Back again → then Home.
   TikTok = `GLOBAL_ACTION_HOME`. A small overlay says "Shorts blocked 🛑". The count goes to Room.
6. Daily-limit time is measured while a short-video screen stays visible (a 5 s tick while
   allowed; gaps > 15 s are not counted). Rows are per date, so limits reset at local midnight.

---

## 3. Updating `DetectionRules.kt` (when YouTube/Instagram change their design)

All rules live in **one file**: `app/src/main/java/com/scrollstop/app/detection/DetectionRules.kt`.
The comments at the top explain the scoring. Short version:

| Signal | Points |
|---|---|
| `playerViewIds`: visible AND at least 60% of the window height | 2 |
| `selectedTabLabels`: tab text/description starts with the label AND is *selected* | 2 |
| `supportViewIds` / `supportDescriptions`: each one visible | 1 |
| `vetoViewIds`: never block when visible | veto |

A screen is blocked when the score ≥ `threshold` (2 by default, 3 for Facebook).

**Find the new ids on a real phone:**

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb logcat -s ScrollStopDump ScrollStop
```

Open the Shorts/Reels screen. The **debug** build prints every visible view id, description,
text and SELECTED flag of the current screen (`ScreenDumper.kt`), plus the score and reasons
for each check (`score=2 [player:reel_recycler]`). Copy the id that is only present in the
short-video player into `playerViewIds`, run the unit tests, install and verify.

Alternatives: `adb shell uiautomator dump /sdcard/ui.xml && adb pull /sdcard/ui.xml`, or Android
Studio → Layout Inspector.

Rules of thumb:
* Never add an id that also appears on the normal video page.
* Prefer **raising the threshold** over adding weak signals. A missed Short is better than a
  blocked normal video.
* After a change, add or adjust a test in `DetectionRulesTest.kt`.

---

## 4. Testing

### Unit tests (`./gradlew testDebugUnitTest`)

* `DetectionRulesTest`: rule matching (Shorts player vs. small shelf, selected tab, Urdu labels,
  Instagram stories veto, Facebook threshold, TikTok, browser URLs, tamper detection).
* `PinManagerTest`: SHA-256 + salt hashing, verification, PIN format, answer normalization, lockout.
* `DailyLimitTest`: Always / Limit / Off decisions, schedule override, midnight-wrapping windows,
  self-control timer, usage accumulator, streak counting.

### Manual test checklist (real phone)

| # | Test | Expected |
|---|---|---|
| 1 | YouTube: play a normal video, rotate to full screen | ✅ keeps playing |
| 2 | YouTube: tap the **Shorts** tab | ✅ goes back, "Shorts blocked 🛑" message |
| 3 | YouTube: open a Short from the home feed shelf | ✅ blocked |
| 4 | YouTube: scroll the home feed past a Shorts shelf | ✅ NOT blocked |
| 5 | Instagram: open DMs, send a message | ✅ works |
| 6 | Instagram: watch stories, scroll the feed, open a profile | ✅ works |
| 7 | Instagram: tap the **Reels** tab / open a Reel | ✅ blocked |
| 8 | Facebook: scroll posts | ✅ works; Reels tab / Reels viewer ✅ blocked |
| 9 | TikTok: open the app | ✅ goes to home screen |
| 10 | Chrome: open `youtube.com/shorts/...` | ✅ goes back |
| 11 | Daily limit 5 min on YouTube: watch Shorts | ✅ allowed ~5 min, then blocked until midnight |
| 12 | Set a PIN, then tap the main switch | ✅ PIN required to turn off |
| 13 | Wrong PIN 5× | ✅ 30-second lockout |
| 14 | Forgot PIN → correct security answer | ✅ can set a new PIN |
| 15 | Self-control on → turn off | ✅ 10-minute countdown, Cancel works instantly |
| 16 | Uninstall protection on → try to uninstall / open ScrollStop's App info | ✅ sent back, PIN asked |
| 17 | Turn the service off in Accessibility settings | ✅ notification + red banner on Home |
| 18 | Restart phone | ✅ service restarts (or reminder notification if Android disabled it) |
| 19 | Switch language Urdu ↔ English | ✅ whole UI switches, RTL in Urdu |
| 20 | Dark mode | ✅ readable |
| 21 | `adb shell dumpsys package com.scrollstop.app \| grep permission` | ✅ no INTERNET |

---

## 5. Known limits

* View ids of other apps are not public and change with updates. The starting rules were
  written from known ids and **must be verified on a real device** (see section 3).
  Facebook in particular exposes almost no ids, so its rules rely on descriptions.
* A determined user with a computer (adb) or Safe Mode can still remove any app. Uninstall
  protection makes casual removal hard, not impossible.
* Some phone makers (Xiaomi, Oppo, Vivo, Huawei) kill accessibility services. The in-app
  "Keep it working" page opens the right settings screens.
