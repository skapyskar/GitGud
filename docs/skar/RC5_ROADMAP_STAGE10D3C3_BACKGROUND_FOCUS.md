# RC5 Stage 10D3C3 — authorized standalone background Focus controls

## Scope

The packaged Nova worker classifies exact standalone unlinked Focus start, pause, resume, stop and duration adjustments through the existing `dispatch_read` → `create_candidate` → native profile/policy authorization → `create_authorized` path. Classification, reads, probe mode and workflow proof modes cannot perform these timer writes. No AI provider call, task outbox mutation, new endpoint or native bridge is needed. Native authorization still needs connectivity and the existing policy to grant admission. The timer authority remains the account-scoped IndexedDB transition engine from Stage 10D3C2.

The timer snapshot, background chat and shared effect turn receipt are committed in the same transaction. Chat import does not erase the turn receipt. The existing 4096-effect per-account capacity is shared with task mutation receipts; it fails closed rather than evicting replay fences. Ordinary foreground timer commands and status reads do not consume those receipt slots. An ambiguous completion after a runtime/account interruption must be checked using Focus status, not automatically retried as a new turn. The gate checks session binding, native admission and local ownership before writes; it does not claim that an already committed transaction can be undone by later revocation.

## Deliberate limits

- No automatic reviewed-workflow continuation, task-linked background start, mixed device/server AI plan, audio command or unattended Focus-end cue scheduling in this increment.
- If account-scoped end/routine cue preferences indicate a cue is enabled (or cannot be read), background mutation is refused. The foreground still owns native alarm scheduling and cancellation. This is a conservative preference gate, not proof that Android has no old pending alarm; native alarm lifecycle and preference races require integrated verification. Background state-only starts do not dispatch the foreground `FOCUS_STARTED` rules event or guarantee completion rule/notification delivery.
- Same-origin cross-WebView IndexedDB sharing and physical notification/voice behavior still need Android acceptance. Native grant policy continues to deny exclusive-device enforcement rather than creating a second lease. No production deployment or database migration.

## Acceptance

With a synthetic/test account, active wake service, compatible backend, end cues disabled, test start/pause/resume/extend/shorten/stop from notifications with the app UI unmounted; read status from Nova and reopen Focus to compare deadline/state. Ensure no task mutation is added to the outbox. Test already-running/paused start rejection, account switch, denied or offline authorization, process interruption, duplicate turn IDs, receipt/chat capacity, and cross-runtime concurrent starts. Repeat with an enabled end cue and verify no timer mutation. Real Chromium acceptance is included in `tests/skar-focus-authority-browser-acceptance.mjs`; it simulates the JS grant predicate, not Android native authorization.
