# Stage 10D3D2D — Integrated Focus scheduler cutover

Source candidate only; no installed APK or production change. Baseline is the exact lint-repaired Stage 10D3D2C source.

- Android foreground initializes its session scope even when wake recognition is disabled, cancels the legacy Capacitor Focus alarm ID and verifies that ID is absent from pending notifications before the first cutover transaction.
- The account's persistent cue preference is migrated; an unbound legacy routine cue is deliberately not imported. The committed alarm intent marks migration. All packaged Android timer and cue writers use reservation, atomic timer/intent commit, then native finalization. The background worker cannot bootstrap the cutover and still requires a native mutation grant.
- Notification scheduling uncertainty is distinct from a timer commit. Recovery reads durable evidence rather than replaying the timer action. Cleanup blocks admission before revoking the native scope. Web/browser timers retain their existing behavior.
- Native alarms are inexact and not guaranteed through reboot, force-stop, or all process death/battery conditions. A live orphan may require an app process restart; a new sign-in does not automatically resurrect an old account cue. No autonomous workflow continuation is introduced here.

Acceptance before release: full regression, strict lint, TypeScript, Android JVM tests and release Java compilation; real Android tests for upgrade with legacy cue on/off, wake disabled, background start/pause/resume/adjust/stop, routine cue, permission denied, notification timing, account switch/logout, restart during reservation/finalization, duplicate or obsolete delivery, and existing timer persistence. No APK should be promoted until the device checks are completed.
