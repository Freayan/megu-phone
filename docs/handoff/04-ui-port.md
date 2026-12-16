# Handoff: 04-ui-port

**Agent:** 4 (UI port)
**Date:** 2026-12-16
**Branch / last commit:** port-to-pc @ (see commit)
**Android build status:** green in GitHub Actions run 49840969993 (`:androidApp:assembleDebug --no-daemon --stacktrace`). Desktop build and shared tests are green in run 49840969982 (`:shared:desktopTest :desktopApp:compileKotlin --no-daemon --stacktrace`). Local Gradle did not run on this device.

## Done

- Ported Home, Search, Details, My List, Profile, Settings, shared components, kits, offline/empty-state screens, quick sheet and navigation out of Android-only sources. The reusable visual layer and platform contracts are in `commonMain`; the screens that call the existing JVM/OkHttp data API are in `jvmCommonMain`, so Android and desktop use the same screen implementations.
- Kept routes `home`, `search`, `mylist`, `downloads`, `profile`, `discord`, and `details/{id}`. Android retains its full existing Discord and Downloads screens and download controls through `actual` implementations. Desktop renders non-crashing unsupported notices and no-op download controls.
- Added `PlayerLauncher` in `shared/src/commonMain/kotlin/com/megu/phone/ui/PlatformUi.kt` with signature `interface PlayerLauncher { fun open(animeId: Int, episode: Int, dub: Boolean) }`, provided to screens by `@Composable expect fun rememberPlayerLauncher(): PlayerLauncher`. The expect declarations are in `shared/src/commonMain/kotlin/com/megu/phone/ui/PlatformUi.kt`; platform actuals are in `shared/src/androidMain/kotlin/com/megu/phone/ui/PlatformUi.android.kt` and `shared/src/desktopMain/kotlin/com/megu/phone/ui/PlatformUi.desktop.kt`. Android `actual` calls `PlayerActivity.start(context, animeId, episode, dub)`; desktop shows a dialog and attempts a `Repo.details` + `TvResolver.resolveAuto` lookup to display the resolved stream URL/result.
- Added platform voice-search helpers and `supportsVoiceSearch`; Android still uses `RecognizerIntent`, while desktop hides the microphone button. Profile uses `LocalUriHandler` and Compose clipboard APIs. Android system-bar/window background behavior stays behind `PlatformThemeEffects` in `shared/src/androidMain/kotlin/com/megu/phone/ui/PlatformThemeEffects.android.kt`; desktop has a no-op actual.
- Migrated shared screen images to Coil 3 `AsyncImage` and shared vectors to Compose Multiplatform `Res.drawable.*`. The singleton image loader uses Coil's OkHttp fetcher with `Repo.client` for the app's existing request headers.
- Wired `desktopApp` startup to `DesktopAppData.init()`, `Sync.pullInBackground()`, and `MeguTheme { DesktopPlayerDialogHost { MeguApp() } }`.

## Not done

- No desktop window, image loading or interaction was manually checked on a display. CI compiles and tests but does not open a desktop window; real rendering still needs a human display check.
- Local Gradle did not run on this device. GitHub Actions verified Android compilation, desktop compilation, and shared tests on commit `8656cb9a4478d2297cb6f086beea7d8fe909a539`.
- No desktop-specific layout or full video player engine was added; those belong to later phases.

## How to build and run

Requires JDK 17 and Android SDK (platform 35, build tools, NDK and CMake).

| What | Command |
|---|---|
| Android build | `./gradlew :androidApp:assembleDebug --no-daemon` |
| Desktop tests and compile check | `./gradlew :shared:desktopTest :desktopApp:compileKotlin --no-daemon` |
| Desktop app | `./gradlew :desktopApp:run` |

## Decisions and why

- Kept screens that directly call `Repo`, `Account`, `Progress` and other JVM/OkHttp data services in `jvmCommonMain`; `commonMain` cannot depend on that child source set. The reusable visual components, settings widgets, theme, Compose resources and platform UI contracts are in `commonMain`. This preserves one screen implementation for Android and desktop without moving the JVM data layer across its platform boundary.
- Kept the player API composable-hosted so Android can capture the current Activity context and desktop can show the temporary lookup dialog.

## Gotchas

- Coil 3 is configured once from the shared app root and uses the shared repository's OkHttp client. Android-only player/download code still retains its Android dependencies and `R` resource references.
- Desktop connectivity still reports online until a later desktop network monitor is added.

## First steps for the next agent

1. Build and run the project and confirm it matches the "How to build and run" section above before changing anything.
2. Check the Desktop and Android Actions runs for this commit.
3. Have a person open the desktop window and verify navigation, image loading and the player debug dialog.
