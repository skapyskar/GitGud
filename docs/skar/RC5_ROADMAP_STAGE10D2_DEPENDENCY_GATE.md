# RC5 Stage 10D2 — bounded dependency gate

Source-only change from the exact Stage 10D1 checkpoint. Supports two explicitly named ordinary-task rename, priority or reschedule steps joined by literal `and then`. Canonical requests remain deterministic; supported paraphrases reuse the action-plan protocol. No new provider-supplied dependency fields. Existing independent and same-task atomic plans retain their behavior.

## Execution and evidence

- One durable review binds both targets, versions, payloads and the exact sequential command. Admission consumes that review, persists both stable mutation IDs and payloads, and queues only the first edit.
- The second step is absent from the outbox and optimistic projection until a valid APPLIED receipt for the first has been checked. In the same IndexedDB transaction as first-step reconciliation, the sync runtime revalidates the second target's account, version, title, ordinary-task eligibility, tombstone, pending operations and local title collisions. A stale or unavailable target blocks admission; the reviewed date is never recomputed.
- The release record and newly queued mutation are committed together with first-step evidence. A transaction abort retains the first outbox row and original ID. A repeated acknowledgement cannot release twice. The push admission check also rejects an early second row.
- First conflict, rejection or ambiguous receipt blocks the second; manual resolution is not proof that the original prerequisite succeeded. Existing sync transport, ownership/account fencing and server version validation continue to apply. Cached state can lag the backend; a later second-step version conflict is still possible.
- Status distinguishes waiting, blocked, pending and confirmed. The second is preauthorized by the original confirmed proposal, not newly authorized by the sync worker. There is no new polling, backend endpoint or storage schema migration.

## Limits

Two ordinary edits, distinct targets, explicit `and then` only. No arbitrary DAG, conditional predicates, dynamic result binding, mixed device/server capabilities, cross-device history, cancellation of already admitted work, or automatic compensation. Independent server effects are not collectively atomic. A blocked step needs a new review. No release/production/installation actions in this patch.

## Verification

Assistant-only baseline comparison: 546 passed, 13 existing dependency/omitted-file failures (baseline 538 passed, same 13). Eight new tests using the isolated transactional storage model. Five mocked-server tests through the real sync engine (two new) with temporary schema-derived Prisma enum stubs. Full builds, real IndexedDB/browser, live AI, physical and PostgreSQL acceptance remain outstanding. Type checking of the connected source graph is blocked by missing generated Prisma, Supabase and Node types; no diagnostics in the changed modules from the targeted check. No stubs are shipped.
