# RC5 roadmap Stage 10C1 — typed workflow provenance and recovery

Baseline: exact Stage 10B source manifest (654 exported files). Source-only increment. Stage 10 remains open.

## Design

- Keep the existing bounded server DAG, capability registry, plan fingerprint, action log, workflow steps/events, ownership fencing and approval/device handoffs. No schema migration, API route, dependency, or transport lane is added.
- Reject unknown, repeated and self dependencies, malformed result references and inherited result fields before dispatch.
- A typed task reference gets its scope from the unique result of its declared search, not from an unrelated most-recent search. Literal/legacy arguments retain the existing search guard. Existing request/capability restrictions remain unchanged.
- Serialize saved-plan binding and logical-step admission on the account-owned workflow row. A new logical step requires the persisted fingerprint, capability, operation identity and EXECUTING state. A second operation ID cannot admit the same logical step again. Legacy nonlogical callers retain their prior contract.
- Reconstruct completed plan steps from matching start and terminal events and current durable step rows, not from arbitrary result events. Completed dependency closure is mandatory. Earlier unbound reads can be ignored; unbound effects, missing evidence and duplicate/mismatched bindings fail closed. Approval commits now record stepId as well as receiptId; historical approvals without stepId can match their exact receipt. Do not infer a missing receipt or completion event is evidence that an effect did not happen.
- A thrown mutation/device dispatch or failed terminal-result persistence becomes OUTCOME_UNKNOWN rather than a retryable failure. A cancelled continuation preserves previous confirmed mutations as partial effects. Approval completion checks actual completed logical steps before reporting the whole plan committed. A transition race returns the current recorded workflow status.

## Verification in the exported-source environment

- 26/26 focused workflow and journal tests, including 11 new test cases. The two-entity/approval/Focus sequence is simulated, not physical acceptance.
- Assistant-only suite: 514/527 pass, 13 blocked checks. Baseline: 503/516 pass, the identical 13 failing test names (missing generated Prisma/other dependencies and the excluded realtime-token route). No new observed test failures.
- Strict isolated planner/journal TypeScript check with declarations for unavailable external types and dependencies; transpilation of all six changed/new TypeScript modules. Integration script syntax checked.
- Added disposable-PostgreSQL integration coverage for concurrent logical-step admission, stale binding, and a synthetic provider plan with two separately resolved tasks and successive approvals. The integration test was not executed here.

## Remaining

- Run full lint/typecheck/build, database integration, live provider and physical Android acceptance against the actual repository.
- General background Nova multi-entity and mixed-capability execution remains intentionally disabled; Stage 10A/B still handles same-task atomic edits. Integrate the local-first worker's durable multi-step execution/confirmation boundary without bypassing account isolation or local task state.
- Saved routine retry/reconciliation, server workflow status reconciliation, cancellation after a prior effect in all entry points, and uncertain receipt repair need further end-to-end verification. No claim of exactly-once external execution or global atomicity across mixed effects.
