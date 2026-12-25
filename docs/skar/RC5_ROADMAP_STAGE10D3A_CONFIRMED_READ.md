# RC5 roadmap Stage 10D3A — task edit and confirmed-change read

Source-only increment after Stage 10D2. Stage 10 remains incomplete.

## Contract

Canonical requests such as `rename DSA to Algorithms and then report the confirmed change`, `set DSA to tier A and then report the confirmed change`, and `move DSA to tomorrow and then report the confirmed change` compile locally to one reviewed ordinary-task edit and a read-only projection of its acknowledged result. The existing shared proposal slot, account/nonce checks and mutation authorization fence remain authoritative. Native proposal parsing expects exactly one target for this exact canonical suffix, otherwise retains the two-target workflow contract. Raw internal envelopes do not authorize an action.

After confirmation, one outbox mutation and one receipt with `readAfter: "confirmed_change"` commit atomically. No separate device effect, polling, model call, sync route or database migration is introduced. Only a matching APPLIED server acknowledgement establishes the historical edited field, via the existing exact payload, account, identity, version and ACK validation. Pending, conflict, rejection and uncertain evidence do not produce a confirmed read. Manual conflict reapplication remains a separate operation. `workflow status` reads the result on demand from the same account's durable receipt. It is not a live task read, and no unsolicited speech or notification is delivered after synchronization. Existing two-edit receipt shapes remain compatible. Arbitrary reads, automatic Focus/audio starts, general mixed-capability AI plans, and arbitrary DAGs remain unsupported in the local workflow engine.

## Verification

- Six new assistant regression cases, including explicit parser/routing, single-target approval, historical result, lost/malformed evidence, priority/date, and background account fencing.
- Actual shared sync engine exercised with a mocked server and simulated IndexedDB, including lost response and stable mutation-ID replay for the mixed workflow. Temporary schema-derived enum stubs are not shipped.
- Native envelope test extended; full native compilation, native JSON proof handling, real-browser IndexedDB, full application type checking/build, live provider/server and physical acceptance are deferred. Source export lacks generated Prisma and installed dependencies and excludes the realtime-token route.
