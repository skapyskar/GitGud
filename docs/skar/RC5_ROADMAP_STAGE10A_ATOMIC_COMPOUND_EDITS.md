# RC5 roadmap stage 10A — atomic reviewed compound task edits

This is the first increment of Stage 10, not completion of general AI-generated dependency-aware workflows. Stage 9 remains the latest fully implemented roadmap milestone.

## Scope and execution

- Accept two or three explicitly stated, distinct edits (rename, tier change, today/tomorrow move) to one exactly named ordinary task. Later clauses may explicitly refer to the same original name or `it`; a different name, even a proposed new title, is not automatically assumed to be the same task. Repeated/conflicting fields, unknown actions, negation, conditions, ambiguity, recurrence, timed/completed moves, pending mutations and stale versions fail closed. Literal names and grammar are intentionally bounded. Existing distinct-task metadata fast paths are not replaced by a new general workflow engine.
- A recognized request is interpreted locally with zero provider calls, even if prefixed with Ask AI. The Stage 9 single-action provider protocol is unchanged. An unrecognized request in this bounded compound family does not fall through to the general action-bearing provider route. Some previously online-routed mixed move requests now require clarification/separate review until the next increment.
- Canonical command is an internal bounded `batch edit ...` envelope. The same Stage 7 immutable draft, account/nonce/TTL, complete preview, resume/discard and atomic claim are reused. Native raw envelope input is rejected before authorization; the authorized worker must have the confirmed proof target. No task change occurs at proposal time. The reviewed compound cannot execute through the ordinary foreground update port.
- Normalize independent field edits into one existing version-checked `UPDATE_TASK` operation with the original task ID. Re-resolve the complete plan at the local transaction boundary; foreground additionally checks active account, epoch, current conversation/nonce, cached profile, device write permission and absence of pending changes for the target. The background worker uses its existing snapshot, chat/outbox/receipt transaction and live native grant. Backend already applies the fields in one transaction and one version increment, using the existing mutation receipt fingerprint. No new API, database schema, package, provider protocol or network lane.
- If the confirmation is consumed before a process crash and no outbox record commits, request a fresh review. If the outbox commits, existing sync reconciliation/replay applies. No automatic replay of a consumed draft. Do not describe a queued change as server-confirmed.

## Integrated acceptance (deferred)

Use disposable ordinary tasks and the existing test account. Test foreground and notification-only background:

1. “Move DSA to tomorrow and make it high priority.”
2. “Rename DSA to Algorithms and set it to tier A and move it to tomorrow.”
3. Review all fields in one preview, confirm once, assert one task-version increment, one outbox mutation and one server receipt. Resume/discard, expiry, repeated confirmation, process interruption, midnight rollover, concurrent edits, same-title tasks and account switching must not perform a subset.
4. Test unsupported second clause, two different targets, recurring and timed tasks, no-proof canonical command, cancelled authorization, stale snapshot and pending/rejected mutation. No new effect for the rejected request.
5. Verify Stage 9 online single-action planning and all existing completion/creation/read/sync features continue to work.
6. Run the added database integration fixture against a disposable local PostgreSQL database only; it checks all fields, one version increment, same-ID receipt replay and stale-version conflict without partial updates.

## Remaining Stage 10 work

General provider-generated compound plan protocol, multi-entity DAG dependencies, result references, cross-runtime durable step receipts/reconciliation, mixed device/server capabilities, partial-outcome narration, compensation and bounded recovery. Do not count Stage 10 as complete on this patch. Full type checking, Android build, real database/IndexedDB tests and physical acceptance are deferred.
