# RC5 Stage 10E2 — two prerequisites, one terminal capability

Supported explicit forms: two independent edits on distinct ordinary tasks joined by `and`, then either `and then report the confirmed changes` (plural), or an existing supported Focus suffix. Single-task workflows remain unchanged. Deterministic input avoids the provider; the structured planner accepts only exact literal clauses, exact order and consent. The mixed plan has two or three typed elements. No arbitrary DAG, sequential edit chain plus terminal, or additional device capability is admitted.

Both edits are queued atomically on the device, not atomically applied on the server. The terminal-after-all marker distinguishes a two-prerequisite receipt from an older single-prerequisite receipt. All authoritative acknowledgements must match the immutable payload and version, and no matching outbox entry may remain. An incomplete, rejected, conflicting or uncertain prerequisite never releases the terminal action. Both historical field values are reported only after both confirmed ACKs. Per-step status remains available on partial failure. Existing one-shot Focus authority, nonce, expiry, native grants and alarm intent protocol remain unchanged. There is no new scheduler or automatic retry of an effect.

Examples:
- `rename DSA to Algorithms and set OS to tier A and then report the confirmed changes`
- `rename DSA to Algorithms and set OS to tier A and then automatically start focus for 25 minutes in background`

Verification: simulated IDB tests cover out-of-order ACKs, replay, partial rejection, malformed receipt, contradictory outbox, exact model consent and one-shot background start. Native proof target cardinality test added. Full application compilation and lint, live model behavior, physical acceptance and deployment remain pending.
