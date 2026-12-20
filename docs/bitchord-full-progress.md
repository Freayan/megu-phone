# bitchord-full: progress and hand-off log

Read `docs/bitchord-full.md` first (the plan and the owner's decisions). This file says **where the work stands right now**. Whoever stops, stops here: update this file in the same push as the work. Newest entries at the bottom of the log.

## Right now

| Step (plan, section 7) | State |
| --- | --- |
| 1. Baseline | Done on the build side: first run green. Waiting for the owner to install the APK and report that it looks and behaves like BitChord. |
| 2. Make it ours | Not started |
| 3. Backend | Not started |
| 4. Anime in BitChord's screens | Not started |
| 5. The player | Not started |
| 6. Everything else | Not started |

**Next action for whoever picks this up:** check whether the owner has reported on "BitChord base build 12" (installed from Releases, app id `com.dev.bitchord`, label "BitChord Dev"). If it looks and behaves like BitChord, start step 2. Before step 2 changes `applicationId`, settle the signing-key question under "Things to check" (it decides whether `com.megu.phone` can install over the existing MeguAnimes). If a later run fails, read it as described below and fix the smallest thing that explains the first error.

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

The agent sandbox cannot compile (no Maven or Android SDK access) but can reach `api.github.com`. The repository is public, so reading needs no token.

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

- **The ONNX models are packaged.** Plan section 4 says they are not; the tree has `app/src/main/assets/beat_this_final0_q8.onnx` (23 MB) and `vocals_umxhq_int8.onnx`, plus `app/libs/onnxruntime-android-1.28.0-automix.aar`. They make the APK bigger. Decide in step 6 whether to keep them.
- **`MEGU_APP_KEY` may not exist.** A repository-secrets listing made with the owner's token on 20 Dec 2026 returned no secrets at all. Ask the owner whether it is set (Settings > Secrets and variables > Actions) before step 3; without it every request to meguanime.com is refused.
- **Debug signing key.** A CI runner makes a new debug key on every run, so one build cannot be installed over another (Android refuses a changed signature). BitChord's `check.yml` handled this with an optional secret `DEBUG_KEYSTORE_BASE64`, written to `~/.android/debug.keystore`. Ask how the owner installs updates today; if they must uninstall each time, adding that step and secret is a small change. It also decides whether `com.megu.phone` (step 2) can install over the existing MeguAnimes.
- **Likely first failures** (plan section 8): Kotlin 2.4.21, compileSdk 37 (the platform package name may be `platforms;android-37.0`; the SDK step prints what the runner has in the run summary), the NDK and CMake 3.22.1.
- Still in the tree from upstream for step 2 to remove: `Logo.png`, `Banner.png`, `upi_support.jpg`, `.github/FUNDING.yml`, the update checker, BitChord's server addresses (plan section 2).

## Deliberate changes to BitChord files (everything else is still a byte-for-byte copy)

- `app/src/main/java/com/music/bitchord/connect/LanConnect.kt`: checks that port 47231 is free before starting the Connect server (new `portIsFree`). Why: with BitChord running in the background, a second app on the same phone crashed at start-up with `java.net.BindException: Address already in use`. Ktor binds on its own thread, so BitChord's existing `runCatching` fallback to another port never sees the failure. Applies to MeguAnimes too, because it stays installed next to BitChord. Search the code for "MeguAnimes change" to find every such edit.

## Log

- 2026-12-20, step 1 pushed. Three commits: (1) old Megu project moved to `megu-legacy/` and `apply-update.yml` removed; (2) BitChord copied unmodified (1401 files, checked identical to upstream `7fea3d11b6e7`); (3) `build.yml`, the error-summary script, `NOTICE`, this file, and BitChord's other workflows removed. Build result: see the next entry.
- 2026-12-20, first build green: run 50590908648 on commit `e72121f`, about 10 minutes with a cold cache. Published as pre-release tag `bitchord-full-12`, "BitChord base build 12 (BitChord 1.11.1)", asset `MeguAnimes-bitchord-base-1.11.1-build12.apk` (105 MB). The latest release is still "Phone build 59" and `main` is unchanged. The toolchain (Kotlin 2.4.21, compileSdk 37, NDK, CMake) worked on `ubuntu-latest` with the SDK step as written, so none of the "likely first failures" happened. Not yet tested on a phone.
- 2026-12-20, owner tested build 12 on a Xiaomi phone: it crashed on open while the real BitChord was playing in the background (port 47231 taken); it worked once BitChord was closed. Fix committed in `LanConnect.kt` (see above) and pushed.
- 2026-12-20, port fix built green: run 50593109388 on commit `86fc945`, published as the newest "BitChord base build" pre-release (tag `bitchord-full-<run number>`, the highest number). Not yet confirmed on a phone: the owner tests by playing in BitChord, then opening this app.
