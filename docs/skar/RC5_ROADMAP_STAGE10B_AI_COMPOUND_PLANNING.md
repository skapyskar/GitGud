# RC5 roadmap Stage 10B — AI-generated atomic compound edits

Stage 10B extends the Stage 10A ordinary-task compound executor with a bounded, tool-free AI interpretation fallback. It is not a general multi-entity workflow engine and does not complete roadmap Stage 10.

## Contract and routing

- Keep locally recognized two- or three-field edits local. Preserve existing explicit, independently parsed local metadata/create compound paths where the Stage 10A gate already permits them. Reserve unrecognized task-edit compounds before generic effect-bearing routing; do not downgrade them to a single completion, edit, or automatic preference update.
- Add an optional batch shape to `action-plan-v1`: `{ "kind": "batch", "steps": [...] }`, with one exact single-edit object per explicit clause, in utterance order. Single-action request/response shapes are unchanged. An older backend cannot interpret this new compound request and must fail closed; no generic action fallback is introduced.
- Only distinct rename, priority and today/tomorrow moves to one original ordinary task are supported. The first clause establishes the exact title; a later explicit `it` or `its` refers only to that title. Do not infer that a newly proposed name identifies the same task, and do not allow cross-task or conditional dependencies. Each clause is revalidated with the existing strict single-action evidence matcher, then compiled into the same `batch edit ...` envelope. Missing, extra, reordered, conflicting or ungrounded steps, extra JSON fields, unsupported verbs and ambiguous instruction-like titles are rejected. Descriptive targets such as `DSA's priority` cannot be misinterpreted as literal task titles in the direct batch parser.
- Foreground and independent background worker revalidate the typed response against the original request. No account inventory, history, task IDs, tools, permission grants or effect ports are sent to the provider. A single provider request returns an interpretation only.
- Resolve and preview all fields before saving a durable proposal. Existing Stage 7 draft claim/expiry/account/nonce checks and Stage 10A version-bound one-operation transaction apply. No speculative execution, no separate step mutations, no claim of server confirmation until sync evidence. No schema, dependencies, endpoints, native transport lanes or application version changes.
- Bounded language is intentional: exact original names and explicit conjunctions only, no open-ended DAG, general anaphora, conflicting order-dependent changes, undo in batches or arbitrary result references. Some otherwise legitimate instruction-like task titles need separate exact single-action reviews.

## Integrated acceptance

With the compatible backend and an installed integrated build, test foreground and notification-only background using disposable tasks:

1. “Could you change the name of the task called DSA to Algorithms, and then raise its priority to high and postpone it until tomorrow?” Confirm the full reviewed proposal; one `UPDATE_TASK` and one server receipt should carry all three fields.
2. “Change the schedule of DSA to tomorrow and give it a high priority.” A later explicit referent stays bound to the original title. Compare deterministic Stage 10A phrasing: it should make zero AI calls.
3. Simulate omitted, reordered, fabricated and extra plan clauses; ambiguous/duplicate task titles, stale versions, unauthorized session, timeout, provider abstention, old server, cancellation and invalid draft. No new task mutation is allowed. Verify the prior single-action and completion protocol behavior.
4. Validate the existing database and IndexedDB integration fixtures, native compile and physical acceptance in the integrated release. A source export cannot establish actual provider behavior, database state or Android runtime behavior.

## Remaining Stage 10 work

Multi-entity and mixed-capability dependency DAG; reuse the existing server workflow registry and durable journal where appropriate, rather than inventing another generic engine. Define portable step identities and result references, persist immutable plan approvals and step-level receipts, reconcile ambiguous effects before resuming, distinguish queued and confirmed effects, and narrate partial outcomes accurately. General dependency-aware execution, compensation and physical acceptance remain open. Stage 9 remains the last fully implemented roadmap milestone.
