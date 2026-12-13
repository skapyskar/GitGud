# Skar 2.0 project handover

## Current continuation — provider context hardening
- Escaped untrusted JSON and explicit boundaries now cover prior conversation turns, saved preferences, scene data, imported content, OpenAI-compatible tool results, Gemini function results and routine drafts. Provider instructions distinguish current user intent from historical prose and tool/application data; standard capability validation and approvals remain in place.
- Source checkpoint: `da31fdc`.
- Verification: focused context/validation tests 17/17; `task-transactions.integration.mjs`, `workflow-plan.integration.mjs`, `routine-route.integration.mjs`, and `reminder-chat.integration.mjs` passed using disposable PostgreSQL and synthetic provider outputs; `npm test` 332/332; lint, TypeScript and `git diff --check` pass.
- Evidence limits: this checks framing and deterministic state paths, not resistance of a live model to prompt injection. No live provider, hosted Realtime, physical Android or production database was used.
- Preserve the user’s dirty Android Gradle edit, `.env.local`, `.hallmark/`, `output/`, supplied root master prompt and local release/remote-test notes. No release, deployment, APK installation or production action occurred.

## Current continuation — compound task metadata resolution
- Corrected a local routing gap for compound rename/priority commands: if a target is missing or ambiguous in IndexedDB, return the existing `needsOnlineResolution` signal. The compound operation remains all-or-nothing locally; tests assert no queued writes and unchanged cached rows. `VoiceAssistantDock` uses its existing provider/server resolver only when online AI is enabled and clears stale local dialogue state before falling through.
- Focused verification: `tests/offline-and-assistant.test.mjs`, `tests/assistant-local-routing.test.mjs`, and `tests/assistant-local-language.test.mjs` passed 73/73. Closure: `npm test` 324/324, full lint, TypeScript no-emit, Next production build (43 static pages), and whitespace checks passed. The focused test validates handoff intent, not provider execution or live intelligence.
- Follow-up browser acceptance extended the authenticated UI test with the same compound cache miss. Request-specific synthetic provider received it; the UI returned a no-change response and disposable PostgreSQL confirmed both rows stayed unchanged. Updated trace: `DEVICE_BROWSER_ACCEPTANCE_TRACE.json`. This verifies route handoff/no partial write only, not live model or task-resolution execution.
- Preserve uncommitted `android/app/build.gradle`, `.env.local`, `.hallmark/`, `output/`, `SKAR_MASTER_REPAIR.md`, and local release/remote-testing notes. The latest source checkpoint before this correction was `ca6ecb2`.

## Accelerated remaining implementation — closure evidence — 2026-12-10

- Final closure commands: `npm test` passed 270/270; `npx tsc --noEmit` passed; `npm run lint` completed with zero errors and one pre-existing warning at `tests/workflow-plan.integration.mjs:211`.
- The repository capability consistency test passed, and `docs/skar/capability-inventory.json` parses. The consolidated manual/integration checklist is [ACCELERATED_IMPLEMENTATION_ACCEPTANCE.md](./ACCELERATED_IMPLEMENTATION_ACCEPTANCE.md).
- The database-backed reminder creation scenario was added but not run because `GITGUD_TEST_DATABASE_URL` is unavailable. No live provider calls or physical-device testing were done for this continuation; no Android build/install, production access, push, or deployment occurred.
- New local checkpoints in this continuation: `a80c978` music controls; `8f0149b` habit occurrence lifecycle; `6999980` provider reminder creation; `33e7585` voice readiness boundaries; `6ffc2d9` capability inventory reconciliation. User edits, `.env.local`, `.hallmark/`, `output/`, Android build configuration, and physical/remote acceptance notes remain outside these commits.

## Accelerated remaining implementation — offline language, capability and voice phases — 2026-12-10

- Phase 1 offline language support is carried by the existing deterministic parser, discourse/domain routing, versioned task-choice clarification and correction/negation guards. It improves common paraphrases without adding a mandatory model. It remains bounded English-pattern and lexical matching, not general semantic inference; ambiguous candidates still require a choice.
- Phase 2 capability additions in this continuation are checkpointed: shared provider/routine music seek/shuffle/repeat (`a80c978`); versioned habit-occurrence skip/restore (`8f0149b`); account-scoped provider reminder creation (`6999980`). Prior phase work also exposes Fam analytics and provider reminder reads. The matrix/inventory now reflect these surfaces. Reminder cancellation stays on the owning device; server-side creation is not an OS schedule receipt.
- Phase 3 voice retains the single-session controller, Vosk same-breath wake handoff, bounded endpoint settings, transcript finalization, confidence-gated spoken approvals and visible touch interruption. The current OS `SpeechRecognizer` path does not expose PCM for application AEC; running Vosk concurrently would create a second microphone owner and risks echo-triggering. Acoustic barge-in therefore remains unimplemented pending a single-owner capture design and physical validation. No Android hardware acceptance is claimed.
- Focused evidence for these implementation phases: music/habit/reminder tests passed (41/41, 24/24, and 34/34 respectively); focused lint, TypeScript and JSON/whitespace checks passed. Reminder PostgreSQL integration could not run because `GITGUD_TEST_DATABASE_URL` is unavailable. No install, device test, provider request, production access, push or deployment occurred.
- Acoustic barge-in remains unimplemented. The current Android path divides mic capture between OS `SpeechRecognizer` and Vosk wake `SpeechService`, while TTS has a separate audio-focus owner; it has no shared app-owned PCM/AEC interruption path. Implementing this requires a single-owner full-duplex capture design and physical acoustic validation. No competing recorder was added.

## Accelerated implementation — provider reminder creation — 2026-12-10

- Added `create_reminder` to the existing provider capability registry. It reuses `createReminderForUser`, now shared with the authenticated reminder POST route, and preserves account ownership, future-time horizon, timezone validity, optional task ownership and idempotent `clientRequestId` replay.
- The provider must supply an ISO timestamp with explicit UTC offset. Account timezone defaults from the active app context. The result says when a reminder is saved pending device reconciliation and explicitly does not assert OS scheduling or delivery. Cancellation stays with the existing device-bound handler; server-only cancellation could leave a notification active on a phone.
- Updated the canonical inventory and matrix. Focused capability and reminder-policy tests passed 34/34; focused ESLint, `tsc --noEmit`, JSON parsing and `git diff --check` passed. The authenticated synthetic-provider/PostgreSQL scenario was extended to assert persisted reminder state and no fabricated delivery, but it could not be run because `GITGUD_TEST_DATABASE_URL` is unavailable. No provider request or physical-device test was made.
- The reminder API now shares validation/persistence with the provider service. Existing API input already requires valid explicit timestamps through `Date.parse`; it now also requires an explicit ISO offset to avoid server-local interpretation.

## Accelerated implementation — habit occurrence lifecycle — 2026-12-10

- Exposed `set_habit_occurrence` through the existing provider tool registry. The request requires a task-scoped conversation, exact weekly-habit task ID, current template version, explicit calendar date and skip/restore boolean. The executor reuses `setHabitOccurrenceSkippedForUser` inside the account-scoped task transaction and records a request/idempotency receipt.
- `search_tasks` now returns the task version needed for safe follow-up edits. Occurrence changes explicitly store database NULL for generic undo because the existing undo dispatcher cannot compensate this operation; restore is a separate explicit inverse and never edits the recurring template.
- Updated the existing capability inventory and matrix. Focused capability checks pass 24/24; focused ESLint and `tsc --noEmit` pass. Existing task-service integration tests already cover skip/restore/XP/version semantics but were not rerun against a disposable database for this provider surface. No browser/provider or physical-device acceptance was run.
- Residual concern: the task service uses the application host's local calendar day boundary. The assistant tool requires an explicit `YYYY-MM-DD` but non-host account timezone behavior is not yet verified. Do not claim account-timezone correctness until that contract is normalized and tested.

## Accelerated implementation — shared provider/routine music controls — 2026-12-10

- Extended the existing `audio.music.control` contract to expose absolute seek, shuffle and repeat through the claimed device-action path already shared by one-off provider workflows and saved routines. The same mounted browser/Android player adapters are called; no player or executor was added.
- Input validation is channel-specific and rejects extra fields. Seek is bounded to 0–86,400 seconds; shuffle requires a boolean; repeat accepts `off`, `one`, or `all`. Positive receipts must match the observed post-action position or mode. Existing playback controls are unchanged.
- Focused tests passed 41/41 across routine schema/receipt checks, claimed routine device-client mapping, local audio commands, and typed-workflow validation. These exercise mocked mounted-player state; they are not browser workflow E2E or Android hardware evidence. Full regression/lint/typecheck are deferred to the final milestone closure.
- Exact provider/routine track selection, Android ambience, acoustic barge-in, physical Android verification and remaining non-audio capability gaps stay open. The matrix and inventory were updated; no remote or production operations occurred.

## Accelerated remaining implementation closure — 2026-12-10

- Local checkpoints created in this continuation: `dfd175b` offline intent handling; `3b894b4` scoped Fam analytics; `d0fd6a2` voice transcript finalization; `7015a28` offline next-task guidance; `c1ec844` proactive/efficiency boundaries; `5a75b65` capability matrix and inventory reconciliation; `82828a8` opt-in cached morning briefing; `c42144d` offline task-title clarification; `186ed40` local-timezone deadline correction. No remote operations were performed.
- Latest closure checks: full automated test suite passed 263/263; full ESLint completed with zero errors and one existing warning in `tests/workflow-plan.integration.mjs:211`; `tsc --noEmit` passed. Focused offline language/routing tests passed 38/38 and assistant-rule tests passed 9/9. The disposable Fam PostgreSQL assertions remain unrun because no `GITGUD_TEST_DATABASE_URL` was available.
- Implemented slices do not close every requested phase: offline reasoning remains deterministic and phrase-bounded; Fam analytics is online-only and DB execution evidence is pending; acoustic barge-in and task/deadline-triggered proactive actions remain unimplemented; recommendation is advisory over cached data. Existing provider limits were source-reviewed, not performance-measured. A local opt-in cached DAY_START summary is now available when its template token is explicitly inserted; see the dated addendum below.
- No full physical, Android, live-model, or deployment acceptance was performed in this continuation. Physical acceptance remains deferred by the user. Existing historical browser/device evidence elsewhere in this handover retains its own stated boundaries.
- Acoustic barge-in remains unimplemented. The current Android path divides mic capture between OS `SpeechRecognizer` and Vosk wake `SpeechService`, while TTS uses a separate audio-focus owner; it has no shared app-owned PCM/AEC interruption path. Implementing this requires a single-owner full-duplex capture design and device acoustic validation. No competing recorder was added. Provider latency, battery cost and notification delivery were not measured.

## Accelerated implementation — phase 2 slice, 2026-12-10

- Added `fam.analytics.read` / `get_fam_analytics` to the shared capability registry and online tool set. It reuses `getMembership`, `famDailyTotals`, `famMemberContribution`, and `famHabitDistribution`, which are also used by the existing membership-protected Fam analytics route.
- Fam selection is account-scoped: the request must provide an exact membership name, or the active screen must identify a selected Fam. Missing/ambiguous selection asks for clarification; non-membership returns no analytics. The result omits member/user IDs and is read-only. No reward spending was added.
- Updated the capability matrix and machine-readable inventory. Focused schema/context tests pass; disposable PostgreSQL executor assertions were added for selected-Fam and exact-name reads, result lengths, category aggregation, ID omission, and cross-account denial, but could not be run because `GITGUD_TEST_DATABASE_URL` is unavailable in this shell.
- Verification boundary: no database execution, browser chat journey, or physical-device test was performed for this slice. Physical acceptance remains deferred. Task/habit UI parity, reminder lifecycle commands, reward reads/spending, navigation/settings breadth, and other high-value gaps remain open for later bounded slices.

## Accelerated implementation — phase 3 voice slice, 2026-12-10

- Android recognition can now be explicitly finalized at the selected speech endpoint. If a turn expires after recognition returns, the transcript is preserved for review instead of being discarded. Ordinary commands accept valid non-empty transcripts even when the OS provides no confidence; voice approval still requires a finite `[0,1]` score of at least `0.75`.
- Wake word plus adjacent command remains on the existing bounded Vosk path. Touch-to-interrupt is retained. Acoustic barge-in is intentionally not implemented: `SpeechRecognizer` does not provide app-controlled PCM for echo cancellation, and running Vosk concurrently would introduce competing mic owners and TTS self-trigger risk. A single-owner AEC/VAD capture path requires separate design and physical validation.
- Focused voice lifecycle/endpoint/follow-up/speech tests pass (10/10), and focused ESLint plus whitespace checks pass. No physical test, native build or acoustic measurement was performed in this implementation phase.
- Broader application capabilities, acoustic barge-in, task/deadline proactive triggers, optimization, and final full regression/lint/typecheck remain open. Physical acceptance remains deferred.

## Accelerated implementation — opt-in morning briefing slice — 2026-12-10

- Added an explicit “Include today’s task summary” option to DAY_START notification rules. It inserts `{TODAY_BRIEFING}` into the user's existing message; rules without that token retain their text. Expansion is local and deterministic when Android schedules each occurrence.
- The summary uses only the cached task projection whose stored profile matches the active account. It counts open tasks scheduled for the occurrence's account-local date, weekly habits due that weekday (excluding a template whose dated occurrence already exists), overdue work and a deterministic first-up item. Output is bounded; no model call or mutation occurs. Successful account snapshot sync dispatches a rule reconciliation event; account changes continue through existing stale-notification cancellation.
- Focused `tests/assistant-rules.test.mjs`: 8/8 passed, including timezone/date selection, recurrence de-duplication, only-DAY_START expansion, bounded output and future scheduled-occurrence computation. Focused ESLint, `tsc --noEmit`, JSON parse and `git diff --check` passed.
- This implements a local opt-in notification template, not task/deadline-triggered proactive alerts or dynamic schedule/Focus recommendations. A cached projection may be stale until sync and reconciliation. Android OS delivery and physical-device behavior are unverified. No APK was built or installed.

### Morning briefing date correction — 2026-12-10

- Deadline timestamps are now mapped to calendar dates in the rule timezone, while canonical date-only scheduled fields retain their date. Due-today work is included with scheduled tasks, and a task with both a schedule and due time is counted once. First-up ordering uses explicit schedule time, then due time, then title within priority.
- `tests/assistant-rules.test.mjs` passes 9/9, including a Dec 10 Asia/Kolkata midnight boundary with scheduled-plus-due, due-only Backlog and prior-local-day deadline cases. Focused lint/typecheck/whitespace checks passed. This is deterministic unit evidence; notification OS behavior remains unverified.

## Accelerated implementation — offline task-title clarification — 2026-12-10

- Added token-overlap ranking as a fallback only after existing exact and substring title matching. It removes common task/action filler words and returns up to five eligible versioned task-choice cards; it does not choose or mutate a fuzzy result. Existing action-specific eligibility, stale-version checks and explicit choice handling remain in control.
- Focused offline language/routing tests pass 38/38. Focused ESLint, `tsc --noEmit` and `git diff --check` passed. The focused test covers candidate ordering, filler-word removal, skipped-item exclusion and ambiguity candidates; no end-to-end device acceptance was performed.
- This remains lightweight lexical resolution, not embedding/model-based offline semantics. Very short, ambiguous or no-overlap titles still require the user to restate the task; cached choices can be stale and are version checked on selection.

## Accelerated remaining implementation — working slice, 2026-12-10

- Corrected `VOICE_READINESS.md`: ordinary non-empty speech is not confidence-gated; spoken approvals still require confidence and the existing approval route.
- Expanded offline backlog and agenda reads to resolve conversational paraphrases through date/domain/discourse cues, while keeping negated, chained, and backlog-scoped mutation requests out of the fast path for entity-aware handling. Unambiguous supported backlog creation remains local.
- Closed a parser edge found during regression: `Create a task for today` no longer becomes a task titled `for today`.
- Added `productivity.summary.offline`, a read-only summary of cached XP, rank, coins and streak. It always labels the values as last synced and explicitly notes pending local changes; it does not claim detailed analytics or reward spending.
- Fixed local dialogue context so a resolved task reference is replaced by the current reply's single task or cleared. A new list/status/unrelated reply can no longer leave an older task ID eligible for a later “it/that” command; explicit choice cards remain separate.
- Updated the capability matrix and machine-readable inventory with the new offline progress coverage and its staleness boundary.
- Focused evidence: local language/routing, offline sync/gamification and assistant context tests pass (55/55); focused ESLint, `tsc --noEmit`, and `git diff --check` pass. These are parser/unit checks, not a full chat-route or physical-device acceptance.
- Phase 1 checkpoint covers bounded offline query/correction routing, stale entity-context clearing, offline progress summary, tests and inventory. Application capability breadth, acoustic barge-in feasibility, proactive intelligence, conversational quality, optimization and final closure checks remain open. Physical acceptance is intentionally deferred.

## Accelerated implementation — conversational next-task recommendation, 2026-12-10

- Extracted a pure offline recommendation from the chat component into `recommendNextOfflineTask`, operating only on the caller's cached account projection. It ranks overdue work first, then today's schedule, upcoming dated tasks and backlog; within a bucket it considers date, planned start, tier and title. Completed and skipped items are excluded.
- Updated the response to state why the selected item is recommended and to avoid claiming that there is nothing due when only upcoming work exists. The action is read-only and does not start Focus or change a task.
- Added deterministic tests for overdue, today's work, time slots, upcoming work, backlog and excluded completed/skipped tasks. The local language and routing suites passed 37/37; focused ESLint and `tsc --noEmit` passed. These checks do not validate recommendation quality against live account data or a model.
- Added `tasks.recommend-next.offline` to the capability matrix. This behavior is an advisory deterministic ranking over potentially stale local data; it is not intelligent scheduling or proactive notification.
- Conversational recommendation checkpoint: `7015a28`. Phase 4 proactive suggestions/briefings and Phase 6 broader request/context optimization remain partial; no polling, notifications or live-model calls were introduced. Physical Android acceptance remains deferred and unclaimed.

## Proactive and efficiency scope review — 2026-12-10

- Reconciled the matrix with existing opt-in rules: scheduled day-start/day-end/weekly notifications and Focus start/end triggers already have account-scoped history, quiet hours, expiry, deduplication and per-day limits. Android schedules local notices; web event evaluation requires the app to be open. Rule text is user-authored. No autonomous task writes or periodic model polling were added.
- The remaining proactive requests are not covered by that rule system: Skar does not yet generate task-aware daily briefings/deadline notices, dynamically recommend schedule changes, or deliver web rules while the app is closed. These require a reliable notification/event source and current local/account data; the present bounded event contract has no deadline/schedule-change trigger. They remain open rather than being represented by static user-authored messages.
- Provider efficiency was inspected in the existing path: context domains scope data retrieval, relevant history is filtered, history is limited to 9 messages and each message to 5,000 characters, provider rounds to 3, tool calls to 8, and requests have a 50-second turn deadline with per-request timeout/cancellation. Existing operation IDs/receipts provide retry protection. No additional cache or aggressive context truncation was added because follow-up context and pending approvals must remain intact.
- No live provider calls or hardware tests were performed. These are source-level findings, not latency or battery measurements. Physical acceptance remains intentionally deferred.
- Current phase 4/5/6 closure: proactive implementation remains opt-in and local, with cached briefings and existing event rules only; replies/action summaries remain on the shared chat route and use persisted outcomes; request budgets/context scoping remain the existing controls. No deadline-trigger polling, episodic-memory expansion, model caching, prompt truncation or battery work was justified without a safe shared trigger or measurable evidence. Exact implementation limits and intended manual checks are in `CAPABILITY_MATRIX.md` and `VOICE_READINESS.md`.
- Accelerated closure reconfirmed existing DAY_START/DAY_END/WEEK_REVIEW and Focus start/end rules, opt-in cached task briefings, receipt-grounded speech summaries, consent-gated saved preferences and bounded provider budgets. Task/deadline event triggers, dynamic scheduling advice, episodic memory and acoustic barge-in remain open. Live latency, token usage, battery and notification delivery were not measured; no new performance claim is made.
- Capability changes in the current continuation are captured by the provider reminder, habit-occurrence and shared music checkpoints near the top of this handover. Reminder creation is exposed through the provider; cancellation remains device-local. See the refreshed matrix/inventory for this corrected coverage.
- Documentation boundary checkpoint: `c1ec844`.

## Android-first hands-free voice lifecycle — 2026-12-08

This addendum continues from checkpoint `6cf1e81` on `dev/skar-2.0-checkpoints`; earlier checkpoints and acceptance artifacts are preserved.

- Added `VoiceSessionController` for a single turn identity and explicit idle/listening/processing/speaking/follow-up/cancelled/error lifecycle. Voice continues through the existing assistant chat and workflow path. Duplicate and stale recognizer callbacks are rejected before submission.
- Browser speech now provides interim transcript feedback and final confidence. Android publishes partial on-device transcript text and optional final confidence from the existing `SpeechRecognizer`; Android uses one bounded recognition operation per turn instead of the prior repeated recognizer restarts. Vosk wake keeps wake word plus adjacent command in one recognition result and hands off its confidence with the short-lived command.
- Recognition timeout (15/30/45 seconds) and silence endpoint (1/1.5/2/3 seconds) are user-selectable; filler-only recovery remains at least five seconds. Follow-up inactivity remains a separate bounded setting.
- Spoken approval requires confidence >= 0.75 and only invokes the existing scoped approval/cancel path when exactly one current preview is pending. Missing confidence fails closed. Corrections continue through the existing stale-preview invalidation and server authorization.
- Android TTS requests transient audio focus and stops on focus loss. The mic control now supports touch-to-interrupt, stopping TTS before recognition begins. This prevents self-recognition but does not implement acoustic barge-in or AEC. Spoken action summaries prioritize verified receipts and workflow status, and strip common internal identifiers, JSON fragments, URLs and code blocks.
- Browser acceptance was rerun with a synthetic Web Speech transcript and request-specific synthetic provider fixture. The transcript arrived unchanged at the authenticated chat route; the plan was inspected before dispatch; actual browser Focus/music state and two durable device receipts were asserted in disposable PostgreSQL. Full sanitized trace: `docs/skar/DEVICE_BROWSER_ACCEPTANCE_TRACE.json`. This is simulated speech/provider, real browser/application/database effects, not Android or live model evidence.
- Focused voice tests passed. Typecheck and focused ESLint passed before the last settings controls were added and will be rerun at closure. No Android device is attached; `java`/`JAVA_HOME` is absent, so native unit tests and debug APK build are blocked on this host. No install, push, deployment or production access occurred.

The physical-device checklist and current platform limits are in `docs/skar/VOICE_ACCEPTANCE.md` and `docs/skar/VOICE_READINESS.md`. In particular, wake listening remains opt-in, visible and OS-restricted; wake handoff requires an unlocked device. Tapping the mic interrupts speech, but acoustic hands-free interruption is not claimed.

Last updated: 2026-12-07

## Current state

Branch: `dev/skar-2.0-checkpoints`. Existing checkpoint history and historical evaluation documents are preserved. The changes in this continuation are local only. Keep `.env.local`, `.hallmark/`, and `output/` out of Git.

The current implementation builds on the existing typed workflow executor and the saved-routine device adapter:

- Workflow plans persist their validated identity, scene, step IDs, completed results and receipts. Continuation revalidates the plan and account, restores completed results for `$result` references, and refuses to repeat completed, running, waiting-device, or uncertain steps.
- Approval-gated provider plans stop at the approval boundary. After approval, the existing continuation validates the saved plan and resumes dependent steps once. Superseded approvals and duplicate continuation are rejected.
- Routine drafts and run cards are retained by assistant session synchronization. A pending draft can be conversationally saved, cancelled, corrected, or identified as unsaved when the user asks to run it. Standalone follow-up classification is bounded to the pending routine reference; unrelated utterances are not confirmations. Save and run remain separate actions.
- Preference commands use the account-scoped memory API and honor memory consent. Short-term chat context remains separate from durable preferences. Date-only lookup uses account-local dates; task-title cleanup only removes scheduling fragments when structured schedule fields support it.
- Simple backlog reads remain available through the offline local command path.
- Provider-generated one-off plans can now resolve the signed-in user's highest-priority unfinished task, pass that result into Focus, then hand Focus/music actions to the same claimed-device client adapter and receipt endpoint used by routines. The plan pauses between device actions, persists receipts, and resumes only from the confirmed result.
- Exact device receipt retries are acknowledged from the persisted receipt without re-running the device effect. A conflicting receipt is rejected. A failure or uncertain outcome stops the workflow without replay.

## Universal application control coverage — 2026-12-07

The existing capability inventory and matrix now map 7 page routes, 76 exported API methods across 57 route files, 36 major UI operations, 11 application domains, and 7 Android bridge/service entries. These are source mappings; the matrix deliberately labels partial domain parity and distinguishes unit/database evidence from live provider and hardware verification. The authoritative detail remains `capability-inventory.json` and `CAPABILITY_MATRIX.md`, rather than an added duplicate inventory.

Selected batch: **read saved reminders and recorded device receipt state through Skar chat**. The new `list_reminders` read-only tool calls the extracted `findActiveRemindersForUser` query shared with `GET /api/assistant/reminders`. Account scope comes from the authenticated route; tool schema accepts no user/account ID; the result omits internal IDs and explicitly says receipt state does not prove OS delivery. A dedicated `reminders` context domain prevents reminder-only requests from attaching task/timetable data. Reminder creation/cancellation remains in the existing Android/UI flow, not silently expanded into provider mutations.

`tests/reminder-chat.integration.mjs` uses synthetic provider output at the model boundary, but exercises the actual authenticated chat route, provider tool round, shared executor, workflow ledger, and disposable PostgreSQL. It asserts the provider receives the reminder tool but not task search, scene data excludes task/timetable records, only the signed-in account's reminder is returned, the workflow step records `assistant.reminders.read` as completed, and reminder rows remain unchanged. This is deterministic production-path integration, not live-model or Android delivery evidence.

The local startup guide now sources ignored `.env.local` and reuses `NEXTAUTH_SECRET` without printing it, instead of regenerating the secret on restart. The local `gitgud_test` database is loopback-only and all 28 migrations were already applied; no production database was used.

The gap list is bounded to eight ranked items in the existing inventory. Only reminder inspection was implemented in this batch; provider reminder mutations, full Focus/audio parity, complete task/habit lifecycle, Fam administration, richer analytics/rewards, broader settings, and sync conflict repair remain partial/deferred.

### Browser acceptance addendum — 2026-12-07

An additional isolated browser run used a detached worktree at `b35fb79`, an isolated migrated database (`gitgud_ui_accept_20261207`), synthetic account/tasks and a provider-boundary fixture. The actual assistant UI and authenticated routes were used. A task priority request produced a search/update proposal; the visible approval control was clicked. Before approval the task remained tier A; afterward the database showed tier S and the lower-priority task remained tier C. The workflow ledger recorded completed search/update steps and an update receipt. This is synthetic-provider browser acceptance for one approval flow, not live intelligence.

The attempted browser request to start Focus on the highest-priority task and pause music did not yield a Focus/music plan in the persisted trace. It instead left an unrelated task-update proposal awaiting approval, with no Focus/audio steps or receipts. It remained unapproved and did not change task state. This is a failed acceptance journey and a concrete routing/provider-fixture mismatch; do not describe it as a successful device handoff. Full sanitized trace and retest instructions are in [BROWSER_CAPABILITY_ACCEPTANCE.md](BROWSER_CAPABILITY_ACCEPTANCE.md). The temporary browser server exited; the existing port-3000 app and database were left untouched. Physical Android and live-model outcomes remain unverified.

### Verification boundaries

- Reminder chat integration: synthetic provider, authenticated test fixture, disposable PostgreSQL; executed and persisted-state asserted.
- Reminder API query: shares the extracted service; account isolation asserted by the assistant executor integration.
- Live free-model request: not run for this capability.
- Native Android notification delivery and claimed-device behavior: not exercised.
- Closure checks on this change: `npm test` passed 240/240 tests; `npm run lint` passed; `npx tsc --noEmit` passed. The separate synthetic-provider reminder chat integration passed against disposable loopback PostgreSQL. No live-provider, physical Android, or OS notification-delivery acceptance was performed.

## Evidence and limits

The provider-to-PostgreSQL/device route test uses synthetic model responses and simulated device receipts. It verifies the production provider dispatcher, saved plan, account boundary, typed dependency resolution, workflow state, action logs, device step receipts, exact receipt replay, conflicting receipt rejection, and final task/Focus/music workflow state. This is deterministic integration evidence, not live-model or physical Android acceptance.

Saved-routine integration tests exercise the claimed-device route, authorization, receipt contention, replay, interruption, and uncertain-outcome handling. Unit tests cover follow-up classification, result-reference handling, workflow transitions and no-replay behavior. Memory, local backlog, session sync, and timezone tests remain in the repository suite.

`tests/memory-route.integration.mjs` separately exercises the authenticated preference API against disposable PostgreSQL. It verifies save/read/update/remove persisted state, consent-disabled rejection, and cross-account update protection. Conversational phrasing is parsed by the production preference classifier before the API operation.

The app was observed serving `http://127.0.0.1:3000/dashboard` in this local session. The local acceptance database is disposable `gitgud_test`; all database integration scripts assert the loopback host and database name before connecting. No production data or migrations were used for these checks.

No live provider request or physical Android action was performed in this continuation. Device receipts in automated tests are simulated. This does not establish live-model accuracy, native Focus success on a phone, or Android notification delivery. The prior `MANUAL_ACCEPTANCE_TRANSCRIPT.md` is absent from `docs/skar`; historical evaluation artifacts and reports were not rewritten.

## Local manual retest

See [LOCAL_ACCEPTANCE.md](LOCAL_ACCEPTANCE.md) for database setup, disposable account details and app startup/shutdown. The development server was already running at `http://127.0.0.1:3000` at the latest check; if it is stopped, use the documented startup procedure.

1. Configure an authorized free OpenRouter model through Assistant settings or the environment described in `LOCAL_ACCEPTANCE.md`. Do not put keys in chat or Git. Stop at the first provider quota error.
2. Create an unsaved routine draft. Try `Yes, save it`, `run it` before saving, `make it 30 minutes`, `discard this draft`, and an unrelated query such as `show my backlog`. Expect save/run to remain separate, correction to update the draft proposal, cancellation to leave it unsaved, and unrelated text not to confirm it.
3. Request a task priority change followed by a dependent action. Approve the visible proposal, then inspect workflow history: the approved task update should have one receipt and the remaining action should run once. Reapprove/retry and confirm no duplicate mutation.
4. Request `Find my highest-priority task, start a 25-minute Focus session linked to it, then pause music.` On a browser with the GitGud device event handlers and Web Locks, expect the exact task ID/title to be linked, a claimed Focus receipt, then a claimed music receipt. If an action cannot be confirmed, the workflow must stop for review rather than replay. Hardware verification should be performed on Android separately.
5. Save, retrieve, correct and remove a preference with memory enabled, then repeat with memory disabled. Verify the API's stored preference list; disabled memory must not persist a preference, and preference removal must not change task rows.
6. Check local-date task lookup around midnight in `Asia/Kolkata`, weekly recurrence weekdays, title cleanup, offline `show my backlog`, and clarification for ambiguous task selection. Confirm unsupported compound requests are disclosed without partial writes.

## Verification for this continuation

- Full regression suite: **234 passed, 0 failed** (`npm test`).
- Lint: passed (`npm run lint`).
- TypeScript: passed (`npx tsc --noEmit`).
- Focused workflow, routine follow-up and device-client tests: **27 passed, 0 failed**.
- Disposable PostgreSQL integration scripts all passed: `tests/routine-route.integration.mjs`, `tests/task-transactions.integration.mjs`, and `tests/workflow-plan.integration.mjs`.
- `tests/memory-route.integration.mjs` passed against disposable PostgreSQL; it is an integration script and is not included in the 234-test `npm test` count.
- `tests/workflow-plan.integration.mjs` executed synthetic provider responses through `runAssistantTurn`, then the authenticated workflow device route. Persisted assertions verified the top-priority task ID/title, Focus and music step order, completed workflow steps, two device receipts, exact receipt replay, conflicting receipt rejection, and account isolation.
- Approval integration verified the task remained unchanged before approval, changed after approval, the dependent backlog task was created once after continuation, and duplicate continuation did not replay it.
- Routine follow-up classifier tests cover conversational save/cancel/run and prove unrelated backlog questions are not confirmations.
- `git diff --check`: passed. The codebase-memory coverage snapshot for the changed execution paths had no recorded gaps; this is best-effort metadata, not proof of source completeness.
- Local PostgreSQL container remains running. `.env.local` was checked without printing values and points only to loopback database `gitgud_manual` with TLS disabled. The development server has been restarted and `http://127.0.0.1:3000/dashboard` returned HTTP 200.

The database/device/provider tests above are deterministic integration checks with simulated provider output and simulated device receipts. No live provider request or physical Android action was performed. No APK was built or installed, no production migration was run, and no push/deploy occurred.

The reviewed checkpoint created for this continuation is recorded in the final message. The worktree also contains the earlier routing, memory, routine, workflow-resume and task-normalization changes requested in this goal. `.env.local`, `.hallmark/`, and `output/` were excluded from the checkpoint.

## Unified device control and voice readiness — 2026-12-08

This continuation extends the existing capability registry, typed workflow, routine allowlist, claimed-device routes, browser event handlers, and native adapter. It does not add another executor, timer, or player.

### Root cause and changes

- The earlier Focus/music acceptance failure was caused by the synthetic provider fixture returning a `tasks.search -> tasks.update` proposal for the Focus/music request. The stored plan had no Focus/audio steps and remained awaiting approval; no unrelated task write occurred. A request-specific fixture now accepts only the exact Focus/music request and returns the reviewed `tasks.priority.resolve -> focus.start -> audio.music.control` plan. The integration asserts that plan and its order before executing any simulated device receipt.
- The actual mobile-width browser check found that generic task creation intercepted `Add 5 minutes to my focus timer`. Recognized Focus and audio controls are now reserved before generic task parsing. Single-action Focus controls also reach the existing desktop timer event adapter; mobile reuses its existing local command handler. The added Playwright script verifies Focus start, remaining-time query, pause/resume, duration adjustment and stop, plus music play/status/volume/pause against mounted UI state.
- Focus adjustment receipts now include the actual applied delta and previous duration. The UI clamps both remaining time and session duration to supported bounds; a successful receipt must prove the state transition. Duplicate receipt comparison canonicalizes JSON object key order while preserving array order, matching PostgreSQL JSONB semantics.
- Capability inventory/matrix now distinguish application support, local assistant parsing, provider/routine shared subset, integration evidence, browser UI evidence, and physical Android verification. Music track selection/seek/shuffle/repeat remain local-only; Android ambience is not exposed through the native MediaSession adapter.

### Evidence for this continuation

- `tests/skar-device-browser-acceptance.mjs` passed on the authenticated disposable account at `http://127.0.0.1:3000` using headless Chromium at mobile width. Observed Focus state and music player controls were changed by assistant commands. This verifies browser-local timer/player handlers, not provider planning or a durable device receipt.
- `tests/workflow-plan.integration.mjs` passed using request-specific synthetic provider output against disposable PostgreSQL. It asserts the validated plan before action and verifies resolved highest-priority task linkage, ordered workflow completion, durable simulated device snapshots, account-bound claim, duplicate claim rejection, exact replay, and conflicting receipt rejection. These are simulated device effects, not browser or Android hardware effects.
- The shared browser preview host was unavailable. No physical Android hardware acceptance or live model call was performed. The full linked Focus/music provider journey through the browser UI is still unverified; the test suite evidence must not be represented as that journey passing.
- `VOICE_READINESS.md` records speech, wake, TTS, audio-focus and native integration points plus platform limits. The wake service remains explicit opt-in and Android 12+ assistant-role gated.

### Re-test guide

Run `node tests/skar-device-browser-acceptance.mjs` against the local disposable app after supplying `SKAR_BROWSER_USERNAME`, `SKAR_BROWSER_PASSWORD`, `SKAR_BROWSER_BASE_URL` and `PLAYWRIGHT_CHROMIUM_EXECUTABLE_PATH`. For provider/database receipts, run `tests/workflow-plan.integration.mjs` with `GITGUD_TEST_DATABASE_URL` pointed at the disposable loopback database. The latter injects synthetic provider/device outcomes. To close the remaining acceptance gap, run the exact request-specific fixture through the actual browser chat and mounted device adapters, and separately test physical Android wake/audio/timer behavior.

## Runtime reliability addendum — 2026-12-07

Round 3's named transcript was not present in `docs/skar`, so this addendum records independently reproducible checks rather than claiming a verbatim replay. The local synthetic account is `skar_manual_test` in the disposable `gitgud_manual` database. No production account or data was accessed.

### Traced causes and changes

- **Latest-operation summaries:** the chat UI previously had no direct path from “what exactly did I change?” to the approved-operation receipt. Approval acknowledgements now retain the originating request ID; the receipt endpoint returns only allowlisted changed task fields from completed approval logs. The chat summarizes committed values from that receipt, reports pending/partial/unknown states distinctly, and avoids inventing a change when no committed receipt exists. Unit and authenticated disposable-database tests cover the allowlist and committed-only behavior.
- **Preference CRUD:** chat preference commands call the existing account-scoped memory API. The UI now checks the saved record returned by create/update and the actual delete result before claiming persistence. The GET route returns no durable preferences while consent is off but preserves existing stored rows; delete reports not-found if no row was removed. Browser chat verification saved, read, updated and removed one synthetic preference; the final API read showed memory enabled and zero saved preferences. Database integration also covers consent gating and cross-account isolation.
- **Conversational approval:** only a standalone affirmative or cancellation matching exactly one current approval card on the latest assistant message takes the follow-up path. Affirmative uses the existing `/api/assistant/approve` endpoint; cancellation uses the existing scoped cancel endpoint. Multi-clause answers and a missing/superseded approval do not authorize. Focused classifier tests cover these boundaries. The live provider quota was exhausted before a fresh approval proposal could be generated, so conversational commit and its UI receipt summary remain unverified in this session.
- **Browser Focus handoff:** the claimed-device adapter dispatched `gitgud:start-focus`, but the desktop dashboard had no listener. `DailyBoard` now validates supported Focus durations, marks the event handled, and opens the existing timer in running state; the timer exposes its dialog role. A browser event check observed a 15-minute Focus timer and its Pause control, then paused and closed it. This verifies the dashboard event/timer adapter only; it does not verify the full authenticated device receipt flow, music playback, or Android hardware. The existing music event handler was not replaced.
- **Calendar date serialization:** offline UI task writes passed a browser-local-midnight `Date` into the sync queue, serializing (for example, Asia/Kolkata Dec 7 midnight) as `2026-12-06T18:30:00Z`. The assistant's date-only query uses the UTC calendar range for Dec 7, so that queued timestamp fell outside the range. `taskApi` now serializes `scheduledDate` and `plannedDate` `Date` values as the browser's `YYYY-MM-DD` calendar key before queueing; the existing sync date-only path stores the day within the assistant query window. A regression test covers this exact India midnight boundary. Existing provider date-only normalization remains UTC-midnight, and existing title-normalization tests remain in place.
- **Provider resilience:** a browser chat read of “What is currently in my backlog?” returned the five actual open backlog titles and distinguished them from scheduled daily/weekly work. The account was configured for `openrouter/free` with online AI enabled. A subsequent priority-change request returned the provider's free-limit error; no approval appeared and a direct read confirmed the target remained tier A. No further provider requests were made after the quota error. Deterministic local task/backlog paths remain available without model access.

### Browser and persisted-state evidence

- The local browser served `/dashboard` over the signed-in synthetic account.
- Backlog chat returned five items; direct PostgreSQL inspection showed those five records had `type=BACKLOG`, with no changes made by the read.
- Preference chat sequence: `Remember that I prefer concise test summaries`; `What do you remember about my preferences?`; `Change preference "I prefer concise test summaries" to "I prefer concise progress summaries"`; `Forget preference "I prefer concise progress summaries"`. The UI reported each result, and the final authenticated memory API returned `enabled=true`, `memories=[]`.
- A live free-model priority request stopped at the displayed quota error. Direct DB read showed `Skar test: prepare project proposal` remained tier A. This is a safe no-mutation outcome, not a successful approval journey.
- The dashboard device event showed a running 15-minute timer with Pause. No claimed device workflow initiated this manual UI event, so it is not counted as device-receipt acceptance.
- The disposable test database has 28 applied migrations and no pending migration. Targeted preference and receipt integration scripts passed against loopback PostgreSQL; the Asia/Kolkata boundary regression was added for closure checks.

### Remaining limits and retest

The free provider quota blocked live approval-preview generation. Consequently, latest-change summary via a newly committed provider approval, conversational approval/cancel against an actual preview, multi-step device receipt behavior, and live provider recovery remain unverified here. `MANUAL_ACCEPTANCE_ROUND_3.md` was absent, so use the available manual acceptance guide and synthetic test account rather than claiming Round 3 replay. No physical Android test was performed. The handover should not be read as evidence that all six acceptance journeys passed.

After free quota becomes available again, retest only: (1) propose a tier change and answer `Yes, please`; confirm the scoped approval commits once; (2) ask `What exactly did you change?` and check the actual saved field value; (3) approve/cancel a second preview with unrelated text first and confirm that unrelated text cannot authorize it; (4) create a dated task at local midnight and verify its day in dashboard and assistant search; (5) run the claimed Focus/music workflow only where the browser adapter is available, checking receipts separately from the visible timer/audio state. Do not retry the provider during quota exhaustion.

### Linked Focus/audio browser acceptance retest — 2026-12-08

The historical failed trace was reproduced as a fixture-selection/output issue: the generic synthetic response produced a task search/update proposal for the Focus/music request. The update awaited approval; no mutation was committed. It did not establish a production-model or device-handler defect.

A request-specific deterministic provider fixture now emits only the typed dependency plan `tasks.priority.resolve -> focus.start -> audio.music.control`. `tests/skar-device-provider-browser-acceptance.mjs` holds the plan before execution and proves its exact contents before releasing it. The runner creates disposable account/task data in loopback `gitgud_manual`, starts the actual local app in a temporary worktree, signs in through the browser UI, sends the compound request through authenticated chat, and exercises the production provider dispatcher, workflow executor, claimed-device route, mounted timer/audio handlers and PostgreSQL. It asserts there are no persisted steps or task mutations before release; afterward the resolved top-priority task is linked to an actually running 25-minute browser timer, music is actually paused, all three workflow steps are committed/completed, two state receipts are durable, and no task row was changed. A lower-priority task remains unchanged.

The same authenticated UI run verifies Focus status/pause/resume/duration adjustment/stop and music status/volume/play/next/previous/pause. Missing-handler outcomes are simulated and correctly report unavailable. Sanitized trace: [DEVICE_BROWSER_ACCEPTANCE_TRACE.json](DEVICE_BROWSER_ACCEPTANCE_TRACE.json). Detailed reproduction and evidence boundary: [BROWSER_CAPABILITY_ACCEPTANCE.md](BROWSER_CAPABILITY_ACCEPTANCE.md).

This is a passing **synthetic-provider browser** acceptance with observed browser effects and database receipts. It is not live-model acceptance. Android hardware, MediaSession state, always-on wake, physical audio focus and TTS interruption remain untested. No APK was built or installed. The stale matrix/inventory statements that called the browser journey unavailable have been reconciled; provider track selection/seek/shuffle/repeat and Android ambience remain gaps.

## Native hands-free voice closure — 2026-12-08

Unified voice lifecycle and speech changes are recorded in [VOICE_READINESS.md](VOICE_READINESS.md), with exact evidence and physical retest steps in [VOICE_ACCEPTANCE.md](VOICE_ACCEPTANCE.md). At closure, `npm test` passed (253/253), `npx tsc --noEmit` passed, and `npm run lint` passed with zero errors and one existing warning at `tests/workflow-plan.integration.mjs:211`. The request-specific browser acceptance passed through synthetic speech/provider output, authenticated chat, the real browser Focus/music handlers and disposable PostgreSQL receipts. This verifies browser effects, not live-model intelligence or Android speech/device behavior.

At the prior voice-milestone closure, the first Android build attempt found Java missing. A temporary checksum-verified Temurin JDK 21 was then used without changing system configuration; `testDebugUnitTest assembleDebug` passed and produced `android/app/build/outputs/apk/debug/app-debug.apk`. The Android JVM reported six tests passing. The later physical readiness findings and present installation gate are recorded below. Older handover paragraphs above describe earlier acceptance state; the dated readiness note and `ANDROID_PHYSICAL_ACCEPTANCE.md` are current.

## Physical Android acceptance readiness — 2026-12-08

ADB sees a realme RMX5108 / Android 16 device. The isolated `com.gitgud.app.physicaltest` debug package is installed side-by-side; the original package and its data remain untouched. The disposable account authenticated through the app and reached the loopback reverse-tunnel backend. A typed local backlog read returned five cached tasks with the tunnel removed. The user granted microphone access and physically spoke foreground requests; Skar recognized them and returned the task list. One contextual follow-up initially failed while the local Next server was down; after restart, an ambiguous follow-up asked for clarification, and an explicit reference to “the one task you just found” correctly identified “Compiler revision.” This demonstrates foreground speech and a context-recovery path, alongside a reproduced weak-context case; it does not establish a measured TTS/recognition latency. Notifications remain denied, Google remains the selected assistant, and wake, cross-app, approvals, Focus/music and interruption tests are open. The original debug APK remains byte-for-byte preserved. See `ANDROID_PHYSICAL_ACCEPTANCE.md` for the detailed ledger.

## Remaining functional completion — 2026-12-10

This bounded implementation pass continued from `f90069e` on `dev/skar-2.0-checkpoints`. Local checkpoints created in order:

- `c9cd289` — safe offline compound task/habit creation using a structured local interpretation and one IndexedDB batch transaction; network synchronization remains per-operation and idempotent.
- `2b2cfb9` — exact-title conversational reminder cancellation on the device that owns the scheduled notification IDs; ambiguous, missing, unknown, or unsupported reminders do not mutate.
- `284e91f` — shared provider/routine playlist search and dependency-based exact music selection. Selection revalidates the canonical title at device handoff and requires a receipt for the matching playing asset.
- `74fbb0a` — schedule previews now include optional task-linked Focus suggestions derived from estimates. Scheduling still uses saved availability, deadlines, priority, estimates and dated/recurring commitments; changes remain approval-gated.
- `16759f5` — daily briefing date semantics now include explicit overdue backlog deadlines and keep date-only deadlines due through the account-local day. Briefings can include the next task/habit and an optional Focus duration from cached state.
- `e8a3116` — passive visible-dashboard sync polling reduced from every 30 seconds to every 60 seconds; startup, reconnect, visibility return and explicit sync remain immediate.

Focused evidence: local/offline changes passed 48 tests and TypeScript at their checkpoint; reminder parser passed 2 focused tests plus TypeScript and lint; playlist/audio/routine/workflow checks passed 42 tests plus TypeScript; schedule/weekly-availability checks passed 14 tests plus TypeScript; rule/schedule checks passed 19 tests plus TypeScript. Final full-suite/lint/typecheck results are appended after closure checks. Tests involving workflow device execution use simulated results unless explicitly identified otherwise.

The current voice implementation already includes bounded Vosk wake-to-command handoff, a single foreground Android recognizer, configurable endpoint and session timeouts, stale/duplicate callback rejection, follow-up turns, confidence-gated spoken approval and touch interruption. Acoustic barge-in remains deferred: the Android recognizer does not expose a PCM stream for app-controlled echo cancellation, and running the separate wake recognizer concurrently would create microphone contention. No acoustic barge-in, OS notification delivery, live-provider quality, or new physical Android outcome is claimed by this pass.

Remaining proactive gaps include per-task deadline-triggered notifications, event-driven free-interval Focus recommendations, web background push and broader commitment triggers. The dashboard polling optimization trades up to one minute of passive cross-device discovery latency for fewer recurring requests. Existing restrictions on account/security actions, Fam administration, Android ambience and unsupported platforms remain in force.

Closure checks for this pass: `npm test` passed 278/278; `npx tsc --noEmit` passed; `npm run lint` completed with zero errors and one warning at `tests/workflow-plan.integration.mjs:211` (`no-unused-expressions`). `git diff --check` passed for reviewed phase files. One stale compound-parser expectation was updated to include the canonical track title returned for exact device-side selection validation. Physical Android and live-provider acceptance remain deferred.

At start of this pass, unrelated worktree edits and local-only files included `android/app/build.gradle`, `docs/skar/ANDROID_PHYSICAL_ACCEPTANCE.md`, a user-edited paragraph in this handover, `.env.local`, `.hallmark/`, `output/`, and `docs/skar/REMOTE_ANDROID_TESTING.md`. They were preserved and excluded from the implementation checkpoints.

### Proactive briefing refinement — 2026-12-10

The account-matched opt-in DAY_START summary now names up to two overdue tasks and two due-today tasks, reports the next future scheduled commitment on that local date with local time, and retains its optional task-linked Focus estimate. This renders from the existing cached snapshot during Android rule reconciliation; it does not add polling or task mutations, and it can be stale until the next sync. It improves the user's morning deadline/commitment alert but does not schedule an individual alarm at each task deadline. Focused rule tests pass 11/11; focused ESLint and TypeScript pass. Android notification delivery is not verified. The source/test/matrix/ledger checkpoint is committed separately; this handover remains mixed with the pre-existing user paragraph edit and is deliberately unstaged.

### Remaining functional completion continuation — 2026-12-10

- Added bounded offline compound metadata changes: exact-title task rename/priority clauses resolve against the cached account snapshot, merge compatible edits on one task, and validate all expected versions before one IndexedDB enqueue transaction. Missing/duplicate targets, conflicting clauses, negation, unsupported operations and mixed destructive requests queue nothing. The immediate UI response labels queued changes as pending sync; the server still receives separately idempotent writes.
- Added an explicit local “try syncing my changes again” path through the existing account-scoped sync engine. Offline devices do not request; conflict/rejection outbox entries block retries and direct the user to the sync panel. The assistant then reports only current queue state and never exposes raw transport errors.
- Focused local language/routing/outbox tests passed 54/54 after the target-resolution test was added. Final `npm test` passed 285/285, `npx tsc --noEmit` passed, and `npm run lint` had zero errors plus the existing warning at `tests/workflow-plan.integration.mjs:211` (`no-unused-expressions`).
- New local checkpoints: `8c3bc7d` offline compound task metadata updates; `0de3b5c` guarded explicit sync retry; `58bc1b5` exact/unique target resolution and conflict regression coverage.
- Proactive deadline assistance remains an opt-in cached DAY_START briefing (bounded overdue/due-today titles, next local-time commitment and optional task-linked Focus estimate). Per-task deadline-time alarms remain unimplemented because current rules have no task-deadline event lifecycle that can safely reschedule/cancel device notifications as tasks change; adding a second scheduler was avoided. OS delivery remains unverified.
- Acoustic barge-in remains disabled/deferred: Vosk and Android `SpeechRecognizer` have separate mic ownership, and the current Android recognizer does not provide PCM for app-controlled echo cancellation. A single-owner capture/AEC pipeline and physical validation are prerequisites; no acoustic interruption feature or hardware success is claimed.
- New changes use deterministic cached/offline behavior only. No physical test, live provider, remote environment, APK build/install, production data, push or deployment occurred. Existing unrelated build config, physical acceptance notes, `.env.local`, `.hallmark/`, remote-testing notes, `output/`, and this mixed handover file remain uncommitted and preserved.

### Proactive briefing deadline-time detail — 2026-12-10

`{TODAY_BRIEFING}` now appends account-local due times to timed due-today task titles. Date-only deadlines remain date-only, and the bounded summary continues to derive from the cached account task snapshot. The rules suite passed 11/11; TypeScript, focused ESLint and `git diff --check` passed. This improves the opt-in morning briefing; it is not a per-task deadline alarm and does not verify OS notification delivery. The code/test/matrix/phase-ledger changes are being checkpointed; this mixed handover remains unstaged.

### Offline mixed task compounds — 2026-12-10

The local fast path now supports bounded, fully understood compounds that combine task/habit creation with existing-task rename or priority changes. Existing task targets must each match one cached account task exactly, and current versions are checked before any batch is queued. Creates and updates are validated together and appended through one IndexedDB transaction; if any operation is malformed or stale, none of that request's writes enter the outbox. Local results are explicitly queued, and later network sync is still per-operation/idempotent rather than globally atomic. Destructive, negated, ambiguous or unsupported mixed clauses remain on clarification/online routing. Focused language/routing/outbox suites pass 56/56; TypeScript and whitespace checks pass. This is local deterministic evidence only; it does not establish server, live-model or Android acceptance.

### Current-task conversational references — 2026-12-10

The common task-reference parser now recognizes short descriptions such as “the one task you just found” and “the task I just created” as the current task selection. The existing local task executor still checks that selected ID against the current account snapshot before applying a correction; no title search is inferred from the phrase, and historical references are not treated as current. Focused language/routing tests, TypeScript, lint and whitespace checks pass. This is software-level reference resolution; live dialogue and Android speech acceptance remain deferred.

### Offline semantic title clarification — 2026-12-10

Offline task-title candidate ranking now normalizes a small lexicon of related terms (for example, review/revision) before computing overlap. This path only offers versioned candidates for explicit user selection. Exact unique title matching remains required for mutation, so synonyms cannot directly update the wrong task. The focused language/routing/outbox suites pass 60/60; TypeScript, focused lint and whitespace checks pass. This is bounded lexical assistance, not general language understanding.

### Remaining functional completion closure refresh — 2026-12-10

- New checkpoints: `e8345af` (mixed offline create/update compounds), `039470c` (natural current-task references), and `d3dc083` (offline synonym candidate ranking).
- Closure verification: `npm test` 291/291; `npm run lint` 0 errors with the existing warning at `tests/workflow-plan.integration.mjs:211`; `npx tsc --noEmit` passed; `git diff --check` passed.
- The existing capability matrix and phase ledger record remaining limits. Physical Android and live-model acceptance are still deferred. Individual task-deadline alarms and event-triggered suggestions are absent; acoustic barge-in remains deferred pending safe single-owner echo-cancelled capture and hardware validation.
- Existing unrelated Android/build edits, local credentials/artifacts, remote-test notes and `output/` remain outside commits. This handover retains the pre-existing user-edited text and stays uncommitted.

### Final major feature implementation — 2026-12-10

- Implemented opt-in Android per-task deadline/overdue notifications, configurable lead times and quiet hours, dismissed-alert replay suppression, and reconciliation on snapshot sync, app startup/resume, setting/permission checks and account switch. Date-only task deadlines use the current device timezone's calendar-day end; timestamp deadlines remain instants. OS delivery/reboot behavior remains unverified.
- Implemented opt-in event-driven suggestions from cached overdue tasks, near commitments and feasible schedule gaps, plus short next-task suggestions after Focus completion. A missing timer event producer was found and fixed; timer completion now emits one event carrying its linked task ID. Suggestions are read-only, deduplicated by device-local date and capped at three/day; no model polling occurs.
- Improved the existing schedule planner with explicit soft time-of-day preferences and more specific unscheduled explanations. Hard availability/deadline/commitment constraints still take precedence; the planner remains greedy.
- Wired clause-level offline interpretation into real chat routing. Supported task/habit creation and exact-target rename/priority compounds are bounded; unsupported, negated, ambiguous, conflicting or incomplete mutation clauses queue nothing. This is deterministic lexical interpretation, not general semantic intelligence.
- Focused checks across offline language, Focus, contextual suggestions, deadline alerts, scheduling and capability inventory passed 62 tests; TypeScript and changed-file ESLint passed. Full closure checks remain pending.
- Acoustic barge-in remains unimplemented and disabled. `SpeechRecognizer` does not expose PCM for app-controlled echo cancellation, while Vosk owns a separate capture path that is stopped during dictation. A single-owner PCM/AEC/VAD pipeline, TTS echo-source rejection and physical speaker/headset validation are prerequisites; no hardware result is claimed.
- Existing checkpoints for deadline notifications, contextual suggestions and soft scheduling are `35be98b`, `fea6966`, and `d1aa260`. Focus-event wiring is `7533e88` plus the linked-task follow-up `54580ea`; structured offline interpretation is `1d51f7d`. Matrix/ledger/checklist updates are pending their documentation checkpoint. Existing unrelated Android build config, physical acceptance edits, `.env.local`, `.hallmark/`, `output/`, the remote-testing note and this mixed handover remain preserved and unstaged.

### Final major feature closure refresh — 2026-12-10

- Final closure: `npm test` passed 304/304; `npx tsc --noEmit` passed; `npm run lint` had zero errors and the existing warning at `tests/workflow-plan.integration.mjs:211` (`no-unused-expressions`). Focused local-language/routing/capability suites passed 74/74 after `61f26ca`; the deadline/context/schedule/Focus/inventory suite passed 62/62.
- Documentation checkpoint `7538f50` records the updated matrix/inventory. The phase ledger and acceptance checklist are being checkpointed after recording this final evidence. The final implementation checkpoint is `61f26ca`.
- Acoustic barge-in is precisely deferred: the active Android `SpeechRecognizer` does not expose PCM for app-controlled AEC, while Vosk wake capture is a separate microphone owner. No safe single-owner PCM/AEC/VAD replacement or hardware validation was performed. Per-task OS notification delivery is also unverified.
- No physical test, live provider request, APK install, production access, paid call, push or deployment occurred. Existing unrelated Android build configuration, physical-acceptance edits, local secrets/artifacts, remote-testing note, `output/`, and the mixed user-edited handover remain preserved and unstaged.

### Master repair continuation — session-bound wake commands — 2026-12-12

The named `dev/skar-2.0-checkpoints` checkout still had the older consume-on-read native wake path. Source tracing showed that its 120-second static command token was not tied to the authenticated account or browser session, and neither sign-out path cleared the native listener/event. The dock now passes the current account ID and a random browser-profile nonce to `wakeState`; Android stores only SHA-256(account ID + NUL + nonce), binds the command to that scope, and rejects/clears a command if the scope changes. The nonce survives WebView recreation in localStorage and is removed on explicit sign-out. Native sign-out clears the scope, pending command and wake-enabled setting, stopping background microphone listening until the user opts in again.

Focused evidence in the named checkout: `WakeSessionScopeTest` 2/2; `node --test tests/wake-session-nonce.test.mjs` 2/2; Android `:app:testDebugUnitTest --rerun-tasks --no-daemon` 11/11; targeted ESLint, TypeScript no-emit and changed-path `git diff --check` passed. No ADB device is attached, so installed-WebView crypto, physical mic shutdown and logout/re-login wake delivery remain unverified. This does not change backend authentication; the nonce is not authorization. No APK was rebuilt or installed. A separate dirty `gitgud-skar-repair` clone contains additional implementation, but has not been merged into this checkout; see [SKAR_MASTER_PROGRESS.md](./SKAR_MASTER_PROGRESS.md) and [SKAR_DIAGNOSTIC_LEDGER.md](./SKAR_DIAGNOSTIC_LEDGER.md).

### Master repair continuation — natural task-reference recovery — 2026-12-12

The user-supplied production screenshot shows “Mark my software engineering task done” failing with an exact-title miss. In this checkout, the parser recognized a completion request but the local executor's long-target branch used substring-only matching and skipped its bounded fuzzy-title candidate ranker. Task lookup now prefers substring candidates, then falls back to token-overlap/synonym ranking. Fuzzy matches only appear as explicit choices; they never directly authorize completion.

`node --test tests/assistant-local-language.test.mjs tests/offline-and-assistant.test.mjs` passed 52/52. The isolated IndexedDB regression confirms that the screenshot phrase yields two similarly named candidates with no outbox writes, then queues completion only for the explicitly selected task in the local projection. This is not browser UI, server commit/receipt, the user's actual cache, or physical Android acceptance. The dashboard initially caches the full task relation and startup synchronization reconciles later journal changes, but the actual screenshot account state was not accessed.

### Task-list follow-up continuity — 2026-12-12

The available device transcript showed “What are their titles?” failing after a count/list request. The online classifier ignored “their” as a reference, and local list responses retained no entity IDs. Local list/search replies now preserve a bounded list of the displayed task IDs, and an immediate local title/name follow-up resolves only that set from the active account's current cached projection. New unrelated turns clear those IDs. The online context classifier also inherits the previous task domain for referential title questions.

`node --test tests/assistant-context.test.mjs tests/assistant-local-language.test.mjs tests/offline-and-assistant.test.mjs` passed 64/64; targeted ESLint and TypeScript no-emit passed. The IndexedDB test verifies correct titles, exclusion of an unrelated task and no mutation. Browser UI, server restart behavior and actual spoken Android acceptance remain unverified.

### Fail-closed offline routing and timetable reads — 2026-12-12

The chat path previously fell back from an unresolved structured interpretation to `parseLocalCommand`, which could misread a duration-bearing “reading habit” as a one-off task. Also, when online AI was disabled, the clarify branch could still execute a parsed command. Both paths now require the structured interpretation and an explicit local route before execution. Habit-shaped ambiguity stays unresolved; selected task-choice buttons remain valid disambiguation. Local conversation references are scoped to the signed-in account and memory turns clear stale task context. Fully parsed weekday class/timetable reads use cached tasks offline rather than being intercepted as provider-only schedule work.

Focused context, route, language and IndexedDB tests passed 78/78; targeted ESLint, TypeScript no-emit and `git diff --check` passed. A real database/browser/physical run is still blocked/unverified; the loopback disposable DB connection could not be established, and no device/provider evidence is claimed.

### Preserve incomplete speech for user review — 2026-12-12

Android partial recognition could appear live, then disappear if the recognizer timed out or errored before a final transcript. The dock now preserves at most 240 characters in the input box and tells the user that those words were not sent or acted on. It does not execute partial speech; deliberate mic cancellation still clears it. Speech, local routing/context and offline regression suites passed 82/82; targeted ESLint and TypeScript no-emit passed. This does not prove Android hardware behavior.

### Wake recorder release acknowledgement — 2026-12-12

`GitGudSpeech.listen()` used to wait 250 ms after stopping `GitGudWakeService` and then start dictation without confirmation that Vosk had released its `AudioRecord`. This now waits for a one-shot callback from the service destruction path after listener shutdown/recognizer close. A 3-second timeout fails visibly instead of starting a second microphone owner; another mic tap is rejected and automatic wake re-arming is held while the old release acknowledgement remains outstanding. Added JVM tests for single-use callback semantics. Android test execution is blocked on this host because neither `java` nor `JAVA_HOME` is configured. Physical handoff remains unverified; no device was available. Focused routing/dialogue/offline/speech/wake suites passed 84/84; web TypeScript and lint checks passed.

### Online resolution when an offline task lookup misses — 2026-12-12

The user-supplied “Mark my software engineering task done” failure also had a cache-completeness path: when no exact or fuzzy task candidate existed in IndexedDB, the dock treated that local miss as final even with online AI enabled. The local executor now returns an internal unresolved-entity marker without writing; the dock sends that request through its existing authenticated provider flow, which flushes pending task changes and uses server-side tools. With online AI off, the response says the task was absent from the current offline list. Ambiguous cached matches still require a user selection.

An in-memory IndexedDB test confirms the fallback marker and unchanged unrelated row with zero outbox entries. The combined focused routing/context/offline/speech/wake suite passed 85/85; targeted TypeScript, ESLint and `git diff --check` passed. No authenticated server, live model, physical device or production data was used, so those outcomes remain unverified.

### Contextual preference correction and removal — 2026-12-12

The memory parser did not accept a natural correction lead-in (“Actually, change that preference to after 11 PM”) or map “the preference I just mentioned” to its immediately preceding saved preference. It now handles those bounded forms and still requires the target to uniquely match a persisted preference surfaced in the prior assistant reply. API writes remain authenticated, account-scoped and consent-gated. `node --test tests/assistant-memory.test.mjs` passed 4/4; targeted TypeScript, ESLint and diff checks passed. The DB integration suite exists for persisted CRUD/consent/account isolation but was not run because the disposable PostgreSQL service is unavailable; no row mutation is claimed.

### Transactional reminder and habit-occurrence receipts — 2026-12-13

The receipt endpoint and stale-workflow recovery had duplicated action allow-lists; both omitted `set_habit_occurrence` although it writes an action log. Reminder creation wrote an idempotent reminder row but had no corresponding action log. Reused the confirmed receipt list for workflow recovery, added both actual logged write capabilities, and routed reminder creation through `executeLoggedMutation` using the existing reminder service inside the same Prisma transaction. The operation ID is stable for a retry, so the existing replay contract is retained and the persisted record is coupled to a durable receipt. The disposable DB reminder chat integration now checks the committed workflow state and action receipt. Focused receipt/workflow/reminder-policy tests pass 25/25; TypeScript and targeted lint pass. Integration could not run because the isolated DB is not available. No reminder rows were changed; live/provider/browser/device acceptance remains unverified.

### Natural task search terms — 2026-12-13

Server-side task search previously required the whole query as one contiguous substring. Meaningful words from “Mark my software engineering task done” now become separate, bounded search clauses after removing command scaffolding. Each term is matched across title, notes and venue under the authenticated user and the existing status/list filters. Search remains read-only; it returns candidates and does not resolve ambiguity or grant authority to mutate. Task-search/local-language/capability tests passed 71/71; TypeScript, targeted ESLint and diff check passed. Actual persisted search and the physical screenshot workflow still need disposable DB/browser/device acceptance.

### Transaction acceptance fixture cleanup — 2026-12-13

The first isolated PostgreSQL 16 transaction-suite run found an unordered `DayLog.findFirst` assertion and then the analytics Fam fixture's owner FK during final cleanup. The daily summary now looks up its exact user/date key. Fam analytics uses a separate synthetic account; its Fam is deleted before that account. Outer cleanup also records cleanup errors without masking the original assertion and closes both DB clients. The transaction integration then passed end-to-end on `gitgud_test`; reminder chat, memory route, typed workflow, routine route and authenticated action receipt integrations passed too. The one orphan from the prior failed run was cleaned only after identifying the unique fixture Fam, associated UUID-style invalid email and fixture task. This is disposable-DB integration evidence only, not production or live-device acceptance.

The same transaction suite now includes the user-reported natural task phrase through `runAssistantTurn` with synthetic provider output. The real provider dispatcher searched the disposable DB by meaningful terms, completed the unique “Software Engineering Lab” row, and persisted completion. A second synthetic turn returned two close matches; the dispatcher rejected the model's chosen task ID and asked for explicit clarification, and both tasks remained open. This verifies provider/executor/database behavior, not a live model, authenticated chat UI or physical speech.

### Assistant habit skip/restore receipts — 2026-12-13

`tests/task-transactions.integration.mjs` now also drives `set_habit_occurrence` through `executeAssistantTool`, skips and restores the same dated occurrence, asserts persisted PostgreSQL state and two operation receipts. The first draft exposed a test-only invocation mistake (IDs are positional parameters), corrected before the passing run. Current isolated DB is the local `skar-repair-pg16` container on loopback port 32769, database `gitgud_test`; no production DB access. This updates earlier handover entries that said disposable integrations were blocked. Physical Android still needs a connected device and user acoustic participation; live-model results remain unverified.

## Master repair continuation — authenticated browser follow-up and date repair — 2026-12-13

- Fixed the browser-reproduced deferred move failure. A relative “it” target now captures only the current account-scoped task ID; asking for the move date preserves that ID across the clarification. Unrelated turns and account changes still clear the pending reference.
- Fixed an Asia/Kolkata date regression: passing `tomorrow.toISOString()` erased the local calendar day before `calendarDateInput` ran. `runLocalTaskCommand` now passes the `Date` value through the existing date-only serializer.
- Extended `tests/browser-sync.integration.mjs` with the exact natural-language task reference from the user screenshot, no-write-before-confirmation and one queued completion after confirmation; it also asserts the moved task's local calendar date before sync and authoritative state after sync. Updated stale assertions for queued/offline wording and complete API request shape. The final run passed in Chromium against local Next on `127.0.0.1:3392` and the disposable PostgreSQL 16 `gitgud_test` database. It is synthetic typed-browser acceptance; not live model or physical speech.
- Provider candidate note: the separate provider-security worktree's focused test file passed 14/14, but those source changes are not yet merged into this root checkout. No seven provider test failures were reproduced in the current root run; compare candidate source before integration. The PCM candidate remains unmerged due its recognizer-path replacement, missing AEC and absent native toolchain/device.
- Environment evidence: isolated Postgres container available; no ADB device was attached. `java` was not found. No provider credentials were read or used. No production DB, migration, APK install/build, deployment or publication occurred.

### Master-repair continuation — natural task target and current verification
- User screenshot captured “Mark my software engineering task done” followed by an exact-title failure. Added a general provider instruction to resolve task-name mutations through authenticated search and use only one unique result; the existing dispatcher rejects empty, ambiguous or mismatched result IDs. The original production session is not available, so the screenshot itself is not claimed fixed in live use.
- Disposable PostgreSQL integration passed after asserting the provider prompt contract: the exact request resolved and completed one “Software Engineering Lab” task; ambiguous similar tasks remained unchanged. The Chromium sync acceptance passed the same phrase with an explicit choice/no-write-before-confirmation and authoritative sync assertion. These are synthetic-provider and typed-input results.
- Current root closure checks: 315/315 automated tests, TypeScript, lint and diff-check pass. Browser sync integration also passed; no live model or physical phone evidence.
- Provider candidate remains isolated because its 14-test file passes but its own TypeScript check has three contract errors and the provider rewrite is broad. The current root has no reproduced seven provider-test failures. PCM/Vosk capture candidate remains unmerged pending compatible echo cancellation, native compilation and hardware tests.
- Blocked: current shell has no provider or Supabase Realtime credentials, no Java executable, and no connected Android device. Production operation/publication still requires the specified approval. Resume from `SKAR_MASTER_PROGRESS.md`; keep the current repair checkout canonical and do not merge dirty sibling worktrees wholesale.
- Checkpoint `f2a3d7c` on canonical branch `repair/skar-master-repair` records the natural-language task-resolution prompt/guard and database acceptance. The root still has unrelated/unreviewed dirty implementation and local artifacts; do not stage them wholesale.

### Consolidation disposition — 2026-12-13
- Canonical repair branch: `repair/skar-master-repair`. Checkpoints: `f2a3d7c` (provider task-name search contract and synthetic persisted-state test), `f309953` (diagnostic/progress/handover ledger), `ad8f9b7` (offline task references and browser/date acceptance).
- The estimated 69% is not verifiable against master acceptance. Hard DoD gates remain open: no physical Android/wake/TTS acceptance, no live model, no hosted Realtime, and no production-compatible signed release verification.
- Root current verification after latest prompt change: 315 tests; task-transactions integration against disposable PostgreSQL; Chromium sync acceptance; TypeScript/lint/diff checks pass. No claim of live provider, physical device or hosted Supabase.
- Sibling candidates remain unmerged for evidence-based reasons: workflow candidate focused test 14/14 but DB integration failed in bulk-move test section and candidate TSC reported four errors; provider candidate helper tests 14/14 but candidate TSC reported three errors; local-reference helper files lack completed caller/test integration; single-PCM native rewrite has no AEC/native/hardware verification. None of those failures imply a root suite regression.
- Root has remaining dirty implementation changes and local artifacts; preserve them. `.env.local`, `.hallmark/` and `output/` remain outside commits. No push, deployment, migration, install or publication has occurred.

### Master repair — versioned offline task references
- Current branch `repair/skar-master-repair`; code slice pending checkpoint at this handoff. `LocalReferences` are account-bound and expire after five minutes, carrying task ID/title/version from bounded local results. Ordinal/current follow-ups validate the current local row before writing; missing, expired, stale and foreign-account references fail closed. Unrelated turns and account changes clear the context.
- Focused in-memory offline suite: `tests/offline-and-assistant.test.mjs` passed 16/16, including ordinal selection and stale/expired/cross-account rejection. `tests/browser-sync.integration.mjs` exited 0 against the disposable PostgreSQL 16 app and now drives an actual typed chat search followed by “Mark the second one done”; it observed one completed fixture and one queued mutation. This does not prove live-model or physical voice behavior.
- Dev server was started only on `127.0.0.1:3392` for the acceptance run and has been stopped. No production or hosted Realtime data was used.
- Checkpoint `5a211db` contains the reviewed implementation, test and ledger changes. Closure checks: 316/316 tests, TypeScript, lint and diff-check passed. Continue the master repair using source slices with reproducible tests. Live-provider credentials, hosted Realtime configuration, JDK and Android device remain independent external gates.

### Master repair — server search, preference context and operation receipts
- Checkpoints `d642892` (account-scoped natural task search, shared receipt classification, idempotent reminder receipts, transaction-fixture cleanup and integration assertions) and `f1e5bc3` (contextual preference correction/removal parser and tests).
- Fresh disposable-PostgreSQL runs passed for `tests/reminder-chat.integration.mjs` and `tests/memory-route.integration.mjs`. Reminder replay returned the same durable action receipt without duplicate row creation; state and delivery disclaimers remain distinct. Memory integration verified consent gating, persisted CRUD and account isolation. Task transaction integration had already passed on this same isolated DB for Fam fixture cleanup, provider search/mutation and habit occurrence receipts.
- Full `npm test` remains 316/316; TypeScript, lint and diff-check passed before these code-only checkpoints (the checkpoint commits contain those exact tested changes). Live AI, hosted Supabase Realtime, native compilation/physical Android and production release remain unverified/blocked as previously recorded.

### Master repair — wake-session isolation checkpoint
- Checkpoint `d91186f` binds native wake tokens to the current account plus a cryptographic session nonce, clears native wake state on sign-out, waits for confirmed wake-recorder release before foreground dictation, and retains bounded uncertain partial speech for explicit user review.
- Focused JS tests: wake-session nonce and speech text/endpoint 6/6 pass. TypeScript, lint and diff-check exited 0 after final web-side changes. The voice ledger's previous Android JVM result is 11/11; it was not repeatable in the current host (no JDK/device). Treat the Java changes as source-checkpointed, not physical acceptance.
- The physical acceptance ledger includes the user's foreground speech report and the follow-up failure after local server downtime/restart. No quantitative recognition or latency measures, physical wake, notification, audio routing, acoustic barge-in, or locked/background evidence is available.
- Remaining uncommitted files: Android Gradle config/version/flavor, browser acceptance trace and device-provider browser script, local env/artifacts, root master prompt and prior release notes. Do not stage them without a separate scope review. Latest canonical branch is `repair/skar-master-repair` at `d91186f`; no push, deploy, production migration or APK installation occurred.

### Current checkpoint — 2026-12-13
- Canonical branch is `repair/skar-master-repair`, latest code/test checkpoint `36debe2`. The synthetic browser device acceptance runner and request-specific fixture are committed. Its fresh trace is `docs/skar/DEVICE_BROWSER_ACCEPTANCE_TRACE.json`.
- The run passed in temporary local Next.js + headless Chromium + disposable `gitgud_test`: the synthetic transcript reached authenticated chat, the expected dependency plan was asserted before execution, browser Focus and music handlers produced committed workflow state and durable receipts, and missing handlers did not report successful effects. Device controls were queried and exercised in-browser. No Android hardware or live AI was involved.
- Exact screenshot request “Mark my software engineering task done” is covered at browser and synthetic provider/PostgreSQL paths. Unique title match is applied only after resolution; ambiguous cached/provider results clarify without mutation. The user's production session was not replayed.
- Verification boundary: full `npm test` last passed 316/316 before this test-only checkpoint; the browser device acceptance passed after it. TypeScript/lint/diff checks were clean for the latest implementation snapshot. Re-run relevant final checks only after further source edits.
- Preserved outside commits: `android/app/build.gradle` user/config edit, `.env.local`, `.hallmark/`, `output/`, root `SKAR_MASTER_REPAIR.md`, and existing release/remote-test documents. No push, deploy, migration, production data access or APK install occurred. Live provider, hosted Supabase Realtime, JDK/Android hardware and production-release authorization remain blockers.
- Next: continue only acceptance-critical source repairs with focused reproductions; keep one compact progress ledger current. Do not convert this synthetic-browser result into live-model or physical acceptance claims.
- Additional closure verification: `npm run build` passed with Next.js 16.1.0, including compile, TypeScript and 43 route/page generation. Node printed `module.register()` deprecation warnings; no build error. No Android APK was built.
### Resume checkpoint — device cancellation integration — 2026-12-13
- Current canonical branch/head: `repair/skar-master-repair` / `db598c9`.
- Change: device-waiting workflows can be cancelled before an adapter claim; once claimed, cancellation waits for the actual receipt and suppresses dependent steps. Confirmed effects retain receipts and report `PARTIALLY_COMMITTED`; unknown effects remain `OUTCOME_UNKNOWN`. Device API no longer defaults a missing continuation status to `COMMITTED`.
- Evidence: disposable PostgreSQL workflow-plan integration passed; focused tests 14/14; targeted TypeScript/ESLint/diff checks passed. No physical device or live AI was used.
- Preserve current uncommitted user/local files (`android/app/build.gradle`, `.env.local`, `.hallmark/`, `output/`, root master spec and release/remote-test docs); none are part of `db598c9`.
- Next executable step: continue an acceptance-critical source repair from `SKAR_MASTER_REPAIR.md`, then run focused tests. Use full suite/build at a milestone boundary. Live-model, hosted Realtime, Android hardware and production release approval/signing remain separate gates.


### Verification after device-cancellation checkpoint — 2026-12-13
- `npm test` passed 316/316 and `npm run build` passed on Next.js 16.1.0, including TypeScript and all 43 routes/pages. Node emitted `module.register()` deprecation warnings only.

Latest source verification checkpoint: `762e003` on `repair/skar-master-repair`; it includes the provider-only task-reference correction and browser acceptance. Follow-up docs checkpoints: `c8474f4` (performance evidence) and `0eb445b` (acceptance ledger refresh). Preserve the existing uncommitted local user files. Do not treat the source checkpoint's browser/device effects as live model, hosted Realtime or Android hardware evidence.


### Realtime checkpoint — 2026-12-13
- Checkpoint: `06b8faa` on `repair/skar-master-repair`. Added journal-backed invalidations, short-lived account-scoped Realtime token endpoint, incremental authoritative pulls, browser listeners/fallback and Skar saved-chat invalidation refresh.
- Follow-up checkpoint: `6eb47d8` kept the already-applied `20261211090000_private_realtime_invalidations` migration checksum unchanged and added `20261213100000_realtime_reward_and_policy_hardening` for TaskReward journaling, private policy reassertion and trigger-helper privilege revocation.
- Evidence: upgrade and clean-install paths each applied all 30 migrations on disposable PostgreSQL 16; TaskReward trigger exists, PUBLIC execute is denied, and browser integration verifies cross-account Realtime identity denial. Full suite 321/321, lint, TypeScript and Chromium/PostgreSQL sync acceptance passed. Local HTTP pull sample: 22 requests, p95 23.4 ms, mean payload 266 bytes; not end-to-end Realtime latency.
- Boundary: Realtime was simulated/disabled for browser acceptance; Supabase/OpenRouter variables are currently unset, `java` is unavailable and ADB reports no devices. Hosted Supabase, live model and physical Android remain unverified. No production data or operation used.
- Preserve: `android/app/build.gradle`, `.env.local`, `.hallmark/`, `output/`, root `SKAR_MASTER_REPAIR.md`, and release/remote-test files remain outside this code commit.
- Closure: source security review completed; `npm run build`, `npm run lint`, `npx tsc --noEmit --pretty false` all exited 0; full `npm test` remains 321/321 from the same source checkpoint. Retain user config edits; production actions still require explicit approval.

### CI test-environment consolidation — 2026-12-13
- Integrated the reviewed explicit PostgreSQL health check (`postgres` / `gitgud_test`) and replaced process-local date construction in the reminder workflow test with fixed instants and explicit expected UTC values. The canonical task transaction test already contains isolated Fam analytics data and scoped dependent cleanup; it was not duplicated.
- Checkpoint `ccf22a5`. Verification: focused reminder tests pass 5/5 in Asia/Kolkata and 5/5 each under UTC and America/Los_Angeles; `npm test` passes 321/321. This is not a new GitHub Actions run; no push or merge to main occurred.

### Gemini provider response validation — 2026-12-13
- Root cause: the Gemini path silently discarded malformed non-object response parts, then executed any remaining valid function calls.
- Checkpoint `0a0e1c3` adds strict full-envelope/part parsing and blocks all calls if any sibling part is malformed. The test first reproduced the unsafe path, then passed through the real dispatcher against disposable PostgreSQL with no task persisted.
- Verification: parser test file 4/4; task transaction integration passed; full suite 322/322; lint, TypeScript and Next.js production build passed. These use synthetic provider fixtures, not live Gemini.
- Do not merge the broader dirty provider candidate: it remains unintegrated. Physical Android, hosted Realtime, live model and production release gates remain open.

### Latest local dialogue follow-ups — 2026-12-13
- “What changed in your previous response?” resolves to the latest local turn before any older online workflow. “Why did you recommend that task?” reuses the retained local recommendation reason.
- Verification: `node --test tests/assistant-local-language.test.mjs` 40/40; TypeScript and targeted ESLint passed. Browser UI and acoustic voice were not exercised. Continue at `repair/skar-master-repair`; preserve untracked credentials and local artifacts.
- A subsequent current-source browser run passed through the authenticated chat against disposable PostgreSQL 16. It completed a synthetic backlog task, asked the contextual follow-up, verified the response used that local action instead of the earlier online workflow, and asserted the persisted task row became completed. Sanitized trace: `docs/skar/DEVICE_BROWSER_ACCEPTANCE_TRACE.json`. The runner’s provider fixture and browser device handlers are synthetic; no Android hardware was involved.
- The same acceptance now exercises the user’s task-reference sentence against the synthetic “Software Engineering Lab” task. Chat presents a choice, DB state remains incomplete before selection, and clicking the visible choice completes exactly that persisted row. This does not verify the original account’s cache or live device.
- Consolidated web checks after the dialogue/browser changes: `npm test` 323/323; full lint, TypeScript and Next production build pass (43 static pages). No JDK/device build or physical acceptance.
- Provider/context integration recheck passed `tests/task-transactions.integration.mjs` against disposable PostgreSQL 16, including natural task resolution, safe ambiguous-match clarification, malformed Gemini response rejection, provider 503/timeout handling and transactional Fam/task/reward checks. Synthetic provider only; no live request or production database.
- Native audit found no additional source-only patch to justify: wake tokens remain account/session-scoped, dictation waits for the wake service's microphone-release callback, and stale/duplicate recognition callbacks are guarded. The alternate dirty wake worktree is a broad Vosk `AudioRecord` replacement with no echo cancellation and recorded false activations; it remains unmerged. Current host has Android SDK but no Java runtime or attached ADB device, so native compile and hardware acceptance are blocked.
- Re-inventoried the canonical checkout, dirty runtime clone and four dirty delegated worktrees; all are preserved. Current canonical tracked edits are limited to the three progress/handover/checkpoint docs. Shell and `.env.local` were checked for variable names only; live-model credentials and hosted Supabase Realtime settings remain absent, and no live request was sent.

### Provider-only task follow-up grounding — 2026-12-13
- Successful authenticated `search_tasks` responses now seed a validated, five-minute account-scoped local reference bundle (ID/title/version). Failed or malformed tool results do not seed context. Local cache misses and stale versions request the existing online resolver; account/expiry checks remain fail-closed and the fallback performs no local write.
- Focused tests: assistant/language suites 63/63; full Node suite 333/333; TypeScript no-emit, full ESLint, browser runner syntax and whitespace checks pass. IndexedDB regression verifies a server-only reference cache miss produces online fallback with zero outbox writes. Authenticated headless-browser acceptance also passed: task inserted after initial sync, server search, contextual “Mark the one you just found done,” provider re-search using the returned ID, and persisted completion asserted in isolated PostgreSQL. Trace: `DEVICE_BROWSER_ACCEPTANCE_TRACE.json`.
- Evidence scope: local authenticated UI/API and PostgreSQL with a synthetic provider endpoint, synthetic speech and Playwright-stubbed provider-connection availability. Not live-model, Android, physical speech, hosted Realtime or production-account verification.
- Closure: `npm test` 333/333, `npx tsc --noEmit --pretty false`, `npm run lint -- --quiet`, browser script syntax checks, and `npm run build` pass; 43 static pages generated.
- Continue from `repair/skar-master-repair`. Preserve the uncommitted Android Gradle edit, `.env.local`, `.hallmark/`, `output/`, master prompt, and release/remote-test artifacts. No production, hosted Realtime, live-model, or physical-device evidence was added.

## Master performance evidence — 2026-12-13

See `SKAR_PERFORMANCE_REPORT.md` for the current measurement inventory and exact open metrics. The retained browser trace records state/effects but no response timestamps; the Focus duration is not execution latency. No live-model, hosted Realtime, physical Android, battery, memory or latency result is inferred from the passing test/build checks.

## Isolated reminder and memory integration refresh — 2026-12-13

The documented PostgreSQL-unavailable notes in earlier handover sections are superseded for these checks. `skar-repair-pg16` was live; its database list confirmed the disposable `gitgud_test` database. `tests/reminder-chat.integration.mjs` passed using the real local chat route, executor and PostgreSQL with a synthetic provider. It asserted committed reminder state, durable receipt, pending device reconciliation, account scoping and retry without duplicate state. `tests/memory-route.integration.mjs` also passed with persisted CRUD, consent and account-isolation assertions. Both scripts use synthetic users and cleanup in `finally`. This provides local backend evidence only; Android notification delivery, physical speech, live model, hosted Realtime and production remain unverified.

The current `tests/browser-sync.integration.mjs` run also passed against the loopback app and the same disposable DB. It measured 22 incremental local pull requests at P95 26.4 ms response time and 266-byte mean response body while browser recovery and account isolation passed. `/api/sync/realtime-token` returned disabled, so this is not a hosted Realtime or cross-device propagation measurement.

## Isolated workflow and receipt integration refresh — 2026-12-13

With `skar-repair-pg16`/`gitgud_test` verified as disposable, `tests/routine-route.integration.mjs`, `tests/workflow-plan.integration.mjs`, and `tests/assistant-receipt.integration.mjs` passed. Coverage includes routine account isolation and competing claims, ordered Focus/music/break-receipt handoffs, dependency-plan state and invalid-plan no-write behavior, and truthful/redacted committed receipts. Device/provider outcomes in these tests are synthetic. These checks exercise real local PostgreSQL and routes but do not prove browser hardware effects, Android, live-model selection, or hosted Realtime. No full suite rerun was needed because production source was unchanged.
