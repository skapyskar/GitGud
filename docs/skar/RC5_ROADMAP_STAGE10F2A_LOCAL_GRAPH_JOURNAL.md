# Stage 10F2A — Durable local graph journal

The exact Stage 10F1 source checkpoint is the baseline. This is a persistence and admission increment, not activation of arbitrary local DAG dispatch.

`localGraphJournal.ts` stores a separate immutable reviewed graph and node progress in the existing account-scoped IndexedDB `meta` store. It supports 1–8 nodes, unique node/operation identities, explicit dependency edges, bounded literal JSON input, a maximum ten-minute review window and a cap of 256 stored graphs per account. No graph is evicted automatically. The original legacy workflow receipt format and running paths are unchanged.

- Install only via an explicit trusted review adapter that validates all capabilities and inputs. Reinstallation cannot replace the graph or reset claims.
- Claim only a waiting node with all parent receipts applied. Recheck the exact review identity, session callback, account profile, current device write policy, expiry and capability-specific authorization in the transaction.
- Record a trusted adapter's evidence only for the exact operation ID and claim token. Exact repeated evidence is idempotent; conflicting evidence fails. Acknowledgement may be recorded after review expiry in the same current session, but no new effects are admitted after expiry.
- Cancel all waiting nodes atomically while preserving claimed and terminal nodes. A claim without evidence is uncertain, including after a restart; no reclaim or blind retry is provided. Failed/uncertain branches cannot release descendants. Independent nodes are still eligible unless cancelled.
- Decode rejects malformed graph topology, duplicate operation IDs and claims, impossible dependency progress, invalid timestamps and mutated review identities.

The journal is intentionally not a native grant, effect verifier, planner, scheduler, outbox adapter or public endpoint. Trusted capability adapters must verify actual evidence before calling it; the caller must enforce the original session nonce and current admission policy. A capability ID or evidence string alone is not proof of execution. Do not connect model output directly to this API. No existing effects have been switched to it. General graph review/UI, native authorization, atomic task/timer integration, effect reconciliation, lifecycle dispatch and physical acceptance remain pending. Existing local workflows remain bounded to two edits plus one terminal capability.

Tests use the isolated transactional IndexedDB model, not real cross-WebView storage or native effects. No schema migration, permission, dependency, network lane, APK or deployment is introduced.
