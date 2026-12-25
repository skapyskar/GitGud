# RC5 Stage 10D3D1 — Explicit background reviewed Focus continuation

Baseline: Stage 10D3C3. Source-only increment; no version bump, build, install,
production mutation or deployment. The existing signed Preview 5.1 is unchanged.

## Behavior

After the reviewed task mutation receives a matching applied server receipt, say
`workflow status` and `start reviewed focus for 25 minutes` (substitute the
exact reviewed duration). The same account and wake session must still be
active, and the review expires ten minutes after confirmation. Background
execution requires the existing native profile/health authorization and both
Focus-end cue preferences must be off. No automatic or delayed start occurs.
The foreground typed continuation remains available, including for enabled cues.

The read-only preflight pins the latest eligible proposal ID. The native worker
host validates this ID's shape and the dispatcher passes it through the existing
one-use grant path, never a generic tool or a provider response. The write
transaction requires the same latest ID, exact duration, account, nonce,
confirmed prerequisite, absent prerequisite outbox row, unconsumed review and
valid native fence. It cannot retarget a different workflow during authorization.

The background timer, terminal handoff evidence, conversation journal and
turn replay receipt commit together in the account's existing IndexedDB
`meta` store, with `outbox` included in the transaction for prerequisite checks.
The previous foreground claim-first path is respected; a foreground claim or
existing running/paused timer blocks a new background start. Missing, expired,
conflicting or ambiguous evidence fails closed. A lost reply cannot replay a
committed handoff, and a failed transaction retains the waiting state.

## Verification and limitations

- Eight additional regression cases; 26/26 focused tests, including rollback,
  preflight binding, duplicate turns, cross-runtime claim race, and authorization.
- 593/606 assistant checks pass; the same 13 checks as the previous baseline
  are blocked by missing generated dependencies or excluded routes.
- Added two-page Chromium storage acceptance; execution deferred.
- Full Android compilation, packaged worker size, actual WebView sharing,
  native authorization and physical notification/voice acceptance remain deferred.
- No new dependencies, schema changes, API endpoints, polling or scheduler.
- Native Focus alarm ownership, stale alarm reconciliation, unattended cues,
  completion events and automatic continuation remain outstanding. Background
  starts stay gated on cue preferences; this does not prove no stale alarm exists.
