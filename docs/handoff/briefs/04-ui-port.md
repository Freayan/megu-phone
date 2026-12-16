# Brief: Agent 4 (UI port)

> **Start here:** read `docs/handoff/README.md`, `docs/handoff/TEMPLATE.md` and
> `docs/handoff/03-data-layer.md`. Build and run before changing anything.

## Mission
Run every screen on desktop from shared code. Layouts stay phone-shaped for now (Agent 6
handles desktop layout). The video player is a stub.

## Tasks
1. Move `ui/*` and the theme into `commonMain`.
2. Replace Android-specific UI code:
   - `LocalContext` uses.
   - `Intent`, `Uri` and `ClipboardManager` (Profile screen) with `LocalUriHandler` and
     the multiplatform clipboard, or a small platform interface.
   - `androidx.navigation` with the JetBrains multiplatform navigation-compose, keeping
     the same routes and arguments.
   - Check `LifecycleEventEffect` and any `androidx.lifecycle` use against the
     multiplatform versions.
3. Images: use a multiplatform image loader (Coil 3 with the OkHttp network module,
   unless Agent 1 found something else). Covers and banners must load on desktop.
4. Resources: strings, colors, drawables and the XML theme. Move what shared UI needs
   into Compose Multiplatform resources. Android-only items (launcher icon, manifest
   theme) stay in `androidApp`.
5. Player boundary: in common code, define how the app opens the player (for example
   `PlayerLauncher.open(anime, episode, dub, startPositionMs)`). The Android
   implementation launches `PlayerActivity` exactly as today. The desktop implementation
   is a placeholder dialog that shows the resolved stream URL for debugging. Agent 5
   replaces it.
6. Voice search: expose a platform capability flag, hide the mic button on desktop, keep
   it on Android.
7. Edge-to-edge, status bar and insets handling stays in `androidApp`. Make sure the
   shared UI does not crash or render blank on desktop because of it.
8. `desktopApp` `main()` hosts the shared app root.

## Constraints
- No desktop-specific layouts (that is Agent 6).
- Android must look and behave identically.
- If you can capture screenshots, save them to `docs/handoff/img/` and reference them in
  the handoff.

## Deliverable
`docs/handoff/04-ui-port.md`, including the player boundary (file and signature) so
Agent 5 can implement it without searching.

## Done when
On desktop: Home shows real data with images, Search works, Details open, My List works,
the Profile sign-in link flow and "Sync now" work, and Android is green.
