# RC5 Stage 10D3C1 — Foreground Focus runtime ownership

Baseline: Stage 10D3B (678 exported source files). Source-only increment.

The foreground mobile timer now uses a storage-first transition engine for start, pause, resume, stop, duration adjustment, task/duration selection and status. The render countdown derives elapsed time from its deadline; it no longer writes the timer snapshot every second. The same-runtime start guard reads persisted state, not a stale React closure. Failed or unverifiable writes do not acknowledge a successful transition. Invalid persisted snapshots are preserved and rejected rather than silently deleted.

Reviewed Focus workflow continuation retains the durable claim, account/session/current checks, original expiry and one-shot receipt. It writes the timer through the same engine before projecting the result to a mounted component. The projection event does not execute a timer. No mounted listener is required for the timer state to persist. An interruption after claim is not automatically retried. A timer start acknowledgement is historical, not a statement about its current status or completion cue delivery.

## Boundary

This is a foreground WebView runtime, not a native Android timer service. Its synchronous storage port is serialized only within one JavaScript runtime. Do not enable mutations in the background worker against this port: the existing localStorage key is device-wide and does not provide cross-WebView compare-and-set or account-scoped ownership. A single durable account-scoped native or transactional authority, migration of legacy session state, native authorization and notification/expiry delivery are still necessary before enabling background Focus execution. The foreground timer's optional cue and assistant rule notifications still rely on the mounted component. No claim is made of guaranteed background wakeups, notification delivery, or rule execution.

## Verification

Strict TypeScript checking of the transition engine and modified TS/TSX transpilation; focused tests for persisted start without a listener, failed writes, repeated claims, stale starts, pause/resume/adjust, expiry and read-only status. Assistant regression baseline comparison: 565 passed vs 559, same 13 dependency/export-blocked checks. Full app compilation, Android compilation and physical acceptance are deferred. No new dependency, server route, table or network lane.
