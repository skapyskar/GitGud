# RC5 graph receipt lifecycle — bounded archival

This source-only continuation addresses the graph-capacity blocker recorded in the Stage 10 acceptance ledger. It is not a claim that the original roadmap milestone 11 scope is complete. The original exact milestone 11–16 definitions were unavailable when choosing this checkpoint.

## Verified prior acceptance

The user reported all five real Chromium/IndexedDB scenarios passing on the exact 753-file Stage 10 acceptance-preparation baseline: cross-tab mutation admission, out-of-order and duplicate acknowledgement handling, cross-tab cancellation, page reload without replay of an uncertain outcome, and cross-tab automatic Focus/audio with simulated device ports. Earlier full laptop tests, TypeScript, lint and Android compilation passed as reported in the Stage 10 ledger. This is not live backend or physical Android acceptance.

## Policy

- Retain 256 active graph journals per account. On a new review at that limit only, attempt to move one eligible graph to an account-local archive (maximum 4096 archived graphs). Do not scan the archive during automatic continuation.
- Eligibility requires expiry of the original review, exact valid graph/account identity, no claimed/rejected/uncertain node, no recorded uncertain alarm outcome, and no linked outbox mutation. Applied and cancelled nodes are retained verbatim; any waiting node is permanently closed by archival, even if the system clock later moves backwards. No pending or ambiguous effects are evicted.
- The complete journal and archival timestamp are stored under a separate metadata prefix. The old active key is removed, and the new review inserted, in one IndexedDB transaction. No automatic deletion of historical receipts, no migration, and no network calls. If capacity cannot be reclaimed safely, fail closed. A conflicting archive key also fails closed.
- Archived graphs cannot be reinstalled or dispatched. Exact historical status is available under the existing account and session restrictions. Already-recorded task acknowledgements can still be validated against the archived graph; original mutation receipts are retained and cannot authorize new writes. Dual active/archive records or malformed archive records are rejected.

## Verification

Run the existing full unit suite, TypeScript, ESLint, and the extended real-browser integration runner. A sixth browser case exercises concurrent admission at capacity, archival, duplicate ACK, reload and no replay. The isolated unit tests exercise actual production journal/admission/reconciliation functions using a transactional IndexedDB model. Physical acceptance is still separate.

## Remaining boundaries

The 4096 task-operation receipt cap is unchanged; the archive is also finite. No automatic deletion, server-side retention, export or user-directed purge policy is added. Graphs with rejected/uncertain effects are retained for further review. The bounded archive relieves active graph pressure but does not establish unlimited retention. Stage 10's other capability and acceptance gaps remain open. Signed Preview 5.1 APK and production backend remain unchanged.
