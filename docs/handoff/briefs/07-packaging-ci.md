# Brief: Agent 7 (Packaging and CI)

> **Start here:** read `docs/handoff/README.md`, `docs/handoff/TEMPLATE.md` and
> `docs/handoff/06-desktop-ux.md` (and the bundling notes in `05-player.md`). Build and
> run before changing anything.

## Mission
Produce a Windows installer from CI that installs and runs on a machine with no JDK and
no VLC.

## Tasks
1. Compose Desktop `nativeDistributions`: MSI and/or EXE, package name "Megu", one
   source of truth for the version, a fixed upgrade UUID so new MSIs upgrade old ones,
   Start menu and desktop shortcuts, and a recorded decision on per-user vs per-machine
   install. Make sure the bundled runtime includes every module the app needs.
2. App icon (`.ico`), made from the existing launcher icon. If the result is poor, say
   so in the handoff and ask the owner for a proper icon.
3. Bundle the native playback libraries from Agent 5 into the app resources, and point
   the app at them at runtime. Note the licensing implications (for example libVLC's
   LGPL terms: license text to ship, which plugins are included) for the owner.
4. GitHub Actions: add `.github/workflows/desktop-windows.yml`. It triggers on pushes to
   `port-to-pc`, tags `desktop-v*` and manual dispatch; runs on `windows-latest` with
   JDK 17 and Gradle caching; runs tests; builds the installer; uploads it as an
   artifact; and on a tag attaches it to a GitHub Release. Pin action versions. Do not
   change `apply-update.yml` except to record conflicts. A build-only workflow for the
   Android app already exists (`android-build.yml`, added before Agent 2). Keep it as a
   separate workflow: do not merge it into yours, and keep it free of releases and
   secrets. You may extend it (for example to run tests) as long as it stays build-only.
5. Updates: do not build an auto-updater. In the handoff, compare the realistic options
   (manual download from Releases, an in-app "check for updates" against the GitHub
   Releases API, third-party tooling) and recommend one to the owner.
6. Code signing is out of scope. Document the SmartScreen warning unsigned installers
   trigger and how signing could be added later. The workflow must not need any secret.
7. Report the installer size and trim obvious waste.
8. If you cannot run Windows locally, rely on CI and list exactly what still needs a
   manual check by the owner (install, launch, data loads, a video plays, uninstall).

## Constraints
- Android builds and the existing workflow keep working.
- No app feature changes, apart from the runtime library lookup.

## Deliverable
`docs/handoff/07-packaging-ci.md`, including how to cut a release, the installer size,
the licensing notes, the update recommendation and the manual test steps.

## Done when
A tag or manual dispatch produces a Windows installer artifact, and the documented manual
steps are enough for the owner to verify it on a clean PC.
