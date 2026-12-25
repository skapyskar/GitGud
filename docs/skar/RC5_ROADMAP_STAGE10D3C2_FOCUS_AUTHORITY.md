# RC5 Stage 10D3C2 — account-scoped Focus authority

Source-only checkpoint. The signed Preview 5.1 APK and production backend are unchanged.

- Android foreground transitions now serialize against `focus-session-v2` in the existing account IndexedDB meta store. The profile and current account/session binding are checked before writes. Results are exposed only after transaction completion; status does not write timer state.
- The reviewed Focus handoff uses this same authority. Its existing one-shot claim and historical workflow acknowledgement are retained. A crash between committed timer state and workflow receipt can still leave the workflow uncertain; no automatic replay is enabled.
- The worker has only a status port. It uses its existing scope/profile validation and durable background chat path. Timer mutation, unattended completion and notification execution are not enabled in the worker.
- The foreground timer projects committed state, receives same-origin invalidations and refreshes on visibility/focus. Native Focus-end cue preferences are account-scoped; native notification delivery remains a foreground-owned side effect. The desktop web timer retains its existing adapter.
- The old device-wide `gitgud-focus-session-v1` snapshot has no owner evidence: it is retained but not adopted on Android. An old timer and its old unscoped cue preference do not carry into the new account timer. A user can start a new timer and re-enable their preferred cue. No account data reset or database schema migration is needed.

## Verification

- 59 focused tests passed, including nine new authority tests. 574/587 assistant tests passed; the same thirteen missing-dependency/source-export checks as Stage 10D3C1 remain blocked.
- The transactional model covers concurrent starts, cross-account state isolation, wrong cached profile, revoked binding/ownership, corrupt rows, transaction abort, read-only status, async acknowledgement and worker status fencing. This is not native WebView acceptance.
- Real Chromium cross-page IndexedDB acceptance was attempted but navigation was blocked by the execution environment. The standalone test is included: `PLAYWRIGHT_CHROMIUM_EXECUTABLE_PATH=/path/to/chromium node tests/skar-focus-authority-browser-acceptance.mjs`. It uses an isolated browser context and synthetic accounts only.
- Full TypeScript/Android compilation, real WebView storage sharing, native notification scheduling and physical acceptance remain deferred to the integrated build. The storage binding callback and existing native scope authorization must be combined before exposing background mutation. A local binding does not independently establish native or server authorization.
