# RC5 Stage 10D3B: Explicit foreground Focus handoff

This is a bounded mixed-capability continuation, not a background Focus engine.

1. Ask Nova `rename DSA to Algorithms and then start focus for 25 minutes` (also canonical priority/reschedule edits). Review and confirm the task edit. A single task mutation is queued with a receipt carrying the unlinked timer duration, session nonce and ten-minute continuation expiry.
2. Ask `workflow status`. The timer remains waiting until the exact mutation is acknowledged. Conflict, rejection, missing evidence or expiry cannot authorize the timer.
3. In the foreground Android app, in the same signed-in session, type `start reviewed focus for 25 minutes`. The receipt is atomically claimed before dispatch. The mounted Focus handler checks active/paused state, including persisted state, writes and reads back the timer snapshot, and reports the historical start acknowledgement. The claim is never automatically replayed, including when a crash occurs between claim, device effect and receipt recording.

Background/notification continuation is read-only. The web surface, automatic delayed start, voice continuation, task-linked timers, general mixed-capability planning, cancellation/compensation, and a UI-independent device runtime remain out of scope. A consumed handoff without a matching acknowledgement is uncertain; inspect Focus before requesting a new session. Device storage and IndexedDB do not share one atomic transaction. The recorded start is not evidence of current timer state, a delivered end notification, or completed focus time. The underlying existing Focus storage is not redesigned in this increment.

Integrated acceptance: verify the task proposal and exact proof on Android, conflict/no-network behavior, ready status in both runtimes, repeated continuation rejection, existing running/paused timer preservation, foreground-only gating, sign-out and restart, interruption after claim and after timer persistence, and actual countdown/notification behavior. No production change or APK build is part of this source patch.
