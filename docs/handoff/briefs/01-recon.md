# Brief: Agent 1 (Recon)

> **Start here:** read `docs/handoff/README.md` and `docs/handoff/TEMPLATE.md`.

## Project
`megu-phone` is an Android app (Kotlin, Jetpack Compose, Material 3) for browsing and
watching anime via meguanime.com, AniList and a Supabase backend. The goal of this
branch (`port-to-pc`) is a Windows desktop version using Compose Multiplatform
(Desktop/JVM). Mac and Linux come later. The Android app must keep working throughout.

## Pipeline (you are agent 1 of 8)
1. Recon  2. Project structure  3. Data layer  4. UI port
5. Video player  6. Desktop UX  7. Packaging and CI  8. QA and wrap-up

## Why this step exists
The branch has only 17 files. The manifest and screens reference code that is not in the
tree (for example `player/PlayerActivity`, `SearchHistory`, and other screens), and the
repo contains `project.zip`, `update.zip` and a `.github/workflows/apply-update.yml`.
The full source is probably inside the zips or produced by that workflow. Nobody can
plan or port anything until we know what the real source is.

## Tasks
1. Work out where the complete source lives. Inspect `project.zip`, `update.zip` and the
   `apply-update` workflow, and explain how they relate (which is newer, what the
   workflow does with them).
2. Get the full source into the repo as normal files on `port-to-pc`, in a standard
   Gradle layout. Do this in its own commit. Do not refactor or port anything yet.
   Decide with care whether the zips stay in the repo, and record that decision.
3. Confirm the Android app builds (`./gradlew assembleDebug`, or the closest working
   command). If it does not build, fix only what is needed to build and record it.
4. Produce an inventory of Android-only APIs, by file: `SharedPreferences`, `Context`,
   `org.json`, `android.util.*`, Intents, clipboard, speech recognition, Activities,
   Picture-in-Picture, permissions, and anything else not available on desktop JVM.
5. Identify the video player: which library, how it is set up, what stream format the
   links use (HLS, MP4, etc.), how expiring signed links are requested, and how
   progress and resume are reported.
6. List every third-party dependency and say whether it has a desktop/multiplatform
   equivalent. Include the image-loading library.
7. Note anything risky for the port (hardcoded secrets, signing files in the repo,
   Android-only assets such as launcher icons or themes).

## Constraints
- Do not port, restructure or rewrite code. Recon only, apart from getting the source
  into the repo and the minimum needed to build.
- Never write tokens, passwords or keys into the repo or the handoff. If you find
  secrets already committed, report where they are and do not copy them.
- Keep the Android build green.

## Deliverable
`docs/handoff/01-recon.md`, following `docs/handoff/TEMPLATE.md`, and including in
"Done": the source layout, build status, the Android-only API inventory, the player
findings and the dependency table.

## Done when
A fresh agent can read your handoff, build the Android app, and start Agent 2 (project
structure) without opening the zips or asking what the source is.
