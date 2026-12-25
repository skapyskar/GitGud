# RC5 roadmap stage 9 — structured reviewed action planning

## Contract and boundaries

- `action-plan-v1` is an additional purpose of the existing tool-free `POST /api/assistant/background-text` route. The existing background-text and completion-plan protocols remain unchanged for Preview 5/5.1 clients. The mobile health route advertises the new protocol.
- Only one ordinary existing task edit is admitted: rename, change tier, move to today/tomorrow, or undo one completion. Existing task/habit completion remains on its established path. No compound operations, arbitrary dates, creation, destructive actions, recurring habit edits, fuzzy targets, or unrestricted model execution are added by this stage.
- Both foreground and background use the same request classifier. Recognized local commands remain local, except that explicit descriptive edit forms which the old parser would absorb into the target title are routed to the structured planner. The provider receives only the bounded utterance and a fixed system instruction; no task rows, account context, history, attachments or tools.
- A strict discriminated JSON object is validated server-side and independently against the original utterance on the client. Whole-utterance evidence patterns, exact argument binding and round-trip canonical parsing reject invented or partial targets and mismatched parameters. Unsupported phrasings may abstain. This is intentionally bounded semantic interpretation, not a general-purpose workflow executor.
- The worker resolves a unique exact local target, validates task state and version, and saves a Stage 7 draft using the Stage 8 named action engine. A native session/account fence protects the new background preparation. A provider response never authorizes a mutation. Confirmation/resume/discard retain the existing TTL, explicit review, atomic proof claim, task version/occurrence revalidation, and authorized outbox path.
- No new database tables, endpoints, dependencies, synchronization lanes, signing changes or migrations. No automatic retries or fallback to the effect-bearing chat endpoint for the new protocol.

## Integrated acceptance (deferred)

Use disposable ordinary tasks in a test account. Test foreground and independent notification runtime for:

1. "Could you change the name of the task called DSA to Algorithms?"
2. "Give Algorithms a high priority."
3. "Postpone Algorithms until tomorrow."
4. "Reverse the latest completion for Algorithms."
5. Each proposal is spoken/presented without any task change; confirm once, inspect exact mutation and sync receipt. Test resume, discard, expiry, duplicate targets and an intervening edit/version change.
6. Cancel during provider work, switch accounts, lock the device, and test malformed/empty/provider failure responses. No mutation and no stale confirmation should occur.
7. Verify offline local commands, prior completion and text protocols, background sync, and foreground behavior are unchanged. Confirm the compatible staged backend reports `assistantBackgroundActionProtocol: "action-plan-v1"` before running online tests; do not promote without authorization.

## Verification scope

Source-only stage. The full application build, Android compilation, deployed provider/model quality and physical acceptance are deferred to the integrated release. Existing source-only scripts and the signed Preview 5.1 APK must not be treated as proof of the new functionality on the phone.
