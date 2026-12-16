# Brief: Agent 8 (QA and wrap-up)

> **Start here:** read `docs/handoff/README.md`, `docs/handoff/TEMPLATE.md` and
> `docs/handoff/07-packaging-ci.md` (skim the earlier handoffs for known gotchas). Build
> and run before changing anything. There is no next agent: your final report is
> addressed to the owner.

## Mission
Verify the Windows app against the Android app, fix what is cheap to fix, clean up, and
leave an honest picture of the state of the port.

## Tasks
1. Parity checklist. For each row record Android result, Windows result and notes:
   launch and Home rows; Search and search history; Details (relations, episode list,
   titles and thumbnails, sub/dub counts); play an episode; resume; mark watched;
   My List add and remove; Continue Watching; Profile; sign-in link flow
   (meguanime.com/tv); Sync now; pull on open; push while watching; sign-out; behavior
   with no internet; persistence across restarts; window resize, fullscreen, keyboard.
2. Fix bugs you find, in small scoped changes. Anything bigger goes to the follow-up
   list with a severity.
3. Regression: Android debug build is green (the latest "Android build check" run is the
   evidence), installs over the previous build (same signing), and runs.
4. Clean up: remove debug code, placeholder dialogs, unused dependencies and stale
   TODOs. Rewrite the top-level `README.md`: what the app is, how to build and run
   Android and desktop, and how to cut a desktop release. Keep `docs/handoff/`.
5. Security pass. List secrets and keys in the repo (signing keystores and passwords in
   build files, API keys in source) and classify each as a public client key or a real
   secret. Recommend actions. Do not rotate, delete or rewrite history without the
   owner's approval. Note that desktop stores login tokens in a plain file and recommend
   Windows Credential Manager as a follow-up.
6. Follow-up list: Mac and Linux (packaging, native library bundling, signing and
   notarization), auto-update, code signing, accessibility, performance, test coverage.

## Constraints
- No new features.
- Do not rewrite history or delete branches.

## Deliverable
`docs/handoff/08-final-report.md`: the template's sections, plus the parity table, known
issues with severity, the security findings, and the follow-up list.

## Done when
The owner can follow the README to build and run both apps and knows exactly what works,
what does not, and what to do next.
