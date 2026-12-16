# Handoff: 04-ui-port

**Agent:** 4 (UI port)
**Date:** 2026-12-16
**Branch / last commit:** port-to-pc @ (see commit)
**Android build status:** green in GitHub Actions via `gradle :androidApp:assembleDebug --no-daemon --stacktrace`; desktop build and shared tests are green via `./gradlew :shared:desktopTest :desktopApp:compileKotlin --no-daemon --stacktrace`. Local Gradle did not run on this device.

## Done

- Moved the shared design system (`Theme.kt`, including `MeguTheme`) to `commonMain`; moved the window background side effect to `PlatformThemeEffects` with Android and desktop implementations. Android edge-to-edge remains in `MainActivity`.
- Added Compose Multiplatform UI, resources, JetBrains navigation/lifecycle, and Coil 3/OkHttp dependencies to the shared module. Versions are pinned without changing Kotlin, AGP, Compose Multiplatform, or the Android BOM.
- Copied the shared `ic_*.xml` vectors except `ic_launcher.xml`, and the shared string XML, into Compose Multiplatform resource locations. Android resources remain in place for existing Android-only code.
- Moved `AppSettings` into `commonMain` because the shared theme reads its observable settings and it only depends on common storage APIs.

## Not done

- The screens remain in `androidMain`; they have not yet been ported or split around platform APIs. `MeguApp` is still Android-only and `desktopApp` still renders its placeholder.
- No `PlayerLauncher` boundary has been implemented; Android player launches still use `PlayerActivity` directly. Desktop player placeholder/dialog and resolved stream URL are not implemented.
- Voice search has not been gated by platform capability. Discord and Downloads remain Android-only and desktop routes are not yet provided.
- Coil imports and image loading have not been migrated to Coil 3. Profile URI/clipboard handling, navigation API migration, desktop insets/back handling, and common UI tests remain outstanding.
- Local Gradle did not run on this device. CI verified Android compilation, desktop compilation, and shared tests. Real desktop window and image rendering still need a human display check.

## How to build and run

Requires JDK 17 and Android SDK (platform 35, build tools, NDK and CMake).

| What | Command |
|---|---|
| Android build | `./gradlew :androidApp:assembleDebug --no-daemon` |
| Desktop tests and compile check | `./gradlew :shared:desktopTest :desktopApp:compileKotlin --no-daemon` |
| Desktop app | `./gradlew :desktopApp:run` |

## Decisions and why

- Kept Android vector/string resources in place while copying shared assets so existing `R.*` users in Android-only player/download/service code continue to resolve.
- Kept `PlatformThemeEffects` as an expect/actual composable boundary so Android can retain its window background color behavior and desktop requires no Android window APIs.

## Gotchas

- The new multiplatform navigation/lifecycle coordinates are present in common dependencies, but existing UI imports and call sites still need migration and CI/runtime confirmation.
- Local compilation was prohibited by the task constraints; the dependency and source-set changes are not locally verified.

## First steps for the next agent

1. Build and run the project and confirm it matches the "How to build and run" section above before changing anything.
2. Check both build workflows for this commit before proceeding; resolve any compatibility issue first.
3. Port the screens into `commonMain` and establish the `PlayerLauncher` boundary described in `briefs/04-ui-port.md`.
