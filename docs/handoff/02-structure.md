# Handoff: 02-structure

**Agent:** 2 (Project structure)
**Date:** 2026-12-16
**Branch / last commit:** port-to-pc. Last code commit: `f88798e`. This file reached the branch in docs-only commits made through ChatGPT, not from my session, because my session could not push (see Gotchas, "Pushing when your session is blocked").
**Android build status:** green on CI. Command: `gradle :androidApp:assembleDebug --no-daemon` (JDK 17, Gradle 8.10.2) in the "Android build check" workflow, on `f88798e`. The owner read the run and reported green. **Desktop build check** is green on `f88798e` too (run #2; `./gradlew :shared:desktopTest :desktopApp:compileKotlin --no-daemon`). I could not build locally: no Android SDK, and the Gradle, Maven and Google hosts return HTTP 403 in my environment. I also could not read the runs myself (GitHub API blocked for the session), so both results come from the owner.

CI history for this work: Desktop #1 (`c634f9b`) failed with "Compose Compiler requires the Compose Runtime to be on the class path" for `:shared:compileKotlinDesktop`. `f88798e` fixed it (see Decisions). Desktop #2 passed.

## Done

**Final layout**

```
settings.gradle.kts        include(":shared", ":androidApp", ":desktopApp"), rootProject "MeguPhone"
build.gradle.kts           every plugin declared here with `apply false` (keeps them on one classloader)
gradle/libs.versions.toml  all versions (the one place to change them)
gradle/wrapper/, gradlew, gradlew.bat   Gradle 8.10.2, checksum pinned
shared/                    Kotlin Multiplatform library: androidTarget() + jvm("desktop")
  src/commonMain           data/Models.kt (the only file with no Android imports)
  src/commonTest           data/ModelsTest.kt
  src/androidMain          all other app code (kotlin/), res/, an empty AndroidManifest.xml
androidApp/                Android application
  src/main/java/com/megu/phone/MainActivity.kt, src/main/AndroidManifest.xml (every component),
  src/main/cpp (Discord JNI bridge), libs/discord_partner_sdk.aar, build.gradle.kts (signing, NDK, CMake)
desktopApp/                JVM app, main class com.megu.desktop.MainKt
```

- **Move only.** Every Kotlin and resource file was moved with no content change (`git diff -M --numstat` shows 0/0 for all of them). Edited files: build scripts, the manifest (component names made fully qualified), `CMakeLists.txt` (comment paths only), `.gitignore`, `android-build.yml`.
- **Identity unchanged:** `applicationId` `com.megu.phone`, `versionName` 0.11.37, `versionCode` 73, `minSdk` 24, targetSdk/compileSdk 35, the debug signing block (`storeFile = androidApp/debug.p12`, passwords as before). Kotlin 2.0.21, AGP 8.7.3 and Compose BOM 2024.10.01 are the versions the phone app already used. Added: Compose Multiplatform 1.7.0.
- **Desktop:** `./gradlew :desktopApp:run` should open a window titled "Megu" (starts at 1100x720, minimum 900x600) with a Material 3 placeholder. It compiles on CI; the window itself has not been seen (see Not done).
- **Gradle wrapper** added (8.10.2, same as the CI Gradle), with `.gitattributes` keeping `gradlew` LF and `gradlew.bat` CRLF.
- **First common test:** `ModelsTest` in `commonTest`.
- **CI:** `android-build.yml` now uses `GRADLE_TASK: ':androidApp:assembleDebug'` and `KEYSTORE_DIR: androidApp` (changed in the same commit as the rename). New `.github/workflows/desktop-build.yml`: build-only, no release, no upload, no secrets, same docs-only skip as the Android check.
- **`apply-update.yml` checked, not edited, not broken.** It unpacks `project.zip` + `update.zip` into `work/` and builds `:app:assembleDebug` there, so the tree's layout does not enter into it. `update.zip`, `project.zip` and `apply-update.yml` are untouched on this branch.

## Not done
- **The desktop window has not been opened by anyone yet.** CI has no display and I have none. Someone needs to run `./gradlew :desktopApp:run` once on a real machine (Windows is the target) and confirm the window, title and minimum size.
- **No local build, no device install.** "A new build installs over the previous one" holds by construction (same applicationId, signing key and version) and is not tested. I did not diff the merged manifest or the APK contents against a pre-split build; CI only proves that it compiles and packages.
- **Not re-checked:** that the resolved Android Compose version is unchanged. Run `./gradlew :androidApp:dependencies --configuration debugRuntimeClasspath` and look at `androidx.compose.runtime`. Expected: the BOM's 1.7.4, not 1.7.1.
- Everything else in the brief is done.

## How to build and run

Needs JDK 17. **Every Gradle task needs an Android SDK**, desktop ones too (see Gotchas). For the Android app also: platform 35, build tools, NDK `27.3.13750724`, CMake.

| What | Command (repo root) |
|---|---|
| Build the Android app | `./gradlew :androidApp:assembleDebug` |
| Run the desktop app | `./gradlew :desktopApp:run` |
| Run tests | `./gradlew :shared:desktopTest` (common tests, on the JVM; there are no Android tests) |
| What the desktop CI check runs | `./gradlew :shared:desktopTest :desktopApp:compileKotlin` |

- **Debug key, once per checkout:** `unzip -j project.zip app/debug.p12 -d androidApp/`. It is gitignored (`*.p12`); never commit it. CI does the same on its build machine.
- **Expected APK path:** `androidApp/build/outputs/apk/debug/androidApp-debug.apk` (before: `app/build/outputs/apk/debug/app-debug.apk`). I have not seen the file; CI does not upload it.
- Optional: set `MEGU_APP_KEY` in the environment. Without it the app builds but the `X-Megu-App` header is not sent.
- If you cannot build locally, push to `port-to-pc` and read the two checks, "Android build check" and "Desktop build check" (README rule 3).

## Decisions and why
- **Layout is the brief's:** `shared` / `androidApp` / `desktopApp`. Effect on the phone flow: none for `apply-update.yml` (it builds the zips, whose module is still `app`), but the tree and the zips now differ in structure as well as content. Recon's open owner question 2 (how phone updates reach this branch) is still open.
- **`:shared` namespace stays `com.megu.phone`; `:androidApp` namespace is `com.megu.phone.app`.** The moved code imports `com.megu.phone.R` (14 files) and `com.megu.phone.BuildConfig` (2 files), and AGP refuses two modules with one namespace. Rejected: editing those imports ("move files only"). Do not change `:shared`'s namespace without fixing those imports. The `applicationId` is what identifies the app, and it did not change.
- **The manifest lives only in `:androidApp`;** `:shared`'s is empty, so the merged manifest should match the old one. Component names are fully qualified because the manifest namespace changed.
- **`MEGU_APP_KEY` and `VERSION_NAME` BuildConfig fields moved to `:shared`,** where the code that reads them lives (a library's BuildConfig has no `VERSION_NAME`, so it is set from the catalog's `appVersionName`). The env var name and the sanitising regex are unchanged.
- **`:shared` dependencies are `implementation`;** `:androidApp` lists only what `MainActivity` itself uses. The old `:app` dependency list moved to `androidMain` unchanged.
- **Compose Multiplatform 1.7.0 with Kotlin 2.0.21.** It is the release for Kotlin 2.0.20+ and its Jetpack Compose (1.7.1) is below the BOM's 1.7.4, so Android's Compose should not change. Rejected: bumping Kotlin, AGP or the BOM (brief: no side effects).
- **`implementation(compose.runtime)` in `commonMain`.** The Compose compiler plugin applies to every compilation of `:shared` and fails on desktop without a runtime on the classpath (Desktop #1). Android already got it from the BOM.
- **Extra source set `jvmCommonMain`** (Android + desktop), declared in `shared/build.gradle.kts`, so OkHttp and `java.*` code can be shared without a Ktor rewrite. Not used yet; no directory exists for it. Agent 3 may ignore it.
- **Desktop check is its own workflow,** so a red run says which side broke. Agent 7 may merge it into theirs.
- **`android-build.yml` still uses the installed Gradle 8.10.2, not the wrapper.** Same version; the desktop check uses the wrapper, so a green run there also proves the wrapper.
- **The handoff was delivered through ChatGPT (it has access to the owner's GitHub),** because my session's push was refused. Rejected: putting the token in a remote URL or pushing through the API to get past the refusal (the block is a session setting, not an error to work around), and leaving the handoff unpushed (the pipeline needs it on the branch).

## Gotchas
- **Pushing when your session is blocked (what happened to me, and the workaround).**
  - **What happened:** in my session `git clone` and `git fetch` worked, but `git push` was refused by the session's git proxy ("Freayan/megu-phone is not in this session's authorized repository set"). A token pasted into the chat did not change that, and I did not try to get around the proxy. The GitHub API was blocked too ("access not enabled for this session"), so I could not read CI runs, and `add_repo` failed ("link your GitHub account"). The three code commits (`d5bf2c6`, `c634f9b`, `f88798e`) were already on the branch when my session started; only the handoff needed a route.
  - **What we did:** I committed the handoff locally (`49bb147`, never pushed), exported it with `git format-patch -1 <sha> --stdout > name.patch`, and sent the owner the patch and the plain file. The owner gave the file to ChatGPT with a written instruction: add this one file at this path on `port-to-pc`, with this commit message; change nothing else (not `update.zip`, `project.zip` or `apply-update.yml`); no force-push; stop if the file already exists or the branch is not writable; report the SHA. ChatGPT committed it as `cf206c8`, then `121054e` ("match handoff to attached source"). Both are authored by the owner's account (`Freayan`), not `Claude`.
  - **How I checked it:** `git fetch` (reading still worked), then: only `docs/handoff/02-structure.md` changed since `f88798e`, the three protected paths are untouched, the content equals my file except for the final newline, and no token text is in it. I then ran `git reset --hard origin/port-to-pc` in my clone, because my local copy of the commit was never pushed and ChatGPT's copy replaced it. Do not reset if you have unpushed work you still need.
  - **Limits:** this was tried only for one new text file. It was not tried for code, binary files or several files at once; for those the owner may have to apply the patch (`git am name.patch`) and push it themselves. A push that changes code still triggers both CI checks, so you still ask the owner for green or red (README rule 3).
  - **The instruction the owner gave ChatGPT** (with the patch's plain file attached; reuse it, changing the path, file name and message):

    ```
    Please add one new file to my GitHub repo Freayan/megu-phone, on the branch port-to-pc (not main).
    - Path: docs/handoff/02-structure.md
    - Content: exactly the attached file 02-structure.md, unchanged
    - Commit message: agent2: handoff for Agent 3 (project structure)
    - Commit straight to port-to-pc.
    Rules: change nothing else and touch no other branch (in particular not update.zip, project.zip or
    .github/workflows/apply-update.yml: a push that changes them publishes a release). No force-push, no
    history rewrite. If the file already exists, or you can't write to port-to-pc, stop and tell me instead
    of using another branch. When done, tell me the commit SHA.
    ```
- **Desktop builds need an Android SDK.** `:shared` applies the Android library plugin, so Gradle configures Android even for `:desktopApp:run`. This is why `desktop-build.yml` accepts the SDK licences. A Windows machine without the SDK will fail at configuration. Agent 7 decides: document the SDK as a prerequisite, or make the Android plugin conditional. I did neither.
- **CI cancels the older run on the same branch** (`concurrency` with `cancel-in-progress`). After a quick second push, read the run for your last commit.
- **Docs-only pushes trigger neither check** (`docs/**` and `*.md` are ignored). Pushes that touch `update.zip`, `project.zip` or `apply-update.yml` publish a "Phone build" release: don't (README rule 9).
- **`desktopMain` has no directory yet** (git does not track empty folders); create `shared/src/desktopMain/kotlin/...` when the first file goes there.
- **Shared test files go in `shared/src/commonTest`** and run with `:shared:desktopTest`.
- **The tree is still a snapshot of v0.11.37.** New phone updates land in `update.zip` on `main` and nothing copies them here.
- **CI warnings:** annotations say the v4 actions (`checkout`, `setup-java`, `setup-gradle`) run on Node 20, which is deprecated, and that `setup-java@v4` is superseded by v5. Harmless today; Agent 7.
- **Settings file names are still a contract** (`megu_account`, `megu_settings`, `megu_progress`, `megu_sync`, `megu_downloads`, `megu_discord_auth`), as in `01-recon.md`.
- **Security:** a GitHub token was pasted into the chat for this session and used only through an askpass helper outside the repo. It is not in the repo, in `.git/config` or in this file. The owner should revoke it.

## First steps for the next agent
1. Confirm the baseline: the latest "Android build check" and "Desktop build check" on the head of `port-to-pc` are green, and if your environment can, run `./gradlew :shared:desktopTest`. If you cannot build, rely on those two checks and ask the owner for green/red after each push (README rule 3).
2. Optionally open the desktop window once (`./gradlew :desktopApp:run`) and tell the owner whether it matches "Done".
3. Move the data layer in small steps, starting from `shared/src/androidMain/kotlin/com/megu/phone/data/`. `Models.kt` is already in `commonMain`. Add the dependencies you need to `shared/build.gradle.kts` (`commonMain`, `androidMain` or the `jvmCommonMain` group). Leave the existing `androidMain` dependency list as it is.
4. Keep `:shared`'s namespace, the `applicationId` and the signing block as they are.
5. Do not touch `update.zip`, `project.zip` or `apply-update.yml`. After each push, read both checks before you go on. If your push is refused, see "Pushing when your session is blocked" under Gotchas.
