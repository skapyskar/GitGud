# RC5 Stage 10D3D2B — Transactional Focus alarm intent (pre-cutover)

Baseline: exact Stage 10D3D2A export, 693 files. This is source only. The native delivery adapter stays inactive, and existing Capacitor Focus cues and the background cues-off gate stay unchanged.

## Contract

- `executeAlarmFencedFocus` accepts a port bound to one captured native scope. The port reserves exclusively before any timer/cue write. Its owner fence must also check native scope and remain revoked after a session change.
- Timer state, cue policy, exact alarm deadline and reservation token are committed in the same account-scoped IndexedDB record. Background chat/replay and reviewed workflow evidence, if applicable, remain in that transaction.
- The persistent preference and one-session routine cue are distinct. The routine cue requires the exact active deadline; stop, reset and new starts clear it. Pausing retains the preference but disarms delivery until resume. No automatic import from localStorage is attempted.
- The old unfenced timer writer fails closed when it finds a protocol record. Read-only status may expose the durable intent, not proof of native scheduling or delivery.
- Native finalization is strictly after IndexedDB completion. A successful timer transition can have an uncertain alarm outcome. Never report the cue as scheduled without native confirmation.
- A known no-op may renew the unchanged timer intent under the still-exclusive reservation. An aborted/unknown transaction never guesses a native deadline. An orphaned reservation stays fenced pending a lifecycle-safe recovery mechanism.
- Reconciliation re-reads account-owned durable intent and verifies its deadline against the stored timer; the native port must revalidate scope, token, phase and deadline. It never manufactures a fresh reservation. The native adapter must reject consumed records.

## Verification and cutover blockers

Tests use a simulated IndexedDB transaction model and mocked native reservation port; they do not prove Android AlarmManager behavior. Before activation, wire every foreground/background writer and cue toggle through this port, including routines and workflow handoffs; add real native scope checks independent of wake detector availability; reconcile legacy pending/delivered Capacitor notifications and scoped preferences; provide lifecycle-fenced orphan reservation recovery; preserve completion identity across reservation replacement (including clock rollback); and verify real cross-WebView transactions, Android build, alarm delivery, process death, account switch, reboot and force-stop behavior. Do not enable `GitGudFocusAlarm.ACTIVE` or remove the cues-off gate in this increment.
