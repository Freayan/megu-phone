# Port to PC: agent pipeline

**Goal:** a Windows desktop version of `megu-phone` using Compose Multiplatform
(Desktop/JVM). Mac and Linux come later. The Android app must keep working throughout.

**The app:** an Android app (Kotlin, Jetpack Compose, Material 3) for browsing and
watching anime via meguanime.com, the AniList API and a Supabase backend.

## Prompt to give each agent

> You are Agent N. On branch `port-to-pc`, read `docs/handoff/README.md`,
> `docs/handoff/TEMPLATE.md`, your brief `docs/handoff/briefs/0N-*.md`, and the previous
> agent's handoff (Agent 1 has none). Do the job, then write your handoff for Agent N+1.

## Pipeline (strictly in order)

| # | Agent | Brief | Handoff you write |
|---|-------|-------|-------------------|
| 1 | Recon | `briefs/01-recon.md` | `01-recon.md` |
| 2 | Project structure | `briefs/02-structure.md` | `02-structure.md` |
| 3 | Data layer | `briefs/03-data-layer.md` | `03-data-layer.md` |
| 4 | UI port | `briefs/04-ui-port.md` | `04-ui-port.md` |
| 5 | Video player | `briefs/05-player.md` | `05-player.md` |
| 6 | Desktop UX | `briefs/06-desktop-ux.md` | `06-desktop-ux.md` |
| 7 | Packaging and CI | `briefs/07-packaging-ci.md` | `07-packaging-ci.md` |
| 8 | QA and wrap-up | `briefs/08-qa-wrapup.md` | `08-final-report.md` |

All handoff files live in `docs/handoff/`. Use `TEMPLATE.md` for the format.

## Rules for every agent

1. Work only on `port-to-pc`. Make small commits prefixed `agentN:`. Pull before you
   push. Never force-push or rewrite history.
2. First read the previous handoff, then build and run the project before changing
   anything. If it does not match the handoff, fix it or record the mismatch.
3. The Android build stays green at every commit you push. Use the build command
   recorded by Agent 1 (and Agent 2, once the modules are renamed).
4. The briefs were written before anyone looked at the real source. Handoffs describe
   reality. If a handoff contradicts your brief, the handoff wins; record the deviation
   under "Decisions and why".
5. Stay in your lane. Do not do the next agent's job. If you find work that belongs to
   another agent, write it under "Gotchas".
6. Never put tokens, passwords or keys in the repo or in a handoff.
7. Your handoff file is the last commit of your work. You are not done until it is
   committed.
8. If you are blocked (cannot build, missing tool, or a decision only the owner can
   make), stop. Write the handoff with the blocker spelled out under "Not done". Do not
   guess on anything that changes how the product behaves.
