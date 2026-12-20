# MeguAnimes, built entirely from BitChord

Branch: `bitchord-full` (started from `main`, nothing built yet).
This file is the plan and the decisions. Nothing in it has been done yet.

## What you asked for

1. The whole app is BitChord: its screens, navigation, animations, theme, player, settings, haptics, widgets, everything.
2. MeguAnimes keeps its own backend (meguanime.com: account, sync, library, progress, downloads).
3. The way to get there is to copy the whole BitChord project, not to rebuild it piece by piece.
4. The licence and branding choice was left to me. My choice is below.

## Where it stands

- BitChord (version 1.11.1, upstream commit `7fea3d11b6e76d142ff78ce36fd24034c820cac0`, 17 Dec 2026) is a YouTube Music client: about 905 Kotlin files, about 250,000 lines in its three app modules (`app`, `shared`, `sharedUi`), 90 MB of source, plus native C++ (ffmpeg, loop mix, ONNX), a Go server (`backend`), a TV app and a Wear OS app.
- It needs a newer toolchain than the Megu build uses now: Kotlin 2.4.21, Compose Multiplatform 1.10.3, compileSdk 37, Gradle 8.11.1, Java 17.
- Megu today is a handful of screens plus a data layer, built from `project.zip` with `update.zip` laid on top. That build method does not fit a 900-file project.

## Decisions

### Copy the whole project
- BitChord is copied into this branch as it is, in one commit that changes nothing, with the upstream commit recorded. That is the baseline everything else is measured against.
- It is copied whole: `app`, `shared`, `sharedUi`, `native`, `backend`, `tv`, `wearos`, `licenses`, `docs`. Only the phone app (`app` with `shared` and `sharedUi`) is built at first. TV, Wear OS and the server come along but are not built.
- Source package names stay `com.music.bitchord`. Renaming 900 files adds risk and no benefit, and it would make later updates from BitChord hard to merge.

### Licence
- BitChord is GPLv3 with no extra terms (I read its LICENSE, README and the `licenses` folder; the only other licence is the OFL font).
- So MeguAnimes becomes GPLv3 too. The BitChord `LICENSE` stays as it is, every copied file keeps its notices, and the full source stays public in this repository. A `NOTICE` file credits BitChord and its upstream commit.
- The Megu code that goes into the app is GPLv3 as well. Its Discord SDK (`discord_partner_sdk.aar`) is proprietary and has to be checked against that before any release, or left out.

### Name and branding
- The app is MeguAnimes. It does not use BitChord's name, logo, banner or donation links (the licence does not require this; it keeps the two apps from being mistaken for each other).
- `applicationId` becomes `com.megu.phone` so it installs next to your current app and next to BitChord itself.
- BitChord's own update checker and its servers (`api.bitchord.kushagrasingh.in`: listening stats, presence, Listen Together invites) are switched off or pointed at nothing. Left on, the app would offer to update itself into BitChord and would send your usage to the BitChord author's server.

### The Megu backend
- Megu's account, sync, library, progress and download code is added to BitChord as a new data source in its `data/` layer, using BitChord's own pattern for sources. Its screens use BitChord's components only.
- BitChord's screens show anime from the Megu backend where they now show music from YouTube Music: Home shelves, Search, Library (My List), Downloads, Profile and Settings.
- My reading of "everything is BitChord": BitChord's own features stay compiled in and working while the anime side is added (nothing is deleted at first). What is hidden or removed from the UI comes later, and only when you say so.

## Plan

Each step ends with a GitHub Actions build and an APK you install, so we never go more than one step without a real build.

1. **Baseline.** Copy BitChord in unchanged. Add a new workflow that builds the phone app (it replaces the `project.zip` and `update.zip` method on this branch). Success means a green build.
2. **Make it ours.** New `applicationId`, name and icon, licence files, and the servers and update checker switched off. Success means it installs next to your current app and looks like BitChord with Megu's name.
3. **Backend.** Megu's data layer goes in as a source. Sign-in with meguanime.com works from BitChord's Settings. Success means your library and progress load.
4. **Anime in BitChord's screens.** Home, Search, details, Library, Downloads and Profile show anime, using BitChord's components and motion.
5. **The player.** This is the one big thing that is not a copy. BitChord plays audio only. Anime needs a video surface, subtitles, sub and dub, quality choice and skip intro. I build it from BitChord's player pieces (mini player, sheet, controls, motion) and Megu's existing playback logic.
6. **Everything else.** Widgets, onboarding, settings, Android Auto, the Replay and stats pages: decide for each one whether it is kept, adapted or hidden.

## Risks

- **No local compile.** I cannot build here (no access to the Android and Maven downloads). Every check is a push, a CI build, and your recording. The first step is where most toolchain problems will show up.
- **Scale.** 250,000 lines means build errors will come in batches. Each batch is a small fix and a push.
- **Native code.** BitChord ships a prebuilt ffmpeg library for three CPU types, but the app also compiles its own C++ (`app/src/main/cpp`, CMake) at build time, so CI needs the Android NDK and CMake. The baseline step finds out whether the runner has them.
- **The player** is the largest piece of new work, and anime playback depends on Megu's stream sources.
- **Discord SDK** and the licence, as above.

## Open questions

1. Should the music side (YouTube Music, Spotify and the rest) stay usable in the app, or should only anime be reachable? My default is that it stays compiled in and is hidden from the screens last.
2. Do you want `main` left as it is until this branch is working? My default is yes.
