# MeguAnimes

MeguAnimes is an Android anime application built around the MeguAnimes services for catalogue browsing, account access, watch history, My List, downloads and video playback.

The app uses an inherited media-player and UI foundation, adapted for MeguAnimes. Required source attribution and licence notices are preserved in [NOTICE](NOTICE) and [LICENSE](LICENSE).

**Active development branch:** `MeguPhone-modern`  
**Current app version:** `1.0.0`

## Project documentation

- [Architecture, decisions and migration plan](docs/MEGUANIMES-PLAN.md)
- [Implementation progress and hand-off log](docs/MEGUANIMES-PROGRESS.md)
- [Requires-attention register](docs/REQUIRES-ATTENTION.md)
- [Agent instructions](AGENTS.md)

> **REQUIRES ATTENTION:** the phone release build currently falls back to a signing key stored in this public repository. Read [the signing notice](docs/REQUIRES-ATTENTION.md) before preparing or promoting an app release.

The repository also contains inherited component documentation for optional or hidden modules. Those documents may describe components that are not currently built or exposed in the MeguAnimes phone UI. Check the active app code and workflow before assuming a module ships in the current app.
