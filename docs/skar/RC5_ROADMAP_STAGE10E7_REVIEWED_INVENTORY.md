# RC5 Stage 10E7 — Reviewed reminder and routine inventory

Source-only increment after the exact 717-file Stage 10E6 checkpoint. The signed Preview 5.1 APK and production backend are not changed by application.

## Scope

One or two distinct existing task edits, independent or explicitly ordered, followed by `and then list reminders` or `and then list routines`. The parser also accepts `show [me] [my] reminders/routines`; canonical envelopes use `list`. A structured AI plan may return `inventory_read` with the exact domain, never mode, permission, or additional operations. Existing review, task ID/version, session and dependency semantics remain intact.

After all prerequisite mutations have matching authoritative acknowledgements and no contradictory outbox records, the user can type `read reviewed reminders` or `read reviewed routines` in the active Android app in the same conversation/session scope and within ten minutes of confirmation. This explicit handoff is reserved before general AI routing. Background workers return instructions only.

The shared admission transaction claims the exact pending inventory receipt once. The foreground adapter uses only the existing account-bound GET endpoint with no-store caching. Device ownership, session and expiry are checked before dispatch, after response and during receipt acknowledgement. Response shape, unique IDs and row bounds are validated. Only the historical returned count is persisted in the workflow receipt; the immediate reply includes at most ten names, not raw routine definitions, delivery metadata or model context. The API caps are 100 reminders and 50 routines, so counts are returned rows, not necessarily total inventory. The read does not prove notification delivery or routine execution. It does not schedule, cancel or create reminders, nor execute or modify routines. Existing ordinary inventory requests remain available.

The shared cancellation transaction can revoke an unclaimed inventory handoff and the unadmitted suffix of an ordered workflow. A lost response or failed acknowledgement leaves the claim uncertain with no automatic replay. This conservative one-shot contract does not prevent the user from issuing a separate ordinary read. No additional native permissions, schema, store, endpoint, polling or network lane.

## Verification and limits

Simulated IndexedDB and injected GET tests cover exact domain selection, ordered dependencies, cancellation, rejected/contradictory evidence, duplicate claims, malformed/over-limit responses, account/session revocation and transaction failures. Native target-count validation is extended and a JVM test is included; actual Android compilation and live authenticated endpoint acceptance must be performed in the full repository. Full application lint is not executed in the incomplete export. The new AI variant requires deployment of the compatible planner on the server. Reminder creation and routine execution still need independently reviewed immutable effect arguments, delivery/operation evidence and appropriate recovery. Arbitrary DAG execution is not claimed.
