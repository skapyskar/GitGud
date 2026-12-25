# RC5 Stage 10D1: AI planning for two independent task edits

Source checkpoint: Stage 10C3, 669 exported files. Source only; no app version change or deployment.

## Contract

The existing tool-free `action-plan-v1` protocol now admits a `workflow` variant containing exactly two rename, priority, or today/tomorrow move steps with distinct explicitly named ordinary task titles. The validator requires one full, position-bound clause per step, rejects extra fields, references, conditionals and sequencing, and compiles the typed result through `parseLocalWorkflow`. Existing single edits and same-task batches retain their prior forms. Exact supported canonical workflows stay offline and do not contact a provider. Older compatible clients reject an unknown workflow variant rather than execute it; older servers cannot return the new variant. No new network endpoint or tool exposure.

Both foreground and background revalidate the typed response against the original request and use the shared durable workflow proposal, exact task/occurrence/version checks, native grant (background), atomic local queue admission and Stage 10C3 per-step server reconciliation. No provider-supplied ID, dependency or executable command reaches the mutation path. Acknowledged independent steps are not collectively atomic on the server. No new DB schema, dependency, lane or scheduler.

The two-edit legacy routing exception now only bypasses the structured planner for canonical workflows or existing create/larger batches; noncanonical two-edit requests must be reviewed. General dependent/mixed-capability workflows, more than two independently reviewed entities, cross-device receipts, physical acceptance, and live provider evaluation remain outstanding. Existing other legacy workflows are unchanged; this increment does not establish general action coverage.

## Evidence

42 focused Node tests passed (7 new), 538/551 assistant checks passed (same 13 failing/blocked as Stage 10C3 source-export baseline, missing generated dependencies or excluded route). Strict isolated planner type check and modified TS/TSX transpilation passed. Full app typecheck/build, real Android runtime, live server/provider and real IndexedDB acceptance deferred.
