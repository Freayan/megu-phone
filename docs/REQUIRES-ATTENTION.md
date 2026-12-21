# REQUIRES ATTENTION — Android release signing identity

**Status: OPEN — owner decision required before a normal public release is promoted.**

## What was verified

The active public branch, `MeguPhone-modern`, contains the tracked file:

- `app/megu-debug.p12`

The app's `app/build.gradle.kts` configures this file as the fixed debug signing key and uses it as the fallback signer for the release build when no separate release keystore is configured. The repository also contains the corresponding signing configuration in the build script. The key material and the values required to use it are therefore publicly reproducible from this repository.

This means the published release APK is not signed with a private, maintainer-controlled production signing key. Treat the current signing identity as exposed and unsuitable as a long-term trusted release identity.

## What this does — and does not — mean

- Someone with the public repository can reproduce the current signing identity and sign another APK for the same application ID.
- This does **not** automatically install an APK on anyone's device, expose MeguAnimes account credentials, or prove that any user has been attacked.
- It weakens the assurance that an APK signed with the current key necessarily came from the project maintainer.
- Deleting the key file from the latest commit would not make it secret again, because it remains in the public Git history and may exist in downloaded clones or artifacts.

## Required owner decision

A signing migration must be planned and tested before changing the key. Existing users rely on the current signing identity to install app updates. Replacing it without a tested migration may cause Android to reject an update over an already-installed copy.

Until the owner approves a migration plan:

1. Keep the current key and signing configuration unchanged. Do not delete, rotate, replace, rename or regenerate the key.
2. Do not claim that the existing release-signing arrangement is secure.
3. Before promoting a normal GitHub **Latest** release, notify the owner of this warning and obtain an explicit decision to proceed with the current risk or to carry out a tested signing migration.
4. Test builds and code fixes may continue when requested, but report the signing warning prominently. Do not silently treat the issue as resolved.
5. Never copy the signing password, alias, private key or encoded key material into documentation, issues, logs, chat messages or commits.

## Instructions for coding agents

Read this document before any MeguAnimes app update, workflow edit, signing change or release task. Your first user-facing update for such a task must say:

> **REQUIRES ATTENTION:** MeguAnimes release builds currently use a signing key committed to this public repository. The signing identity is publicly reproducible. A signing migration needs an owner decision before a normal Latest release is promoted.

Tell the owner again in the final report, state whether the warning remains open, and never rotate or delete the key without explicit approval.

## Evidence locations

- Tracked signing file: `app/megu-debug.p12`
- Signing configuration and fallback: `app/build.gradle.kts`, section `signingConfigs` and the `release` build type
- Agent instructions: `AGENTS.md`
- Workflow warning: `.github/workflows/build.yml`
