# Handoff: 01-recon

**Agent:** 1 (Recon)
**Date:** 2026-12-16
**Branch / last commit:** port-to-pc @ the commit that adds this file. The source commit is `cf0dbeb`.
**Android build status:** NOT VERIFIED. I could not build in my environment (no Android SDK; the Gradle, Maven and Google download hosts were blocked). No build command ran to completion. See "Not done". Intended command: `gradle :app:assembleDebug --no-daemon` (Gradle 8.10.2, JDK 17).

## Done

### 1. Where the source lives
The real source is `project.zip` with `update.zip` laid on top, which is exactly what `.github/workflows/apply-update.yml` builds.

| Item | What it is |
|---|---|
| `project.zip` (48 KB) | The base: v0.3.0, 46 entries. It is the only place with the root Gradle files (`build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`), `app/debug.p12`, `PlayerActivity.kt`, `Placeholders.kt`, `strings.xml` and the player icons. |
| `update.zip` (7.5 MB) | The overlay: v0.11.37, versionCode 73, 72 entries, `app/` only. It holds almost all current code, the Discord SDK `.aar` (7.3 MB) and the C++ bridge. It is the newer of the two and is re-uploaded for every app update (73 commits touch it in the history). Last change: `8f15dbb`, 2026-12-16. |
| `apply-update.yml` | On a push touching `update.zip`, `project.zip` or the workflow itself (any branch), or on manual dispatch: unzip project.zip into `work/`, unzip `-o` update.zip over it (it must have a top-level `app/`), Temurin 17, Gradle 8.10.2 via setup-gradle, `gradle :app:assembleDebug --no-daemon` with the `MEGU_APP_KEY` GitHub secret in the environment. It then publishes the APK as a GitHub Release (tag `phone-<run>`, `--latest`). It never writes to the repo. |
| The 17 files that were tracked | An old v0.5.0 snapshot from an "Apply update" bot commit (`07439ad`, 2026-11-04). They match neither zip and the workflow ignores them. They are now replaced. |

**Source layout now on the branch** (commit `cf0dbeb`: 57 files added, 12 modified, `Account.kt` already identical): the root Gradle files plus `app/` with `src/main/{java,res,cpp}`, `libs/discord_partner_sdk.aar` and `AndroidManifest.xml`.

- Single module `:app`, `rootProject.name = "MeguPhone"`.
- Package `com.megu.phone`: 38 Kotlin files, about 15,300 lines.
- By package: `data` 12 files / 3,966 lines; `ui` 16 / 7,839; `player` 4 / 2,374; `discord` 4 / 1,036; `download` 1 / 34; root 1 / 35.
- Versions: AGP 8.7.3, Kotlin 2.0.21 (+ compose plugin), Compose BOM 2024.10.01, compileSdk/targetSdk 35, minSdk 24, applicationId `com.megu.phone`, versionName `0.11.37`, versionCode 73.
- There are no tests and no Gradle wrapper. `README.md` is one line.
- Not extracted on purpose: `app/debug.p12` (see Decisions).

### 2. Build status
Not verified (see "Not done"). The tree is byte-identical to what the workflow builds from `8f15dbb`, minus the keystore. I could not read the CI results either: the GitHub API refused this session ("access not enabled") and `add_repo` needs a linked GitHub account.

### 3. Android-only API inventory (by file)
Counts are matching lines, from a grep over the source. `Context` means a `Context` is passed around or held.

| File | Android-only APIs |
|---|---|
| `AndroidManifest.xml` | Permissions INTERNET, ACCESS_NETWORK_STATE, FOREGROUND_SERVICE(+DATA_SYNC), POST_NOTIFICATIONS. `<queries>` for RECOGNIZE_SPEECH. MainActivity is portrait-locked and `adjustResize`. PlayerActivity has `supportsPictureInPicture` and `singleTop`. A `dataSync` foreground service. A merged Discord `AuthenticationActivity` with a custom-scheme redirect (`discord-<application id>`). `usesCleartextTraffic=false`. Backup and data-extraction rules. |
| `MainActivity.kt` | `ComponentActivity`, `setContent`, `enableEdgeToEdge`/`SystemBarStyle`. Calls `NetworkMonitor/Progress/MyList/SearchHistory.init(this)` and `Sync.pullInBackground()`. |
| `data/Account.kt` | `SharedPreferences` "megu_account" (tokens, id, name, avatar), `org.json` (10), `android.util.Log`, `Context`. |
| `data/AppSettings.kt` | `SharedPreferences` "megu_settings" (20), `Context`. |
| `data/Library.kt` | `SharedPreferences` (MyList, SearchHistory), `org.json`, `Context`. |
| `data/Progress.kt` | `SharedPreferences` "megu_progress", `org.json`, `Context`. Its `init` also calls `Sync.init`. |
| `data/Sync.kt` | `SharedPreferences` "megu_sync", `org.json` (26), `android.util.Log`, `Context`. |
| `data/Repo.kt` | `org.json` (48), `SystemClock`, `android.os.Build` (the User-Agent string), `BuildConfig`. |
| `data/TvResolver.kt` | `org.json` (15), `android.util.Log`. |
| `data/LoadErrors.kt` | `org.json` (1). |
| `data/MeguHeaders.kt` | `BuildConfig.MEGU_APP_KEY`. |
| `data/NetworkMonitor.kt` | `ConnectivityManager`, `NetworkCapabilities` and its callback, `Context`. |
| `data/Downloads.kt` | `Context`, `SharedPreferences` "megu_downloads", `org.json` (21), Media3 offline (`DownloadManager`, `DownloadService`, `DownloadHelper`, `SimpleCache`, `StandaloneDatabaseProvider`, `CacheDataSource`), `NotificationChannelCompat`, `PendingIntent`, `Intent`, `StatFs`, `R.*`, `filesDir`-style storage. |
| `download/MeguDownloadService.kt` | Foreground `DownloadService` with a notification, `R.*`. |
| `discord/DiscordPresence.kt` | JNI (`external fun`, `System.loadLibrary`), `Activity` binding, `android.util.Log`. |
| `discord/DiscordAuth.kt` | `AndroidKeyStore` + `javax.crypto` (token store), `SharedPreferences` "megu_discord_auth", `Context` (19), `Activity`, `Log`, Custom Tab login. |
| `discord/LivePresence.kt` | `Activity`, `Log`, `android.os`. |
| `cpp/megu_discord.cpp` + `CMakeLists.txt` | JNI bridge to the Discord Social SDK; the SDK's ARM `.so` files only (arm64-v8a, armeabi-v7a). |
| `player/PlayerActivity.kt` | `ComponentActivity`, Intent extras (`anime_id`, `episode`, `dub`), `onUserLeaveHint`, `onPictureInPictureModeChanged`, `enableEdgeToEdge`, display-cutout mode, lifecycle callbacks (`onPause` saves progress; `onStop`/`onDestroy` release). |
| `player/PlayerController.kt` | ExoPlayer, an `Activity` reference, `FLAG_KEEP_SCREEN_ON`, `requestedOrientation`, an orientation listener, `enterPictureInPictureMode`, immersive system bars, `SystemClock`. |
| `player/PlayerUi.kt` | `SurfaceView` + `AspectRatioFrameLayout` + Media3 `SubtitleView`/`CaptionStyleCompat` through `AndroidView`, window/system-UI calls (9), `R.drawable` icons (8). |
| `player/MeguRetryPolicy.kt` | Media3 only. |
| `ui/Nav.kt` | `androidx.navigation` (`NavHost`, string routes), window insets, `R.*`. |
| `ui/Theme.kt` | `LocalView` + `SideEffect` that sets system-bar styling, `Context`. |
| `ui/SearchScreen.kt` | `RecognizerIntent.ACTION_RECOGNIZE_SPEECH` through an ActivityResult launcher (voice search), IME/keyboard APIs, `R.*`. |
| `ui/ProfileScreen.kt` | `ClipboardManager`/`ClipData`, `Intent.ACTION_VIEW` to open links, `Context`. |
| `ui/DiscordScreen.kt` | `Intent.ACTION_VIEW`, `Context`, `Activity`. |
| `ui/DownloadControls.kt` | POST_NOTIFICATIONS check (`ContextCompat.checkSelfPermission`) and an ActivityResult permission launcher, `SharedPreferences`. |
| `ui/DetailsScreen.kt`, `ui/HomeScreen.kt` | `LifecycleEventEffect(ON_RESUME)`, `Context`/`Activity`, Coil, `R.*`. |
| Other `ui/*.kt` (Components, DownloadsScreen, MyListScreen, OfflineScreens, QuickSheet, SettingsSection, Kit, Placeholders) | `R.drawable/R.string` + `painterResource` (14 UI files in total), Coil `AsyncImage` (8 files), insets, `Context`. |
| `res/` | Vector-drawable XML icons (`ic_*.xml`), `Theme.Megu` in `themes.xml`, strings (`app_name` only, plus `downloads_strings.xml`), `backup_rules.xml`, `data_extraction_rules.xml`. The launcher icon is a vector drawable (`ic_launcher.xml`). There are no PNG, ICO or mipmap assets. |

Only `data/Models.kt` has no Android-only hits, so it is the one file that could go to `commonMain` untouched.

### 4. Video player findings
- **Library:** AndroidX Media3 ExoPlayer 1.5.1 (`exoplayer`, `-hls`, `-dash`, `-ui`, `-datasource-okhttp`). `PlayerActivity` hosts the `PlayerScreen` composable (`PlayerUi.kt`), driven by `PlayerController`, which owns the `ExoPlayer`. The controls are custom Compose UI; only the video surface and subtitle layer use Android views.
- **Setup (shared by both modes):**
  - `MeguRetryPolicy`: 6 retries per load, with a flat 500 ms delay after HTTP 429 or any 5xx.
  - `DefaultLoadControl` buffers: 15 s min, 50 s max, 1 s to start, 1.5 s to resume after running dry.
  - Seek increments of 10 s, `handleAudioBecomingNoisy`, audio attributes USAGE_MEDIA / content type MOVIE with audio focus.
- **Normal mode:** `DefaultDataSource` over OkHttp (`Repo.playerClient`: its own dispatcher, 15 s read timeout).
- **"Experimental video player" setting (`tvMode`):** plain `DefaultHttpDataSource` (15 s connect, 15 s read, cross-protocol redirects), `SeekParameters.PREVIOUS_SYNC`, and the stream finder `TvResolver`, which copies the TV app. The mode is fixed when the screen opens.
- **Stream formats:**
  - HLS (`.m3u8`) is the default.
  - Progressive MP4 when the URL-decoded link contains `.mp4` and not `.m3u8`.
  - DASH (`.mpd`) is only recognized in the normal path.
  - Subtitles are side-loaded text tracks: WebVTT by default, plus SRT and SSA/ASS in the normal path. TV mode forces WebVTT and sends subtitle files through `meguanime.com/api/sub?u=…`.
  - The API also returns intro and outro windows in seconds (skip buttons) and a "hardsub" flag.
- **Expiring signed links:**
  - Requested at play time and never cached (`httpGet(..., noCache=true)`).
  - Normal route: `GET https://meguanime.com/api/stream?ani=<AniList id>&ep=<n>[&lang=dub]`. Fallback: `/api/dub?al=&ep=` for dub, `/api/anikoto?al=&ep=` for sub. The whole lookup has a 20 s budget.
  - The JSON is either `{providers:[{id,label,hard,source,tracks,intro,outro}]}` or a single `{source,tracks,intro,outro,server}`.
  - TV mode: `https://meguanime.com/api/<source>?al=&ep=&lang=` over about 30 named sources in an "Auto" order, plus `cdn.meguanime.com/aa`. It uses its own HTTP client with User-Agent `MeguAnimesTV`, a 28 s limit per lookup and a blocked-hosts list. It also reports play/freeze counts via `POST /api/src-stat`.
  - Expiry and error recovery:
    - On a player error: 3 retries. The first re-resolves a fresh link on the same server; later ones move to the next server.
    - Stall watchdog: after 15 s of buffering it fetches a fresh link, then moves servers, and gives up after 4 stalls in 90 s.
    - TV mode has its own freeze watchdog.
- **Request identity:**
  - The `MeguHeaders` interceptor adds `X-Megu-App: <BuildConfig.MEGU_APP_KEY>` to meguanime.com requests, and, when "Site compatibility mode" is on (default on), also Origin, Referer, Sec-Fetch-* and Accept-Language.
  - The User-Agent to the site is built from `android.os.Build` plus the app version; video hosts get the plain Android agent.
- **Progress and resume:**
  - A 250 ms ticker updates the position. `PlayerController.saveProgress()` runs every 20 ticks (about 5 s) while playing, and on pause, stop, release, episode change and end.
  - `Progress.record(...)` ignores positions under 5 s. At 93% or more it marks the episode watched and queues the next one. Otherwise it stores `"pos,dur"` under `pos:<profile>:<id>:<ep>:<sub|dub>` in `megu_progress`, updates "continue watching" and calls `Sync.pushProgress`, which writes to Supabase REST.
  - Resume: `Progress.positionFor(...)` at load, applied only if more than 5 s.
  - Finished downloads play offline from Media3's cache (`playOffline`) with no stream lookup.

### 5. Dependencies and desktop equivalents
| Dependency (version) | Used for | Desktop / multiplatform equivalent |
|---|---|---|
| Compose BOM 2024.10.01: `ui`, `ui-graphics`, `material3`, `material-icons-core` | All UI | Yes: Compose Multiplatform has ui, foundation and material3. Icons: check the `material-icons-core` artifact version. |
| `activity-compose` 1.9.3, `core-ktx` 1.15.0 | Activities, edge-to-edge, ActivityResult | No. Android-only; desktop uses `application { Window { } }`. |
| `lifecycle-runtime-compose` 2.8.7 | `LifecycleEventEffect` (Home, Details) | Yes: JetBrains multiplatform lifecycle. |
| `navigation-compose` 2.8.4 | `NavHost`, string routes | Yes: JetBrains multiplatform navigation-compose. |
| `kotlinx-coroutines-android` 1.9.0 | Coroutines | `coroutines-core` + `-swing` on desktop. |
| OkHttp 4.12.0 | All HTTP | Runs unchanged on desktop JVM. Ktor is an option if the data layer goes to `commonMain`. |
| Coil `coil-compose` 2.7.0 | Image loading (`AsyncImage`, 8 UI files) | Android-only at this version. Coil 3 is multiplatform; verify it. |
| Media3 1.5.1 (`exoplayer`, `-hls`, `-dash`, `-ui`, `-datasource-okhttp`, offline `DownloadManager`) | Playback and downloads | No desktop equivalent. Agent 5 must choose (for example vlcj/libVLC, JavaFX media, or a web view). Offline downloads need their own design. |
| `discord_partner_sdk.aar` (local file) + C++ JNI bridge (CMake, NDK 27.3.13750724) | Discord Rich Presence and login | Android ARM only; no code reuse. Desktop would need Discord's desktop SDK or an IPC presence library, or the feature is dropped. |
| `androidx.browser` 1.8.0 | Custom Tab for Discord login | `java.awt.Desktop.browse` on desktop. |
| Android framework (no Gradle entry): `org.json`, `SharedPreferences`, `AndroidKeyStore`, `ConnectivityManager`, `Log` | Data layer | `org.json:json` or kotlinx.serialization; a multiplatform settings store; an OS credential store; connectivity polling; a logger. |

### 6. Risks for the port
- **Signing keystore in the repo:** `app/debug.p12` sits inside `project.zip` (committed). Its passwords are hard-coded in `app/build.gradle.kts` (lines 70 and 72; values not copied here). Anyone with the repo can sign an APK that installs over the owner's app. I could not check whether the repo is public.
- **Hardcoded backend key:** the Supabase URL and a `sb_publishable_` client key are in `data/Account.kt` (lines 59 and 62). The key was already tracked before my work. It is public by design, so Supabase row-level security is what protects the data. Value not copied.
- **`MEGU_APP_KEY`:** read from the build environment (the GitHub secret of the same name) into `BuildConfig`. It is empty if unset, in which case the header is not sent. How a desktop build identifies itself to meguanime.com is not mine to decide (see Gotchas).
- **Release side effect:** `apply-update.yml` has no branch filter and publishes a `--latest` GitHub Release. Any push to `port-to-pc` that touches `update.zip`, `project.zip` or the workflow triggers a build and a release.
- **Vendor binary:** the 7.3 MB Discord `.aar` is now in the tree and still inside `update.zip`.
- **Android-only assets:** vector drawables and the Android theme. There is no ICO/PNG for a Windows installer.

## Not done
- **Task 3, confirming the Android build.** Blocked, not guessed. There is no Android SDK here, and the session's network policy returned HTTP 403 for `services.gradle.org`, `plugins.gradle.org`, `repo.maven.apache.org` and `dl.google.com`, so Gradle cannot download anything. I did not try workarounds. The GitHub API was also unavailable, so I could not read the latest CI run either. Result: the Android build is neither confirmed green nor known to be broken. I changed no code, so nothing here should break the build that CI produces from the zips.
- Everything else in the brief is done.

## How to build and run

**Android (not run by me):**
1. Install JDK 17, Gradle 8.10.2 (there is no wrapper) and the Android SDK (platform 35, build tools, NDK `27.3.13750724`, CMake).
2. One time, extract the signing key from the zip into a gitignored path: `unzip -j project.zip app/debug.p12 -d app/`. `build.gradle.kts` points the debug signing config at that file.
3. Optional: set `MEGU_APP_KEY` in the environment. Without it the app builds, but the `X-Megu-App` header is not sent.
4. From the repo root: `gradle :app:assembleDebug --no-daemon`. The APK should land at `app/build/outputs/apk/debug/app-debug.apk`.
5. The build needs these hosts reachable: `services.gradle.org`, `plugins.gradle.org`, `repo.maven.apache.org`, `dl.google.com`.

**Desktop:** does not exist yet (Agent 2 creates the target).

**CI today:** it builds the zips, not the tree. A push to `main` that changes `update.zip` is what makes a phone APK.

## Decisions and why
- **Source = project.zip + update.zip merged, update.zip winning.** This is what CI builds. Rejected: keeping the 0.5.0 tracked files (stale), and using update.zip alone (it lacks the root Gradle files, `PlayerActivity.kt`, `Placeholders.kt`, strings and icons).
- **Zips and workflow left untouched and kept.** Rejected: deleting them. A deletion pushed to this branch would trigger the workflow, which would then fail on "project.zip is missing", and the owner's phone-update flow on `main` still depends on them. Until the owner decides otherwise, they stay the build source for phone releases.
- **`app/debug.p12` not extracted.** The brief says not to copy committed secrets. `.gitignore` now blocks `*.p12`, `*.jks` and `*.keystore`, plus build output. Rejected: committing it (it makes the key easy to find), and changing the signing config (it would change how the owner's builds install over each other).
- **No Gradle wrapper added.** CI uses an installed Gradle 8.10.2, and I could not test a wrapper here. Agent 2 can add one with the version catalog.
- **Build files copied byte for byte.** No code, version or dependency changes.

## Gotchas
- **Do not touch these three paths on `port-to-pc`** (a push or manual dispatch publishes a "Phone build" release with `--latest`): `update.zip`, `project.zip`, `.github/workflows/apply-update.yml`. CI changes belong to Agent 7.
- **The module must stay named `app` inside the zips.** The workflow overlays `app/` from update.zip, runs `:app:assembleDebug` and reads `app/build.gradle.kts` and `app/build/outputs/apk/debug/app-debug.apk`. Renaming the module in the tree does not break the zip build, but it makes the tree and the phone flow diverge.
- **Tree and zips will drift.** New phone updates are uploaded to `update.zip` on `main`; nothing copies them into this tree. This tree is a snapshot of `8f15dbb`.
- **Root Gradle files come from the v0.3.0 base** (AGP 8.7.3, Kotlin 2.0.21, `FAIL_ON_PROJECT_REPOS`). Keep these versions in the catalog unless there is a reason to change them.
- **Settings are stored in SharedPreferences files** whose names are the contract for existing data: `megu_account`, `megu_settings`, `megu_progress`, `megu_sync`, `megu_downloads`, `megu_discord_auth`, plus ExoPlayer's `exoplayer_internal.db`. The backup rules deliberately exclude the account, downloads and Discord files.
- **`init(context)` singletons.** `MainActivity` initializes `NetworkMonitor`, `Progress` (which also initializes `Sync`), `MyList` and `SearchHistory`, then calls `Sync.pullInBackground()`. `MyList` and `SearchHistory` live in `data/Library.kt`.
- **The Android app is portrait-locked** (`MainActivity`) and the player is a separate Activity. Both need a desktop equivalent in Agents 4 and 6.
- **Owner decisions needed** (I did not guess):
  1. The debug key: keep, rotate, or untrack it from history.
  2. How phone updates reach `port-to-pc` (or whether the branch simply merges later).
  3. How the desktop app identifies itself to meguanime.com: the `X-Megu-App` key, the User-Agent, and Site compatibility mode.
  4. Whether Discord Rich Presence is in scope for desktop.
  5. Which hosts the build environment may reach, or whether builds should run on CI instead.
- **Security note:** the GitHub token for this session was used only through a per-command header. It is not in the repo, in `.git/config`, or in this file. Treat it as exposed in the chat and revoke it when done.

## First steps for the next agent
1. Build and run the project and confirm it matches "How to build and run" above before changing anything. I could not, so you are the first to try. If your environment also cannot reach the build hosts, stop and ask the owner (rule 8). To get a baseline meanwhile, read the latest "Build MeguAnimes" run on `main` in the GitHub Actions tab.
2. Extract the keystore as described. Never commit it.
3. Choose the module layout (your brief). If you rename `app`, record the effect on the phone flow under "Decisions and why".
4. Keep the three workflow paths untouched; note under "Gotchas" anything the new layout would break in the workflow (brief item 6).
5. Move files only. Start with `data/Models.kt`, the one file with no Android-only hits; everything else stays in `androidMain` until Agents 3 and 4.

## Addendum (2026-12-16, added after the handoff above)
A build-only CI workflow now exists: `.github/workflows/android-build.yml` ("Android build check").

- It runs on every push to `port-to-pc` that changes more than docs, and on manual dispatch. It builds the tree with `gradle :app:assembleDebug --no-daemon` (JDK 17, Gradle 8.10.2) on GitHub's servers, so it does not need the hosts that were blocked for me.
- It extracts the debug key from `project.zip` on the build machine only, publishes no release, uploads no APK and uses no secrets (the app builds without `MEGU_APP_KEY`).
- Its first run on the current tree is the baseline for "does Android build?". I could not read that result. Treat it as unknown until you or the owner have seen it. If it is red, record the failure text under "Not done" and do not guess a fix beyond what the build needs.
- If you rename the Android module, change `GRADLE_TASK` and `KEYSTORE_DIR` at the top of that workflow in the same commit.
- This replaces "CI today: it builds the zips, not the tree" for checking the tree. The phone-update flow (`apply-update.yml`) is unchanged and still builds the zips.
- The README now has the matching rules (3, 8 and 9).
