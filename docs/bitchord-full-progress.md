# bitchord-full: progress and hand-off log

Read `docs/bitchord-full.md` first (the plan and the owner's decisions). This file says **where the work stands right now**. Whoever stops, stops here: update this file in the same push as the work. Newest entries at the bottom of the log.

## Right now

| Step (plan, section 7) | State |
| --- | --- |
| 1. Baseline | Done and confirmed: the owner installed it (builds 12 and 13) and says it opens and is "just a copy of BitChord", which is what step 1 should give. |
| 2. Make it ours | Done and built green: run #14 (`a6a37a8`, tag `bitchord-full-14`) and, with the "installs over the old MeguAnimes" fix (fixed signing key, higher versionCode), run #15 (`aa04439`, tag `bitchord-full-15`). **Newest installable build: `bitchord-full-15`**. Not yet confirmed on a phone. |
| 3. Backend | In progress. 3a (pushed, being built): `MEGU_APP_KEY` BuildConfig field and the self-contained Megu data files copied to `app/src/main/java/com/megu/phone/data/`, called by nothing yet. 3b and 3c not started: see "Step 3 design notes". |
| 4. Anime in BitChord's screens | Not started |
| 5. The player | Not started |
| 6. Everything else | Not started |

**Next action for whoever picks this up:** (1) find the newest `bitchord-full-<n>` tag (`git ls-remote --tags origin 'bitchord-full-*'`) and check that it points at the newest commit on the branch; if the newest push has no tag after about 12 minutes, the build failed: read the run page (see "How to read a build result") and fix the smallest thing that explains the first error. (2) Then continue step 3 following "Step 3 design notes". Do not push code while a build is running unless you mean to cancel it (the workflow cancels the older run).

## Repository facts

- Repository `Freayan/megu-phone` (public). Branch `bitchord-full`. Do not touch `main`.
- The repository root is the BitChord Gradle project. The old Megu project is in `megu-legacy/` (`app/`, `project.zip`, `update.zip`, `README.md`). The plan itself stays at `docs/bitchord-full.md`.
- One workflow only: `.github/workflows/build.yml`. BitChord's seven other workflows were removed (they would publish releases or deploy a backend); the originals are in upstream commit `7fea3d11b6e76d142ff78ce36fd24034c820cac0`.
- `.github/scripts/summarize_build_errors.py` turns a failed build into error annotations (see below).
- `NOTICE` credits BitChord and records the upstream commit.

## How to push (no token in any file, URL or commit)

The owner pastes a token into the chat. Use it for one command only:

```
B64=$(printf 'x-access-token:%s' "$TOKEN" | base64 -w0)
git -c http.extraheader="Authorization: Basic $B64" push origin bitchord-full
```

Afterwards tell the owner to revoke the token. One push may carry several commits. If a push is refused because the token may not change workflow files, the token needs the "Workflows" permission (fine-grained) or the `workflow` scope (classic).

## How to read a build result without the owner

**Cheapest check that always worked (20 Dec 2026, session 3):** a green build creates its release tag, a failed one does not.

```
git ls-remote --tags origin 'bitchord-full-*'      # bitchord-full-<run number> -> commit built
```

Poll that every 30 seconds in a loop (about 10 minutes per build). (Session 4, same day, with a fresh token: `api.github.com` worked again, and the annotations of a real failed build did show the compiler errors, so `summarize_build_errors.py` is confirmed on a real failure.) In session 3 `api.github.com` was refused by the sandbox proxy ("GitHub access to this repository is not enabled for this session", and the `add_repo` tool answered "link your GitHub account"), so the API calls below did not work there; they worked in earlier sessions. The public run page `https://github.com/Freayan/megu-phone/actions` can be read with a web fetch tool (it was rate-limited at times; try once more after doing something else). For the error text of a failed build, the owner can also copy it from the run page.

The agent sandbox cannot compile (no Maven or Android SDK access) but could reach `api.github.com` in earlier sessions. The repository is public, so reading needs no token (sending one as `Authorization: Bearer` avoided rate limits).

```
# newest runs
curl -s "https://api.github.com/repos/Freayan/megu-phone/actions/runs?branch=bitchord-full&per_page=5"
# jobs and steps of one run (find the failed step)
curl -s "https://api.github.com/repos/Freayan/megu-phone/actions/runs/<RUN_ID>/jobs"
# the compiler errors and "what went wrong" (written by the summary script)
curl -s "https://api.github.com/repos/Freayan/megu-phone/check-runs/<JOB_ID>/annotations"
```

The raw log download redirects to a host the sandbox may not reach; the annotations are the reliable way. The owner sees the same text on the run's page.

## Decisions taken while doing step 1 (not in the plan)

- The plan's `docs/` stays where it is. BitChord has its own `docs/` folder; the two do not collide (`docs/bitchord-full.md` and this file are new files).
- The workflow builds `:app:assembleDevDebug` (phone app only), not the root `assembleDevDebug`, so `:tv` and `:wearos` are not compiled. They can be added back when step 6 reaches them.
- The workflow skips runs for pushes that only change `*.md`, `NOTICE` or `megu-legacy/**`, so updating this log does not publish a new APK.
- Release tag `bitchord-full-<run number>`, created with `--target` set to the built commit (without it the tag would point at `main`), pre-release, not latest.
- The workflow passes `MEGU_APP_KEY` into the build environment already; nothing reads it until step 3.

## Things to check before they bite

- **ONNX models:** the `.onnx` files sit in `app/src/main/assets/` but `app/build.gradle.kts` keeps them out of the APK (`ignoreAssetsPattern`), as the plan says; the app downloads them on first use, from BitChord's GitHub releases. The APK is 105 MB because of the native libraries and the three-ABI universal build. (An earlier version of this note said the models were packaged; that was wrong.)
- **`MEGU_APP_KEY` may not exist.** A repository-secrets listing made with the owner's token on 20 Dec 2026 returned no secrets at all. Ask the owner whether it is set (Settings > Secrets and variables > Actions) before step 3; without it every request to meguanime.com is refused.
- **Debug signing key and version code: fixed, needs one phone test.** Two separate things stop `com.megu.phone` from installing over the owner's existing MeguAnimes ("Phone build N"): (1) a CI runner makes a new random debug key on every run, and Android refuses a changed signature; (2) the old Megu app's `versionCode` was 73-77 while BitChord's is 47, and Android refuses a lower versionCode. Both are fixed in `app/build.gradle.kts`: the debug key is the old Megu key (`app/megu-debug.p12`, alias `meguphone`, password `android`, copied unchanged from `megu-legacy/project.zip`), and `versionCode` is BitChord's number + 1000. So every CI build now installs over the previous one and over the old MeguAnimes with its data kept. If the owner still gets "App not installed", the old app was signed with another key: then the only way is to uninstall it first (which deletes its downloads). `Phone build 59` should be signed with this key: the old project's debug signing config points at `debug.p12` (`megu-legacy/app/build.gradle.kts`). That was read from the build files, not tested on the phone.
- **Likely first failures** (plan section 8): Kotlin 2.4.21, compileSdk 37 (the platform package name may be `platforms;android-37.0`; the SDK step prints what the runner has in the run summary), the NDK and CMake 3.22.1.
- **Still BitChord in the app, left on purpose for later steps:** about 800 strings that say "BitChord" in the text (Settings, onboarding, errors), the About screen credit links (the credit to BitChord should stay), the notification and small status-bar icons, the `ic_*` alternative launcher icons, Discord's "view project" link, the Automix model download from BitChord's GitHub releases, and the website/invite link `bitchord.kushagrasingh.in` (only used to build and read Listen Together invite links; nothing is sent there). The usage-ping `Presence` was already switched off upstream (`enabled = false` in `AndroidPresence.kt`), so nothing is sent to `api.bitchord.kushagrasingh.in`. BitChord's `CODE_OF_CONDUCT.md`, `CONTRIBUTING.md`, `MAINTAINERS.md`, `SECURITY.md` and `ADDITIONAL.md` are still in the root.

## Deliberate changes to BitChord files (everything else is still a byte-for-byte copy)

- `app/src/main/java/com/music/bitchord/connect/LanConnect.kt`: checks that port 47231 is free before starting the Connect server (new `portIsFree`). Why: with BitChord running in the background, a second app on the same phone crashed at start-up with `java.net.BindException: Address already in use`. Ktor binds on its own thread, so BitChord's existing `runCatching` fallback to another port never sees the failure. Applies to MeguAnimes too, because it stays installed next to BitChord.
- `app/build.gradle.kts`: `applicationId` is `com.megu.phone` (defaultConfig and the `dev` flavor), `app_name` resValue "MeguAnimes", `UPDATE_APK_PREFIX` "MeguAnimes-", the default Listen Together server is empty, and the `verifyDevInstall` task points at the new id. `namespace` and all source packages stay `com.music.bitchord`.
- `app/build.gradle.kts` (second push): the debug signing config is the old Megu key `app/megu-debug.p12` (new file, copied unchanged from `megu-legacy/project.zip`), and `versionCode` is BitChord's number + 1000. Why: see "Debug signing key and version code" under "Things to check".
- All `values*/strings.xml`: `app_name` is "MeguAnimes" in every language.
- `app/.../data/AppUpdateChecker.kt`: `RELEASE_REPOS` is empty and `check()` returns at once, so the app never offers to update itself into BitChord. To turn it back on later, point it at this repository's releases.
- Launcher icon: `mipmap-anydpi/ic_launcher.xml` and `ic_launcher_round.xml` now use `drawable-nodpi/megu_launcher_foreground.png` (the owner's picture) on `@color/megu_launcher_background`; the BitChord glyph layer and its monochrome (themed-icon) layer are gone from these two. The alternative icons in the manifest (`ic_liquid_glass`, neon, pixel and so on) are still BitChord's; hide them when Settings is reworked.
- Removed: `Logo.png`, `Banner.png`, `upi_support.jpg`, `.github/FUNDING.yml`. `README.md` is a new short MeguAnimes README.
- `app/build.gradle.kts` (third push, step 3a): `meguAppKey` (read from `local.properties` or the environment variable `MEGU_APP_KEY`, characters outside `A-Za-z0-9._~+/=-` removed, as the old Megu build did) and the `BuildConfig.MEGU_APP_KEY` field. Empty is allowed: the build works, but meguanime.com will refuse the requests.
- **New folder `app/src/main/java/com/megu/phone/data/` (Megu's own code, package `com.megu.phone.data`, not BitChord's):** `Account`, `AppSettings`, `Library`, `LoadErrors`, `MeguHeaders`, `Models`, `NetworkMonitor`, `Progress`, `Repo`, `Sync`, `TvResolver`, copied from `bitchord-ui-port` (`update.zip` over `project.zip`, v0.11.41). Only two changes from that source: `import com.megu.phone.BuildConfig` is `import com.music.bitchord.BuildConfig` in `MeguHeaders.kt` and `Repo.kt`, and `Progress.init` no longer calls `Downloads.init` (Downloads is not copied yet). Nothing calls these objects yet. `Progress.init(context)` is the one entry point: it also initialises `AppSettings`, `MyList`, `Account` and `Sync`. `Library.kt` holds `MyList` and `SearchHistory`.
- `app/src/main/java/com/megu/phone/data/AppSettings.kt` (fourth push): the two lines that wrote `com.megu.phone.bitchord.HapticsSettings.enabled` are replaced by comments (build 16 failed on them: that class belongs to the old Megu UI port and is not in this repo). Not repointed at BitChord's `com.music.bitchord.ui.haptics.HapticsSettings` on purpose: BitChord's own `AppSettings` already writes it, and two writers would fight over one switch once `Progress.init` runs. `AppSettings.bitchordHaptics` still exists in Megu's object and is saved, but drives nothing; read BitChord's own haptic setting if Megu's screens need it.
- `app/src/main/java/com/music/bitchord/BitChordApplication.kt` (fifth push, step 3b): one line after `super.onCreate()` in `onCreate()`: `com.megu.phone.data.Progress.init(this)`. It opens Megu's SharedPreferences files `megu_progress`, `megu_settings`, `megu_library`, `megu_account` and `megu_sync` (no network, no threads; none collide with a BitChord file name). Because the app id is `com.megu.phone` and the debug key is the old one, these are the old MeguAnimes' files, so the owner's old list, progress and sign-in are read from the first launch. Nothing shows it on screen until step 3c.
- `app/build.gradle.kts` (sixth push): the `release` build type signs with the fixed Megu debug key when there is no release keystore (`?: signingConfigs.getByName("debug")`). The CI workflow now builds and publishes `:app:assembleDevRelease` (not `assembleDevDebug`), with `-Pbitchord.bundleWear=false` and a 6g Gradle heap, publishes the universal APK (`-release.apk` suffix) and checks with `apksigner verify` that it is signed. Same app id `com.megu.phone`, same key, so it still installs over the previous builds. **Why:** the owner filmed BitChord against MeguAnimes (build 17, a debug build) and MeguAnimes was choppy. Both recordings are capped at 24 fps by the phone's recorder so they prove nothing by frame rate, but BitChord's own `app/build.gradle.kts` says that without R8 "the whole UI runs measurably slower" and that a debug build "is interpreted and verified at runtime"; upstream ships release builds, we shipped debug. **If this build fails:** read the annotations (R8, lint, or the signing check). To get an APK quickly, revert only the workflow's task name and the `SRC` line to the debug variant; the gradle change is harmless.
- `.github/workflows/build.yml` (seventh push): the publish step no longer fails on `grep` of `apksigner` output (it now only fails when no APK is found, the APK file name says `unsigned`, or `gh release create` fails, each with an `::error::` annotation that says why); `apksigner` output is shown as a `::notice::` or `::warning::` annotation; and `setup-gradle` has `cache-read-only: false` because the log said "Caching for Gradle actions was read-only", so every branch build was cold (about 13 minutes).
- Search the code for "MeguAnimes change" to find the edits made inside Kotlin files.

## Step 3 design notes (read before writing step 3)

Written after reading BitChord's source pattern, which the plan said to follow (section 7, step 3). **It does not fit anime, so do not force it.**

- `app/src/main/java/com/music/bitchord/data/sources/MusicSource.kt` is for songs: `search()` returns `Song`s, `stream()` returns an audio URL (`SourceStream`), and `SourceKind` is "fixed and small on purpose" and walked by `SourceResolver` for one track at a time. Anime (AniList catalogue, episodes, video links, subtitles, watch progress) has none of that shape. Do not implement `MusicSource` for it and do not add a `SourceKind`.
- The old Megu backend (`megu-legacy` branch `bitchord-ui-port`, `update.zip` over `project.zip`, folder `app/src/main/java/com/megu/phone/data/`) is already a set of self-contained Kotlin `object`s with an `init(context)` each: `Repo` (AniList and site API), `Account` (link-a-device), `Sync` (Supabase), `Library` (`MyList`, `SearchHistory`), `Progress`, `Models`, `TvResolver`, `LoadErrors`, `MeguHeaders` (the `X-Megu-App` interceptor), `AppSettings`, `NetworkMonitor`. `Downloads.kt` (1,143 lines, Media3 downloads) is the one heavy file.
- **Chosen approach:** add these as new files under `app/src/main/java/com/megu/phone/data/`, package `com.megu.phone.data`, copied unchanged except `import com.megu.phone.BuildConfig` becomes `import com.music.bitchord.BuildConfig` (the BuildConfig class follows `namespace`, which stays `com.music.bitchord`). A separate package keeps all of Megu's code apart from BitChord's, so BitChord's files stay byte-for-byte upstream. Touch BitChord's files only where unavoidable (the `MEGU_APP_KEY` field in `app/build.gradle.kts`, and one call from BitChord's Application class to start the Megu objects), and mark those "MeguAnimes change".
- Order of pushes: (3a) `MEGU_APP_KEY` BuildConfig field plus the copied data files that compile on their own, with nothing calling them yet, so a failure points at the copy and nowhere else; (3b) start them from the Application class; (3c) a minimal sign-in and "loaded N items" screen reachable from BitChord's Settings, so the owner can see the library and progress load. `Downloads.kt` moves to step 4/5 with the Downloads screen and player (it needs `MeguDownloadService`, notification channels and manifest entries).
- Libraries the old data layer imports, all needing a check against BitChord's `gradle/libs.versions.toml` and `app/build.gradle.kts`: OkHttp, `org.json` (Android), Compose runtime state, Media3 (downloads only). Check the OkHttp major version before copying (4.x and 5.x differ in small ways).

## Log

- 2026-12-20, step 1 pushed. Three commits: (1) old Megu project moved to `megu-legacy/` and `apply-update.yml` removed; (2) BitChord copied unmodified (1401 files, checked identical to upstream `7fea3d11b6e7`); (3) `build.yml`, the error-summary script, `NOTICE`, this file, and BitChord's other workflows removed. Build result: see the next entry.
- 2026-12-20, first build green: run 50590908648 on commit `e72121f`, about 10 minutes with a cold cache. Published as pre-release tag `bitchord-full-12`, "BitChord base build 12 (BitChord 1.11.1)", asset `MeguAnimes-bitchord-base-1.11.1-build12.apk` (105 MB). The latest release is still "Phone build 59" and `main` is unchanged. The toolchain (Kotlin 2.4.21, compileSdk 37, NDK, CMake) worked on `ubuntu-latest` with the SDK step as written, so none of the "likely first failures" happened. Not yet tested on a phone.
- 2026-12-20, owner tested build 12 on a Xiaomi phone: it crashed on open while the real BitChord was playing in the background (port 47231 taken); it worked once BitChord was closed. Fix committed in `LanConnect.kt` (see above) and pushed.
- 2026-12-20, port fix built green: run 50593109388 on commit `86fc945`, published as the newest "BitChord base build" pre-release (tag `bitchord-full-<run number>`, the highest number). Not yet confirmed on a phone: the owner tests by playing in BitChord, then opening this app.
- 2026-12-20, owner's pictures: the owner tested build 13 and the crash is gone as far as the owner has said; "it is just a copy of BitChord" is expected until step 3-4. Step 2 written (see "Deliberate changes"); not compiled yet, because this sandbox cannot build. It is committed locally and goes out with the next push, which starts the build.
- 2026-12-20, session 3 (new agent, from `megu-handoff.md`): step 2 patch applied on `243f868` and pushed as `a6a37a8`. Built green: run #14, pre-release tag `bitchord-full-14`. `main` unchanged (`a9018179b8`).
- 2026-12-20, found while reviewing, fixed in the next push: the new app could not have installed over the old MeguAnimes (random CI signing key, and versionCode 47 against the old 73-77). See "Debug signing key and version code". The owner's open question 1 is therefore answered by the code; only a phone test is left.
- 2026-12-20, step 3 reading done, no code yet: BitChord's `MusicSource` pattern does not fit anime; see "Step 3 design notes".
- 2026-12-20, run #15 green (commit `aa04439`, tag `bitchord-full-15`): the signing and versionCode fix built. Step 3a written and pushed next: not compiled yet at the time of writing; check for tag `bitchord-full-16`.
- 2026-12-20, session 4 (new agent, from `megu-handoff.md`, which was stale: the patch file was not attached and the repo was already three commits ahead of it): run 50598325539 on `09e0938` (step 3a) FAILED in `:app:compileDevDebugKotlin` with 2 errors, both `Unresolved reference 'bitchord'` at `data/AppSettings.kt` lines 156 and 176 (`com.megu.phone.bitchord.HapticsSettings`, not in this repo). Fixed by removing the two lines (see "Deliberate changes"). Pushed; next check: tag `bitchord-full-<next run number>`. If it fails again, read the annotations of that run's job (commands above) and fix the first error only. `main` unchanged (`a9018179b8`).
- 2026-12-20, step 3a built green: run 50600939878 on `30f281e`, pre-release tag `bitchord-full-17`, "BitChord base build 17 (BitChord 1.11.1)" (the owner saw it on the Releases page; the older failed run #16 on `09e0938` is the one whose page was pasted earlier). Nothing in the app calls the copied Megu data files yet, so the app should look and behave like build 15. Not yet tested on the phone. Open: (1) does build 17 install over the owner's old MeguAnimes with data kept (signing key and versionCode fix, see "Things to check"); (2) is the Actions secret `MEGU_APP_KEY` set (a listing showed none). Next: step 3b, start the Megu objects (`Progress.init(context)`) from BitChord's Application class, marked "MeguAnimes change"; then 3c. Do not poll builds in a loop: ask the owner to read the result from the Actions page or the Releases page (a green build makes a new pre-release).
- 2026-12-20, owner confirmed on the phone: build 17 installs over the old MeguAnimes (open question 1 is answered: yes). The owner asked not to be asked to check data until the app is built. Step 3b written and pushed (`Progress.init(this)` in `BitChordApplication.onCreate`), not compiled at the time of writing. Check for pre-release tag `bitchord-full-18`; if no such tag, the run failed: read its annotations. Next: 3c (a screen that shows the library loading), then step 4. Still open: is the Actions secret `MEGU_APP_KEY` set.
- 2026-12-20, owner's smoothness question (videos `1000071514.mp4` BitChord and `1000071515.mp4` MeguAnimes, both 24 fps, both 720x1650): cause is the debug build (see "Deliberate changes", sixth push). This push cancels the running build 18 (`concurrency: cancel-in-progress: true`); 18 held only step 3b, which the next build contains. Not compiled at the time of writing; the first R8 build in this repo, so a first failure is plausible. Check for the next pre-release tag (`bitchord-full-19` if the run number is 19) and an APK named `...-release.apk` about 10 to 15 minutes after the push. Ask the owner whether it feels as smooth as BitChord now; if not, the next suspects are (a) no baseline profile (`app/src/main/baseline-prof.txt` is only 12 lines upstream too) and (b) screens that Megu adds later.
- 2026-12-20, run 19 (`ea7376b`, first release build): `:app:assembleDevRelease` SUCCEEDED (13m38s cold; R8 and lint passed, so the release variant is viable), but the job failed in the step "Publish the APK as a pre-release" (no release was created; the newest pre-release is still build 17, a debug build). Cause not known: the raw step log redirects to a host the sandbox cannot reach, and the annotations only said "exit code 1". Most likely the `apksigner ... | grep` line (a no-match makes `set -e` fail the step). Fixed as described in the seventh push, so the next failure names its reason in the annotations. Check the annotations of the new run's job first; the `::notice::` line shows the signer.
