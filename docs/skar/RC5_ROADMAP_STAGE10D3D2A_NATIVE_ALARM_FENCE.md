# RC5 Stage 10D3D2A — Native Focus alarm delivery fence

Status: source foundation only; not activated in the foreground or background timer paths.

## Problem

The authoritative timer is in account-scoped IndexedDB. Capacitor's existing optional completion alarm is still scheduled by `mobile/Focus.tsx`, which is a separate durability and ownership domain. The background worker remains blocked when end cues are enabled. A check of localStorage preferences cannot prove the old native alarm was canceled. Simply scheduling after each background transaction would permit stale completion messages after pause, adjustment, cancellation or account changes.

## Implemented

- `FocusAlarmCoordinator`: a bounded, pure Java state machine with one durable reservation, immutable UUID alarm identity, account/wake-session scope fencing, exact evidence checks for repair, a consumed delivery marker and fail-closed handling of missing/corrupt state.
- `GitGudFocusAlarm`: private native adapter for a single serialized SharedPreferences record, token-specific immutable PendingIntent, AlarmManager and generic completion notification. The receiver is not exported. No JS bridge is exposed, no production timer path calls the scheduler, and no new permission is requested.
- `FocusAlarmCoordinatorTest`: deterministic JVM tests exercising reservation races, stale broadcasts, scope replacement, partial failures, repair, expiry, duplicate delivery and restart behavior.

The adapter uses `setAndAllowWhileIdle(RTC_WAKEUP, ...)`, an inexact best-effort alarm. It does not claim exact timing, delivery through force-stop, reboot recovery, or user visibility. The Android OS may delay or suppress notification delivery. A cue more than 30 minutes late is suppressed; the accepted future horizon is 180 minutes, matching the existing timer duration cap. An accepted notification dispatch is not proof the user saw it. Only generic notification text is used; no account or task text is included.

## Required integration before activation

1. Fence all foreground, routine, and background timer and cue-preference writers through a single native reservation. Persist the fresh reservation token plus committed cue intent in the same account-scoped IndexedDB transaction as the timer (and workflow receipt, when applicable). Do not hold an IndexedDB transaction open across a native bridge call. A failed or ambiguous native reservation must prevent mutation.
2. After the IndexedDB commit, finalize using that exact token, scope and committed deadline (zero means no cue). Separate timer commit evidence from alarm scheduling evidence. On ambiguous finish, reread the durable intent before repairing. Do not rearm from the native record alone.
3. On an abandoned reservation, prove the original writer is fenced before revocation and reread the authoritative timer. Never steal a reservation based solely on elapsed time. Both WebViews and lifecycle account changes must use the same serialized native boundary; the existing wake scope by itself is not a credential. Require native authorization for worker writes and current account/session identity for foreground writes. Cover wake-disabled foreground mode explicitly rather than relying on a stale wake scope.
4. Reconcile the legacy Capacitor notification ID 2000000001 (pending and delivered) before enabling the new scheduler. Retire every direct scheduling/cancellation path and move cue preferences into the account-scoped transaction. Stop or gate mutations if old alarm ownership cannot be established. On sign-out/account changes fence in-flight writers, revoke native alarm and remove old notification before accepting another account. Do not clear timer data.
5. Verify on Android: two-WebView races, background start/adjust/pause/stop with cues enabled, lost native callback, process death between reservation/IDB/arming, old pending broadcasts, permission denial, channel disabled, account changes, app upgrade, Doze, force-stop and reboot. Decide recovery behavior for missed/late notifications explicitly; this stage has no boot receiver and does not auto-reschedule on reboot. Only then remove the worker's existing cues-off gate.

The native journal commits `CONSUMED` before trying to display the notification. This deliberately prefers at-most-once dispatch attempts over replay after a crash. The OS and native store are not transactional: a crash after the consumed write but before notify can lose a cue; a crash after ARMED but before scheduling can leave a repairable record. An ambiguous/stranded reservation is intentionally fail-closed, not silently timed out. Native synchronization protects same-process callers only; there is no second Android process configured for this receiver. Scope changes must be serialized with this boundary before deployment.

## Verification

12 pure JVM policy cases passed using Java 17-targeted compilation and a temporary test annotation/reflection harness. Android framework adapter compilation, actual AlarmManager/SharedPreferences/notification behavior, and physical acceptance are deferred (no Android SDK/device in the isolated environment). No TypeScript/application runtime files changed; prior regression results are historical, not a new full-suite run.

Current UI/worker behavior, signed Preview 5.1 APK, production backend, database schema, dependencies, version metadata and network transport are unchanged. Automatic continuation remains outstanding.
