# Stage 10D4A — Explicitly reviewed automatic foreground Focus

Source-only increment on Stage 10D3D2D. No build, deployment, migration, or physical acceptance performed.

- Canonical example: `rename DSA to Algorithms and then automatically start focus for 25 minutes`. The proposal explicitly discloses automatic behavior before confirmation. Old manual proposals remain manual.
- A matching server acknowledgement is required. The current signed-in Android app must be visible and active, the original account and session must match, and the original ten-minute confirmation window must remain valid. The timer is unlinked to the task. Only the latest locally admitted workflow is eligible.
- Existing sync and Android lifecycle events trigger read-only preflight; event bursts are coalesced. There is no polling, extra AI call, or network scheduler. The transaction revalidates the exact reviewed proposal and prerequisite. The Focus timer and terminal workflow receipt are committed together, then the existing native alarm reservation is finalized. No synthetic chat turn is created.
- An existing running or paused timer is never replaced. The blocked automatic attempt is recorded durably and the original handoff remains manually available within its review window. A failed commit cannot falsely record a timer start. Native alarm uncertainty remains distinct from timer state.
- Background-only unattended execution is intentionally not enabled: it needs a dedicated native authorization boundary rather than reusing the sync-only grant. The existing explicit background continuation remains available. This is not general mixed-capability planning.

Acceptance: strict TypeScript, lint, full assistant regression; physical Android checks with visible app, background/resume before and after expiry, task conflict, session change, existing paused/running timer, interrupted reservation, duplicate sync, and actual cue delivery. The source-only tests use a modeled storage transaction and native port; they do not prove physical alarm delivery.
