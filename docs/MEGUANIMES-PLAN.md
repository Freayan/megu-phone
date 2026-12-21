# MeguAnimes: architecture, decisions and migration plan

**Current implementation status:** [`docs/MEGUANIMES-PROGRESS.md`](MEGUANIMES-PROGRESS.md). This guide records the original migration decisions and technical approach; dated implementation records and the current build status are maintained in the progress document.

> The migration began on the historical branch `bitchord-full`; active development now takes place on `MeguPhone-modern`. Historical branch and tag names remain in Git history as technical identifiers. Work only on `MeguPhone-modern`, and do not modify `main` unless the owner explicitly authorizes it.

## 1. What the owner wants

The requirements recorded during the original migration were:

- MeguAnimes uses the inherited application architecture for screens, navigation, animations, theme, player, settings, haptics and widgets. Adapt those components closely while keeping MeguAnimes' anime services and product identity.
- "It should keep backend": the Megu backend (meguanime.com account, sync, library, progress, downloads) stays.
- The original migration brought the inherited codebase across as a complete foundation rather than recreating its architecture piece by piece.
- Licence and branding were left to the assistant to decide (section 2).
- Music features inherited from the original codebase: **option A** (decided). They stay compiled in and working while the port is done, and are hidden from the screens last, only once the anime side works. Nothing is deleted.
- `main` stays untouched until this branch works (decided).

How the owner works, which matters for how you work:

- Only a phone. Everything goes through GitHub: files are pushed to the repo, GitHub Actions builds the APK, the owner downloads it from Releases, installs it, and sends screen recordings of what happens. There is no computer.
- The owner prefers faithful use of the inherited animations and visual behaviour, with small, well-tested changes rather than approximate redesigns. Short, plain answers work best; long explanations do not get read.
- Preserve the inherited look and motion. When adapting an existing component, change as little as possible and verify the result on a device.
- Push through the authorized GitHub integration or an already authenticated local GitHub CLI session. Never ask the owner to paste a token into chat, and never place credentials in files, URLs, logs or commits.

## 2. Decisions already made

### Licence
- The inherited codebase is licensed under **GPLv3 with no additional terms** (the repository's `LICENSE` is the plain GPLv3; the README says so; the only other licence in it is the OFL font in `licenses/`).
- So MeguAnimes becomes GPLv3 too. Keep `LICENSE` and all copied-file notices intact, keep the full source public in this repository, and preserve the required source attribution in `NOTICE`.
- Megu's own code that goes into the app is GPLv3 as well.
- **Discord SDK:** Megu uses Discord's proprietary Social SDK (`discord_partner_sdk.aar`) for Rich Presence. Whether it may ship inside a GPL app has to be checked against Discord's terms before any public release. Until then, build without it or keep releases private. the inherited codebase has its own Rich Presence implementation in `app/.../data/discord`; look at that first, it may replace the SDK.

### Name and branding
- The app is called **MeguAnimes**. Do not use the inherited app's name, logo (`Logo.png`), banner (`Banner.png`), donation links or `upi_support.jpg`. The licence does not require this; it stops the two apps being mistaken for each other.
- `applicationId` becomes **`com.megu.phone`**, which is Megu's current id, so it installs over the owner's existing MeguAnimes and next to the inherited app.
- Source package names **stay `com.music.bitchord`**. Renaming about 900 files adds risk and would make taking later the inherited app changes hard.

### Inherited services and update checker: disable or replace
- `AppUpdateChecker` (in `app/.../data/`) looks at the inherited app's GitHub releases and the app's `UPDATE_APK_PREFIX = "the inherited app-"`. Left as it is, MeguAnimes would offer to update itself into the inherited app. Disable it or point it at this repository's releases.
- `api.bitchord.kushagrasingh.in` (listening stats, presence) is referenced from `shared/.../data/presence/Presence.kt`, `shared/.../data/listentogether/JamInvite.kt`, `app/.../ui/screens/SettingsSheet.kt` and `app/.../data/listentogether/JamInviteLink.kt`. Switch these off so the app does not send the owner's usage to the inherited app author's server.
- Listen Together's default server is `https://bitchord-listen-together.onrender.com` (set by `LISTEN_TOGETHER_SERVER` in `app/build.gradle.kts`). Leave it empty.

## 3. The repository and its branches

| Branch | What it is |
| --- | --- |
| `main` | The owner's stable MeguAnimes. **Do not change.** |
| `bitchord-ui-port` | First attempt: the inherited app's tab bar and selector inside the old Megu app, behind a hidden developer setting. Kept for reference. |
| `bitchord-full` | This work. |
| `port-to-pc` | Unrelated. |

How the old Megu build works (on `main` and `bitchord-ui-port`): the repository holds `project.zip` (a Gradle project) and `update.zip` (changed files laid on top of it). `.github/workflows/apply-update.yml` unpacks both, builds `:app:assembleDebug`, and publishes the APK as a GitHub Release called "Phone build N", marked latest. The owner installs from the newest "Phone build". The workflow triggers on pushes that change `update.zip`, `project.zip` or the workflow file.

**On this branch that whole method goes away.** The the inherited Android project is at the repository root. Move the old Megu files into `megu-legacy/` (do not delete them; `main` still has them as well) and replace `apply-update.yml`. Make that change in the same push as the new workflow so the old workflow never runs on this branch (a run would publish an old build as "latest").

The latest Megu code is in `bitchord-ui-port`'s `update.zip` (v0.11.41, with the experimental the inherited app UI switched off by default) laid on `project.zip`. For the backend work, use the `app/src/main/java/com/megu/phone/` sources from there; the experimental UI files are in its `bitchord/` folder and `ui/Nav.kt`.

Useful in `bitchord-ui-port`: `docs/bitchord-ui-port.md` (animation numbers measured from the owner's recordings: tab pill spring damping 0.72, stiffness 320, and more) and `docs/bitchord-reference/` (the inherited app files copied unmodified).

## 4. Upstream foundation: architecture and build

- Version 1.11.1 (versionCode 47). Upstream clone used for this plan: `https://github.com/kushagrasinghx/bitchord` at commit `7fea3d11b6e76d142ff78ce36fd24034c820cac0` (17 Dec 2026). Record the exact commit in `NOTICE`.
- A YouTube Music client with Spotify, Last.fm/ListenBrainz scrobbling, lyrics, Automix (DJ-style transitions, native code), local music, SMB/WebDAV, JioSaavn, Listen Together, Replay and stats, home widgets, Android Auto and a Wear OS app.
- About 905 Kotlin files, roughly 250,000 lines in `app` (569 files), `sharedUi` (112) and `shared` (168); 90 MB of source. Also `tv`, `wearos`, `backend` (a Go server for Listen Together), `native` (ffmpeg, loop mix, ONNX), `docs`, `tools`, `licenses`.
- Toolchain: **Kotlin 2.4.21**, Compose Multiplatform 1.10.3, AGP 8.10.1 (plus a pinned R8 8.13.23 in the root build script), **compileSdk 37**, targetSdk 36, minSdk 26, Java 17, **Gradle 8.11.1** (wrapper).
- Modules: `settings.gradle.kts` includes `:shared` and `:sharedUi` always, and `:app`, `:tv`, `:wearos` only when an Android SDK is found (`ANDROID_HOME`). Source packages are all `com.music.bitchord`. The phone app is `:app` with flavors `dev` (id `com.dev.bitchord`, label "old development-flavour label") and `prod` (id `com.music.bitchord`).
- Native code: `app/src/main/cpp/CMakeLists.txt` is compiled at build time (CMake 3.22.1), and `app/src/main/jniLibs/{armeabi-v7a,arm64-v8a,x86_64}/libffmpegJNI.so` are prebuilt. CI needs the NDK and CMake 3.22.1. The ONNX Automix models are not packaged; the app downloads them on first use.
- Build inputs read from `local.properties` or environment: `LASTFM_API_KEY`, `LASTFM_SECRET`, `LISTEN_TOGETHER_SERVER`, `ADDON_AUTH_SERVER`. All may be empty; the build still works. Signing uses an untracked `keystore.properties`; without it the release build comes out unsigned.
- **A known-good CI recipe already exists**: `.github/workflows/check.yml` in the inherited app runs on `ubuntu-latest` with Temurin JDK 17, `gradle/actions/setup-gradle@v4`, writes `local.properties` from secrets, then `./gradlew testDevDebugUnitTest` and `./gradlew assembleDevDebug`, and uploads `app/build/outputs/apk/dev/debug/*.apk`. Start from that file. Its Android build also needs `ANDROID_HOME` to point at an SDK that has platform 37, build-tools and the NDK (the runner image has an SDK, but check for platform 37 and install it with `sdkmanager` if missing).
- the inherited codebase's `gradle.properties` sets `org.gradle.jvmargs=-Xmx4096m` and `android.suppressUnsupportedCompileSdk=36,37`. R8 is on for `release` (slow); use `assembleDevDebug` or a debug-signed variant for quick iterations.
- the inherited codebase includes its own CI workflows (`.github/workflows/`: `android.yml`, `check.yml`, `tv.yml`, `deploy-backend.yml`, contributors, close-issue). **Remove or disable all of them except the one you adapt**; several would run on every push or try to publish releases and deploy the backend.

## 5. MeguAnimes: what the backend and the app do

Source: `app/src/main/java/com/megu/phone/` (about 17,000 lines, package `com.megu.phone`). Current build: compileSdk 35, minSdk 24, Kotlin 2.0.21, Compose BOM 2024.10.01, Media3 for playback, OkHttp, NDK 27.3.13750724 with CMake (for the Discord SDK).

### Backend surface (this is what must keep working)
- **Browse and details metadata:** AniList public GraphQL API, `https://graphql.anilist.co` (`data/Repo.kt`).
- **Sub/dub episode counts:** `GET https://meguanime.com/api/langinfo?al=<anilist id>`.
- **Episode titles and thumbnails:** `GET https://api.ani.zip/mappings?anilist_id=<id>`.
- **Video links:** `GET https://meguanime.com/api/stream?ani=<id>&ep=<n>[&lang=dub]`. The links are signed and expire quickly, so they are never cached. Subtitles go through `https://meguanime.com/api/sub?u=<url>`. There is also an "Auto" source finder (`data/TvResolver.kt`, 390 lines) that mirrors the TV app's source logic and returns one playable link plus subtitle tracks and intro/ending windows; and a `https://cdn.meguanime.com/aa?...` link.
- **Account:** the "link a device" flow, same as the TV app: `POST /api/tv/link/start` gives a short code to type on `https://meguanime.com/tv`, then the app polls until the code is approved and gets an access token and a refresh token (`data/Account.kt`).
- **Sync:** uses Supabase at `https://xcnpjrsvlzwruempnwxm.supabase.co` with the tables `watch_history` ("Continue watching"), `watchlist` ("My List", every status) and `episode_progress` (per-episode progress and finished episodes). Pulled on app start, after sign-in and on "Sync now"; pushed as you watch (`data/Sync.kt`).
- **Anti-scraper header:** every request to `meguanime.com` and its subdomains gets `X-Megu-App: <MEGU_APP_KEY>`, added by the OkHttp network interceptor `data/MeguHeaders.kt`. The key comes from the **GitHub Actions secret `MEGU_APP_KEY`** (read by `app/build.gradle.kts` through the environment into `BuildConfig.MEGU_APP_KEY`). The new workflow must pass the same secret. "Site compatibility mode" in Settings adds browser-style headers; the User-Agent stays the honest `MeguAnimes/<version>`.
- **Discord Rich Presence:** `discord/` (about 1,000 lines) uses the native Discord Social SDK through JNI (`src/main/cpp`, `libs/discord_partner_sdk.aar`, arm64-v8a and armeabi-v7a only).

### App features that have to exist in the new app
Home (hero carousel, Continue watching, Trending shelves), Search (filters: Sort, Genre, Year, Season; recent searches; voice search), Details page (episodes, sub/dub), My List (statuses, search, filters), Downloads (foreground service, notification, offline screens), Profile (sign-in with meguanime.com, theme choice, playback settings: preferred audio Sub/Dub, maximum quality Auto/1080p/720p/480p, Additional Settings), a full video player in its own activity with Picture-in-Picture, skip intro, next-source button and retry policy (`player/`, about 2,300 lines), and offline mode screens.

Megu's UI is Compose with a theme chooser (the inherited app, Black, Purple, Sakura, Sky, Mint, Amber, Lilac, pure black option) in `ui/Theme.kt`.

## 6. What was learned in the first attempt (`bitchord-ui-port`)

Do not repeat these:

1. **Copy a file's dependencies too.** `FadingEdges.kt` needs `FadeCurve.kt` (`FADE_CURVE_STOPS`, `smootherStep`); the first build failed on exactly that. When copying a whole project this is no longer an issue, but when adapting anything, build early.
2. **Without a `Scaffold`, text has no default colour.** Compose's default content colour is black. the inherited app draws its own backgrounds and sets colours itself; pages written for Megu's Scaffold showed black text on dark cards. Any Megu screen that is kept must set `LocalContentColor`.
3. **the inherited app clips each tab to a pill** and a long label ("Downloads", 5 tabs instead of the inherited app's 4) gets its corners cut off by that curve. Not a problem if the tab labels fit. If they do not, remove the clip rather than shrinking the text.
4. **Haze 1.3.1 (`dev.chrisbanes.haze:haze` and `haze-materials`) is the blur library the inherited app uses.** It compiled and ran with Kotlin 2.0.21 in Megu. Not an issue with the inherited app's own toolchain.
5. the inherited app's floating bar needs content that scrolls under it (extra bottom padding on every scroller) and a `hazeSource` on the page. Its own `MainActivity.kt` (around lines 3095-3170 and 4405-4430) shows the exact wiring, including `BottomFadeScrim` (the fade to the page colour under the bar), `FloatingBarsTapGuard`, and "tabs swap outright, no fade".
6. The owner's recordings are 720x1650 on a Xiaomi phone with a three-button navigation bar. That is a useful test case: the bar's bottom inset must work with three buttons as well as gestures.

## 7. The plan

Each step ends with a GitHub Actions build the owner can install, so no step runs without a real build.

1. **Baseline.**
   - Move the old Megu files into `megu-legacy/` (`app/`, `project.zip`, `update.zip`, `README.md`) and delete `.github/workflows/apply-update.yml`.
   - Copy the whole the inherited app tree to the repository root, **byte for byte**, in one commit that changes nothing else. Record the upstream commit in the message and in `NOTICE`.
   - Add one workflow, adapted from the inherited app's `check.yml`: JDK 17, Android platform 37 and the NDK, `./gradlew assembleDevDebug`, no `testDevDebugUnitTest` at first, publish the APK to Releases as a **pre-release** (not "latest") so it does not become the "newest Phone build" the owner installs from today. Keep the compiler-error summary step from the old workflow (it prints the first 30 `e:` lines on the run page, which is how the owner passes errors back from the phone).
   - Success: a green build, an APK the owner installs (the `dev` flavor id `com.dev.bitchord` installs next to everything) that looks and behaves like the inherited app.
2. **Make it ours.** `applicationId` `com.megu.phone`, app name, launcher icon, `NOTICE`, the inherited app branding removed, update checker and the inherited app's servers switched off (section 2).
3. **Backend.** Port Megu's `data/` layer (AniList, site API, `MeguHeaders`, account link flow, Supabase sync, downloads) into the inherited app's data layer as a new source, following the inherited app's source pattern (`app/.../data/sources`). Add the `MEGU_APP_KEY` plumbing. Sign-in appears in the inherited app's Settings. Success: the owner's library and progress load.
4. **Anime in the inherited app's screens.** Home shelves, Search (with the filters), details, Library = My List, Downloads, Profile and Settings show anime, built from the inherited app's components and motion.
5. **The player.** The one big piece that cannot be copied: the inherited app plays audio. Build the video player from the inherited app's player pieces (mini player, sheet, controls, motion) plus Megu's playback logic (`player/PlayerController.kt`, `PlayerUi.kt`, retry policy, PiP, skip intro, sub/dub and quality, Discord presence).
6. **Everything else.** Widgets, onboarding, Android Auto, Replay/stats, Wear OS, TV: decide for each one whether it is kept, adapted or hidden (option A: hidden last).

## 8. Risks

- **The agent cannot compile.** The assistant's sandbox has no access to Maven, Google's Android repository or the SDK. Every check is a push, a CI run and the owner's report. Expect build errors in batches; keep each fix small.
- **Scale.** 250,000 lines; steps 3-5 touch many files. Do not mix a refactor with a feature in one push.
- **Toolchain.** Kotlin 2.4.21, compileSdk 37 and the NDK are the most likely first failures (section 4).
- **Native code** (CMake for the inherited app's C++, plus the Discord SDK) needs the NDK; the Discord SDK must also be extracted before CMake runs (the old `app/build.gradle.kts` has the `extractDiscordSdk` task that does this).
- **Player and stream links.** Anime playback depends on meguanime.com's stream links and `MEGU_APP_KEY`; test on a real phone.
- **Licensing**, as in section 2, especially the Discord SDK.

## 9. Open questions

None at the moment. If a new one comes up, ask the owner in one short sentence with at most three choices; they answer best to "A, B or C".
