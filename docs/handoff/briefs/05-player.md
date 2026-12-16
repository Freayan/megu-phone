# Brief: Agent 5 (Video player)

> **Start here:** read `docs/handoff/README.md`, `docs/handoff/TEMPLATE.md`,
> `docs/handoff/04-ui-port.md`, and the player findings in `docs/handoff/01-recon.md`.
> Build and run before changing anything.

## Mission
Real video playback on Windows desktop, behind the player boundary Agent 4 defined, with
resume and progress sync matching the Android app.

## Tasks
1. Prototype first, then choose the desktop playback technology. Candidates: vlcj
   (libVLC), libmpv, JavaFX Media. Judge them against: the stream format Agent 1 found
   (HLS?), custom HTTP headers if the links need them, seeking, subtitle and audio
   tracks, fullscreen, Windows support, licensing, bundle size. Record the choice and the
   rejected options with reasons.
2. Document how a developer installs what the player needs (for example 64-bit VLC 3.x).
   Agent 7 handles bundling it into the installer. A missing library must produce a
   friendly error, not a crash.
3. Implement the desktop player screen: play/pause, seek bar with times, volume and
   mute, fullscreen toggle, back, previous/next episode, sub/dub switch (as on Android),
   and buffering and error states.
4. Stream links: request them right before playback via `Repo`. They are signed and
   expire, so never cache them. On a playback error or expiry, re-request once and resume
   from the last position.
5. Progress: resume from `Progress.positionFor`. Report position and duration to
   `Progress` and `Sync` with the same save interval, "finished" threshold and push-on-exit
   rules as `PlayerActivity` (read it). Continue Watching must update.
6. Keyboard (suggested, Agent 6 may adjust): Space play/pause, Left/Right seek, Up/Down
   volume, F fullscreen, M mute, Esc leaves fullscreen or goes back.
7. Release the native player cleanly on close. No leftover processes and no second
   player instance.

## Constraints
- The Android player stays untouched. Picture-in-Picture is not needed on desktop.
- No installer work; that is Agent 7.

## Deliverable
`docs/handoff/05-player.md`, including the chosen technology, every native file the
installer must bundle and where the app looks for it, and known playback limitations.

## Done when
You can pick an episode, watch it, seek, switch sub/dub, close it, reopen it and resume;
the position shows in Continue Watching and syncs to the account. Android is green.
