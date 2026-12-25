# RC5 Stage 10C3 — Bounded local workflow outcome reconciliation

## Scope

Stage 10C2 admits two independent, explicitly reviewed ordinary-task edits in one IndexedDB transaction. This stage persists per-step server acknowledgements. It does not make two server mutations collectively atomic, enable general AI multi-entity planning, or admit dependent/mixed-capability workflows.

The installed Preview 5.1 application predates Stage 10C2. No production data migration, backend change, dependency, new API or database object store is required. Stage 10C2-only receipts lack the new local linkage and reviewed payload; they do not constitute completion evidence. No attempt is made to migrate or infer historical outcomes from such receipts.

## Contract

- Admission adds a local workflow proposal ID to each outbox entry, records exact reviewed payloads, and updates the latest-workflow pointer in the same transaction as both writes and approval consumption. The local-only link is not sent to the server.
- A tracked upload requires a matching receipt, exact payload and account, pending outbox row, and no terminal outcome. Missing or altered evidence fails closed; corrupted journals need explicit investigation, not automated reconstruction. Ordinary uploads do not incur the receipt preflight transaction.
- The existing `/api/sync/push` endpoint retains the same mutation IDs and payload fingerprint. Its durable idempotency receipt is replayed after an interrupted upload. A transport failure or interrupted client write is not success evidence. Backoff updates cannot resurrect an acknowledged row.
- The shared foreground/background engine records APPLIED, CONFLICT, REJECTED (or uncertain for legacy/digest-mismatch receipts) and changes the corresponding outbox row in one transaction. An APPLIED task must match the account, task ID, exact incremented version and edited fields. A late replay does not overwrite a newer task version or resurrect a tombstoned task.
- Each original outcome is immutable. Manual discard/reapplication records a separate disposition. Force-local creates a new unlinked mutation ID; it cannot make the original reviewed workflow successful.
- A missing outbox row without an acknowledgement is uncertain, not applied. Completion requires both original steps to have validated APPLIED receipts. This is historical confirmation, not proof that no later edit/deletion occurred. The status is not used to dispatch dependent work yet.
- “Workflow status” is a narrow, read-only local command using the same account-fenced read path in the foreground assistant and background Nova. It shows only the latest locally recorded workflow and its individual outcomes, with no provider/network request. The latest pointer and receipts are account-scoped. This is cross-runtime reconciliation on the same device/store, not cross-device workflow history.

## Acceptance

- `node --experimental-strip-types --test tests/assistant-workflow-reconciliation.test.mjs tests/assistant-local-workflow.test.mjs`
- `node --experimental-strip-types --test tests/workflow-reconciliation-sync.integration.mjs` (requires the normal generated Prisma enum module; uses simulated IndexedDB and network, not a live server).
- `node tests/local-workflow-indexeddb.integration.mjs` (requires esbuild and Playwright/Chromium; runs the existing six admission scenarios and ten reconciliation scenarios in actual IndexedDB).
- Integrated acceptance still requires the complete app type/lint/build, real IndexedDB browser run, actual backend/PostgreSQL acknowledgement/replay scenarios, Android notification/worker lifecycle and network interruption acceptance. No real provider, phone, production mutation, deployment or migration has been performed here.
