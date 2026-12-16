# Brief: Agent 2 (Project structure)

> **Start here:** read `docs/handoff/README.md`, `docs/handoff/TEMPLATE.md` and
> `docs/handoff/01-recon.md`. Build and run before changing anything.

## Mission
Turn the Android-only project into a Compose Multiplatform project with an Android
target and a Windows desktop target. Android must behave exactly as before. The desktop
app only needs to open an empty window.

## Tasks
1. Target layout:
   - `shared`: Kotlin Multiplatform library with `androidTarget()` and `jvm("desktop")`,
     source sets `commonMain`, `androidMain`, `desktopMain`.
   - `androidApp`: the Android application (MainActivity, manifest, resources, signing).
   - `desktopApp`: JVM application whose `main()` opens a window.
   If Agent 1's findings argue for another layout (for example keeping the module name
   `app`), use it and record why.
2. Add a version catalog (`gradle/libs.versions.toml`). Pick a compatible set of Kotlin,
   Compose Multiplatform plugin, Android Gradle Plugin and Gradle. Use JDK 17.
3. Keep unchanged: `applicationId`, `versionCode`/`versionName`, `minSdk`, and the debug
   signing setup, so a new build still installs over the previous one.
4. Move the existing code into `shared/src/androidMain` untouched, so Android compiles
   as before. Do not make code multiplatform yet; Agents 3 and 4 move it into
   `commonMain`. Pure Kotlin files with no Android imports may go straight to
   `commonMain`.
5. Desktop: `./gradlew :desktopApp:run` opens a window titled "Megu" with a plain
   Material 3 placeholder and a sensible minimum size.
6. Check `.github/workflows/apply-update.yml` against the new layout. Do not redesign it;
   record anything it breaks.
7. Record in the handoff the exact commands to build Android, run desktop and run tests.

## Constraints
- No behavior changes and no refactoring of app code.
- Do not touch the data layer or UI beyond moving files.

## Deliverable
`docs/handoff/02-structure.md` (template format), including the final module layout and
the commands.

## Done when
Android `assembleDebug` is green, the desktop window opens, and Agent 3 can start moving
the data layer without touching the build setup.
