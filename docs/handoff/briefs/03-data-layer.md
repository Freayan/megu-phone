# Brief: Agent 3 (Data layer)

> **Start here:** read `docs/handoff/README.md`, `docs/handoff/TEMPLATE.md` and
> `docs/handoff/02-structure.md`. Build and run before changing anything.

## Mission
Make the data layer (`Repo`, `Account`, `Sync`, `MyList`, `Progress`, `SearchHistory`
and friends) run on both Android and desktop, with no UI changes.

## Tasks
1. Storage: define a key-value storage interface in common code, sized to what the code
   actually uses (see Agent 1's inventory of `SharedPreferences`).
   - Android implementation wraps `SharedPreferences` using the SAME preference file
     names as today (for example `megu_sync`, `megu_library`, `megu_progress`,
     `megu_account`), so existing phone installs keep their data.
   - Desktop implementation: a JSON file in the user's app-data folder (`%APPDATA%\Megu`
     on Windows). Writes must be atomic (temp file, then rename) and thread-safe.
2. Replace the `Context`-based `init(context)` calls with initialization from a store.
   Where `android.os.Build` is used (probably the device name sent when linking), add a
   platform value; desktop reports a PC-appropriate name.
3. Replace `org.json` with kotlinx.serialization (JSON elements). Keep behavior
   identical, including tolerance for missing or null fields. Data already saved by the
   Android app must still load. Add tests using sample stored JSON.
4. Replace `android.util.Log` with a small logger abstraction, and
   `android.util.Base64` with `kotlin.io.encoding.Base64`. Match flags exactly
   (URL-safe, padding), since this is likely used to read login tokens.
5. Networking: OkHttp also runs on desktop JVM. Preferred: an intermediate source set
   shared by Android and desktop so the OkHttp code stays as it is. Use Ktor only if that
   causes real trouble. Record the decision.
6. `Repo.UA` is an Android mobile user agent. Keep it identical first, then test that
   meguanime.com and AniList accept requests from desktop. If desktop needs a different
   value, make it platform-specific and record why.
7. Move the data files into `commonMain` (or the shared JVM source set). State held in
   singletons with `mutableStateOf` is fine, since Compose runtime is multiplatform.
8. Tests: JSON parse/serialize, storage round trip, and, if the network is available, a
   smoke test calling AniList through `Repo.page`.

## Constraints
- No UI changes beyond what is needed to compile (`init` calls).
- Existing Android installs must still read their saved data.
- Desktop stores login tokens in a plain file for now. Note this under "Gotchas".

## Deliverable
`docs/handoff/03-data-layer.md`, including the storage interface, where the desktop file
lives, the networking decision, and how to test sign-in manually (it needs a human to
approve the code on meguanime.com/tv).

## Done when
The data layer compiles for both targets, tests pass, a desktop run fetches real AniList
data and keeps a My List entry across restarts, and Android is green.
