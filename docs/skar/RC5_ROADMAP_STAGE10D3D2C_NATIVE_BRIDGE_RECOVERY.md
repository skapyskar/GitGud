# RC5 Stage 10D3D2C — native bridge and process recovery (pre-cutover)

Source-only; native scheduling remains disabled (`GitGudFocusAlarm.ACTIVE=false`). Do not toggle this constant manually. Legacy Capacitor Focus cues and the background cues-off gate remain unchanged. No APK, deployment, migration or production data operation is performed by this patch.

- Persist a process-incarnation identifier with each exclusive native reservation. A different app process can replace a reserved record only for the same scope and with known prior ownership. The app manifest has no separate app component process. A live process cannot steal a reservation, even after a renderer failure. Legacy unknown-owner records fail closed.
- Prefer exact committed IndexedDB evidence, including an idempotent cancellation acknowledgement. Only then try orphan replacement, reread the committed state in a serialized transaction and finalize a new token. Never replay a timer command to repair its alarm. Callers must fence old writers and establish account/device authorization before recovery.
- Introduce narrow native foreground and worker ports, with native session-epoch and per-worker mutation authorization checks, respectively. Both remain dormant. Wake-scope replacement and session cleanup are wired to the same delivery lock in the future active mode. This does not establish an independent Focus session credential.
- The port validates UUIDs, integer deadlines, outcomes and current binding on both sides of asynchronous transport. No new permission or dependency.

## Verification

18 pure JVM coordinator checks (6 new); 16 focused alarm intent checks (4 new), simulated IndexedDB; 609 of 622 assistant checks pass with the same 13 blocked checks as the prior stage. Strict standalone port TypeScript check and modified module transpilation passed. No Android SDK or Capacitor installed dependencies in this source export, so framework bridge compilation and real WebView/AlarmManager behavior are unverified.

## Required cutover acceptance

Before enabling the native adapter, verify the actual Android build. Integrate all Focus writes including routine and persistent preference changes and foreground reviewed continuation; explicitly cancel and verify the legacy notification ID 2000000001 before any new schedule; establish Focus ownership even when wake is disabled; prove renderer/process recovery and account switch/sign-out across the native and IndexedDB boundaries. Exercise pause/extend/stop, denied permission, lost acknowledgement, wall-clock changes, reboot/force-stop (document restrictions), duplicate callbacks and old-account delivery. Inexact alarms can arrive late. Recovery is deliberately not automatically invoked yet. No automatic workflow continuation or general mixed-capability execution is claimed.
