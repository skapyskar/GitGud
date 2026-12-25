# RC5 Stage 10E9A — Exact reminder save reconciliation

## Scope

An explicitly typed `reconcile reviewed reminder` in the active Android app can reconcile an uncertain, already-claimed reminder save during its original ten-minute approval window. It does not submit another creation request or schedule a notification. Stage 10E8 reviews authorized server persistence only; they are not retroactively expanded into Android scheduling consent.

The existing authenticated `GET /api/assistant/reminders` accepts one optional validated `clientRequestId` query parameter. The exact lookup uses the authenticated account and request ID composite unique key, independent of the capped active inventory. The lookup is read-only, rate-limited, and returns no matching record for another account. The ordinary inventory response is unchanged. A matching immutable record with an active status can confirm the earlier save. Missing, cancelled, malformed, mismatched or legacy inventory responses leave the original outcome uncertain, not failed. A missing record is not proof that an in-flight POST will never commit.

The client requires the original claim, session nonce, account ownership, valid original review window, confirmed prerequisites, and absence of contradictory outbox entries. Its acknowledgement transaction revalidates the exact original receipt and latest workflow pointer. Concurrent lookups may read the server more than once but can commit at most one local acknowledgement. No automatic retry, creation replay, notification scheduling, new network lane or schema change is introduced.

## Verification

Isolated assistant reminder workflow suite: 13/13 passed, including six new recovery tests. Wider assistant suite: 689/702 passed; the same 13 failures as the Stage 10E8 isolated source baseline. Full TypeScript checking remains blocked by missing framework and generated Prisma dependencies. The changed core client modules report no diagnostics. The disposable-PostgreSQL reminder chat integration test now includes exact lookup, cross-account denial, malformed/repeated query rejection and no-mutation assertions; it was not executed in the isolated source environment. Full local lint, application compilation, backend deployment, actual authenticated lookup acceptance and physical device acceptance remain pending.

## Deferred

Android scheduling requires a new explicit review and a durable scheduling/receipt recovery design. No scheduling or notification delivery is implied by successful server-save reconciliation. The exact GET lookup requires the corresponding backend code to be deployed before the client can use it; old backends returning an inventory list fail closed.
