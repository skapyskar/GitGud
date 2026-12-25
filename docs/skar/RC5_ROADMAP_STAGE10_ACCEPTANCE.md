# RC5 Roadmap Stage 10 — consolidation and acceptance ledger

Source baseline: Stage 10F4, 750 exported files. This is acceptance preparation, not a declaration of physical or live backend acceptance. The signed Preview 5.1 APK and production backend are unchanged. The exact reviewed snapshot remains the authorization boundary; no previous consent is widened.

## Evidence and gates

| Area | Current evidence | Required acceptance |
|---|---|---|
| Local graph and legacy compound edits | Atomic outbox admission, dependency-closed receipts, simulated IDB regression | Real Chromium / WebView persistence, actual sync idempotency |
| Task graph execution | One to four distinct ordinary priority edits, ordered or independent; optional inventory or Focus/audio suffix | Test actual task versions, conflict, lost reply, account revocation |
| Foreground device effects | Shared Focus authority and playback adapter, simulated alarm/audio port | Physical Focus timer, alarm and playback acknowledgements |
| Background graph | Explicit independent priority edits then one unlinked Focus; fresh native mutation grant | Actual hidden app post-conversation trigger, session/lock/ownership fences |
| AI planning | Tool-free bounded priority paraphrases; deterministic syntax zero calls | Real compatible backend and live provider fixture/opt-in evaluation |
| Reminder save/schedule | Exact request lookup, explicit separate Android scheduling authorization, delivery receipt | Database route acceptance; actual scheduled notification and cancellation; no duplicate on lost ACK |
| Routine execution | Exact reviewed server-only routine; separate supported device snapshot expansion | Database run fingerprint and version mismatch tests; physical snapshot execution |
| General recovery | Claims and uncertain outcomes prevent blind replay; original task mutation IDs retained | Interruption after effect before receipt; restart and cross-runtime evidence |

## Automated acceptance (isolated, no production credentials)

Run from repository root. The normal unit suite is the user's existing `node --test --test-reporter=spec tests/*.test.mjs`. Run TypeScript and ESLint first. The latest reported laptop checkpoint (10F4) passed the dot reporter without failures; its output did not include a numerical summary. Stage 10F3C explicitly reported 987/987 and Android JVM/release Java compilation passed. No native code changed at 10F4 or in this test-only patch.

With a locally installed Chromium executable (or an already installed Playwright Chromium):

```sh
CHROMIUM_PATH="$(command -v chromium)" node tests/local-graph-indexeddb.integration.mjs
CHROMIUM_PATH="$(command -v chromium)" node tests/local-workflow-indexeddb.integration.mjs
PLAYWRIGHT_CHROMIUM_EXECUTABLE_PATH="$(command -v chromium)" node tests/skar-focus-authority-browser-acceptance.mjs
node --test tests/workflow-reconciliation-sync.integration.mjs
```

If the executable is named differently, specify its absolute path. The first runner uses a fresh browser context and synthetic accounts, actual IndexedDB and production graph/receipt/Focus modules, simulated HTTP ACKs and native effect ports. It tests cross-tab admission, out-of-order/duplicate ACKs, cancellation, page reload after uncertain read, and an automatic Focus/audio chain. It does not claim native WebView or OS process-death coverage. Existing browser harnesses cover legacy receipts and Focus authority. No live HTTP backend is contacted by the new fixture.

## Integrated backend gate (deferred until release acceptance)

Use a fresh disposable loopback PostgreSQL `gitgud_test` database, generated Prisma client and repository migrations. Set both `DATABASE_URL` and `GITGUD_TEST_DATABASE_URL` to the same isolated database, not a production DB. Never run migrations or integration cleanup against production. Existing runners: `tests/workflow-plan.integration.mjs`, `tests/workflow-status-recovery.integration.mjs`, `tests/reminder-chat.integration.mjs`, `tests/routine-route.integration.mjs`, `tests/android-sync.integration.mjs`. Check the individual runner prerequisites before invocation (some need a running local app). The reviewed-server-only fingerprint guard and new AI `task_graph` plan variant have unit/structural coverage but need targeted database/API acceptance; existing route suites alone must not be counted as proof of those specific cases. Verify actual cross-account lookup rejection, stale fingerprint rejection, original request/mutation idempotency, delivery conflict, and server-side result binding. Live model calls are a separate opt-in gate; no real provider secrets are needed for browser tests.

## Physical acceptance (deferred, one integrated candidate)

Use disposable tasks/routines and a test account, not existing personal reminders or timers. Record candidate APK hash, backend revision, account/session binding, request IDs (redacted in shared logs), before/after durable status and actual effects. Cover independent task ACKs, sequential edits, manual/automatic consent isolation, background Focus after native grant, cancellation before claim, app/worker interruption after claim, restart without duplicate timer/audio effects, alarm and reminder delivery, account switch and lock-state behavior. Confirm actual device state independently from Nova's historical acknowledgement. Verify old signed APK and production deployment remain unchanged until explicit promotion authorization.

## Release blockers versus capability scope

Blockers: failing automated checks; unsafe or duplicate effects; stale/cross-account authorization; lost/corrupt evidence; incompatible backend contract; missing physical acceptance of advertised device paths. Full backend and physical verification are not complete. A device claim and external effect remain separate commit boundaries; uncertainty must remain visible rather than replaying the effect. Storage limits (256 graphs/account, 4096 task receipts) require a retention policy before claiming indefinite use. Existing graph discovery is foreground lifecycle/post-conversation driven, not persistent scheduling.

Scope boundaries: unrestricted AI DAGs, arbitrary mixed server/device routines, general reminder/routine nodes in the task graph, dynamic device task selection and background audio or sequential task graph admission are not implemented. The routine snapshot path creates no server routine-run history. These may be deferred only if the agreed release scope is explicitly bounded; do not label the original unrestricted roadmap complete. Record the acceptance decision separately. Next roadmap work can proceed without deploying or installing intermediate builds, but Stage 10 acceptance remains open.

## Subsequent browser acceptance evidence

The laptop run on the exact 753-file acceptance-preparation checkpoint reported PASS for all five real Chromium scenarios. The graph lifecycle continuation adds a sixth archive-capacity scenario; its browser execution is still pending. No live backend or physical effects were tested by these scenarios. See `RC5_GRAPH_RECEIPT_LIFECYCLE.md` for the new bounded retention policy and remaining limits.
