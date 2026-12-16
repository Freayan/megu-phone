# Handoff: 03-data-layer

**Agent:** 3 (Data layer)
**Date:** 2026-12-16
**Branch / last commit:** port-to-pc @ (see commit)
**Android build status:** pending CI. Local Gradle did not run on this device; CI verification is pending/via GitHub Actions.

## Done

- Moved `Repo`, `TvResolver`, `Sync`, `Account`, `MeguHeaders`, `Progress`, `Library`, `AppSettings` and `LoadErrors` into `shared/src/jvmCommonMain/kotlin/com/megu/phone/data/`. This source set is shared by Android and desktop and uses the existing OkHttp dependency.
- Added an expected `NetworkMonitor` API in `commonMain`, retaining Android's `ConnectivityManager` validation, captive portal exclusion, metered check, refresh, Compose-observable state and `init(context)` call. Desktop currently reports connectivity as available; request failures still classify using the shared rules.
- Added `DesktopAppData.init()`, backed by `JsonFileStores(defaultAppDataDir())`; it initializes Progress and the related stores. Existing Android initialization and SharedPreferences file names are unchanged.
- Added desktop JVM tests for JSON store persistence through a store reopen and offline/online failure classification. Existing `commonTest` coverage includes `JsonCompat` and model compatibility.

## Not done

- Local Gradle did not run on this device. Android and desktop CI verification is pending/via GitHub Actions.
- No desktop UI run, live AniList request or manual sign-in was performed. Desktop UI and network acceptance remain later/manual checks.

## How to build and run

Requires JDK 17 and an Android SDK (platform 35, build tools, NDK and CMake as documented in `02-structure.md`).

| What | Command |
|---|---|
| Android build | `./gradlew :androidApp:assembleDebug --no-daemon` |
| Desktop tests and compile check | `./gradlew :shared:desktopTest :desktopApp:compileKotlin --no-daemon` |
| Desktop app | `./gradlew :desktopApp:run` |

Desktop data lives in `%APPDATA%\Megu` on Windows, `~/Library/Application Support/Megu` on macOS, or `$XDG_CONFIG_HOME/Megu` / `~/.config/Megu` on Linux. `MEGU_DATA_DIR` overrides that folder. To test sign-in manually, start the desktop app, open Profile, begin linking, then approve the displayed code at `https://meguanime.com/tv` and return to the app.

## Decisions and why

- Kept OkHttp in `jvmCommonMain`; it already works for Android and desktop, so no networking rewrite was needed.
- Kept the Android `NetworkMonitor.init(context)` entry point and all Android UI call sites unchanged; the shared API exposes only cross-platform connectivity operations.
- Desktop connectivity currently defaults to online because this phase adds no desktop OS network listener; individual request failures remain correctly classified when callers provide connectivity state.
- Kept the existing desktop user-agent implementation unchanged pending the real desktop acceptance check.

## Gotchas

- Desktop `JsonFileStore` keeps login tokens in plaintext JSON files by design. Protect the user's app-data folder accordingly.
- Desktop `NetworkMonitor.online` has no operating-system listener yet; it reports online until a later desktop UX/platform pass adds one.
- Local build verification was unavailable by task constraint; CI must confirm both targets after push.

## First steps for the next agent

1. Build and run the project and confirm it matches the commands above before changing anything.
2. Check the Android and Desktop GitHub Actions runs for this branch head.
3. Continue with the UI port, keeping desktop connectivity feedback in mind.
