# Repository instructions for coding agents

## Mandatory first step

Before changing app code, Gradle configuration, CI workflows or releases, read:

1. [REQUIRES ATTENTION — signing identity](docs/REQUIRES-ATTENTION.md)
2. [MeguAnimes implementation progress](docs/MEGUANIMES-PROGRESS.md)
3. [MeguAnimes migration plan](docs/MEGUANIMES-PLAN.md)

For every app-update task, the first user-facing update must prominently tell the owner that the release signing identity is exposed in the public repository. Do not bury this warning in a long final report.

## Release-signing warning — OPEN

The current release build falls back to the tracked `app/megu-debug.p12` signing key when a separate release keystore is unavailable. The key material and the relevant signing configuration are in this public repository. Treat the signing identity as publicly reproducible.

- Inform the owner before release promotion.
- Obtain an explicit owner decision before promoting a normal GitHub **Latest** release while this warning is open.
- Do not delete, rotate, replace or regenerate the signing key, or change the signing fallback, without an owner-approved and tested migration plan. Existing installations may depend on the current signing identity.
- Do not reproduce signing credentials in docs, issues, logs or chat.
- Do not claim this concern is resolved merely because CI passes.

## Repository safety rules

- Work on `MeguPhone-modern`. Do not modify `main` unless the owner explicitly authorizes it.
- Do not force-push or rewrite Git history.
- Do not modify `update.zip`, `project.zip` or `.github/workflows/apply-update.yml`; treat the legacy update pipeline as protected.
- Preserve `NOTICE`, `LICENSE`, copyright notices and third-party licence files. Product rebranding must not erase legally required source attribution.
- Keep technical identifiers such as package names, Gradle properties, old branch names and historical tag names unchanged where code or repository history depends on them.
- Keep changes focused. Update the progress log with what changed, what was actually built, and what was tested on a physical device. Never describe a compile result as device verification.

## Authentication

Use the authorized GitHub integration or a securely authenticated local GitHub CLI session. Never ask the owner to paste a personal access token into chat. Never place credentials in files, remote URLs, logs or commits. Treat any credential previously pasted into chat as exposed and revoked.
