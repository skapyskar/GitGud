# RC5 roadmap stage 10C2 — bounded local-first workflow admission

## Scope and supported commands

This is a source-only increment on the exact Stage 10C1 checkpoint. It admits two independent canonical metadata edits to two distinct ordinary tasks, such as `rename DSA to Algorithms and set OS to tier A` or `move DSA to tomorrow and set OS to tier A`. Existing same-task compound planning remains unchanged. Exact task names are resolved locally, and one explicit review/confirmation covers both edits. The recognized canonical edit/edit family is reserved before the older direct compound route, including invalid workflow-shaped requests. It intentionally does not flatten dependent or conditional plans, rename chains, ambiguous references, or additional effects. General AI multi-entity interpretation and mixed-capability execution are not enabled by this increment.

## Execution and recovery boundary

- Use the existing account IndexedDB, shared two-minute approval slot and foreground/native confirmation fences; no new store, schema migration, backend API, provider, or network lane.
- The proposal binds two exact IDs, versions, task states and local calendar day. An internal command envelope is not authorization. Native background confirmation still requires the existing one-use mutation grant and current session check.
- A single readwrite transaction rechecks the stored proof, account profile, ownership, projected tasks, pending/conflicting outbox entries, expiry and ID collisions; derives both payloads from the reviewed commands; inserts two distinct ordered `UPDATE_TASK` mutations; writes one local receipt containing each mutation ID; consumes the draft; and, for background Nova, saves the confirmation chat. A transaction abort rolls all of those writes back. A duplicate receipt never requeues either mutation. Receipt records are bounded (4096 per account) and fail closed at capacity instead of pruning unproven replay history.
- The foreground adapter triggers the existing event/sync scheduler. Native worker success uses the existing background mutation completion path. No new scheduler or network access is introduced.
- The receipt is evidence of **local queued admission only**. The two server mutations are separate effects. The server may apply one and reject/conflict on the other; no claim of distributed atomicity or exactly-once execution. The next recovery increment must preserve and reconcile per-step terminal sync evidence, not infer success merely because an outbox item disappears. No dependent step may be admitted based on a queued receipt alone.

## Verification and limitations

- `node --experimental-strip-types --test tests/assistant-local-workflow.test.mjs`: 13 passing tests, including a transactional storage model exercising six scenarios (race, stale second task, background chat, rollback, live account/ownership fences, full journal).
- Assistant-only comparison: Stage 10C1 514 passed / 13 blocked; Stage 10C2 527 passed / the same 13 blocked in the partial export.
- Strict TS checking of the worker and local modules encountered only the existing missing generated Prisma/Supabase/Node dependencies; modified TS/TSX transpilation passed.
- Real browser fixture: `node tests/local-workflow-indexeddb.integration.mjs` in the complete repo with installed dev dependencies and Chromium (optionally `CHROMIUM_PATH`). It uses an isolated localhost test origin and disposable synthetic account databases. Execution was blocked in the authoring environment by browser local-navigation policy; the same scenarios passed in the storage model, not a real browser.
- Full application compilation, Android JVM/physical tests, live provider compatibility, server sync reconciliation and integrated end-to-end acceptance remain pending. No build, install, deployment, production migration, or release/version bump is performed by the patch.
