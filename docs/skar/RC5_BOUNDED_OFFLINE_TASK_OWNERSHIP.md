# RC5 bounded foreground offline task ownership

## Scope and invariants

In enforced ownership mode an already active, visible Android foreground UI may queue existing task-outbox operations during a connectivity interruption, **only for the unused portion of its existing conservative client lease** (80 seconds from the last successful acquisition/renewal request start, versus 90 seconds on the server). This is not a new 80-second offline grant. A hidden view, expired proof, switching device, account mismatch, missing cached account profile or revoked lease fails closed. No holder key or lease ID is written to IndexedDB by this change. Web ownership, legacy policy, background native grants, graph/Focus/audio/reminder authority and protected API requests retain their existing checks. No offline startup, process-restart authorization, or unattended/lock-screen writes are added.

The gate retains its existing deadline timer while offline, cancels renewal scheduling, and attempts renewal on reconnection. Authoritative server ownership is still required for remote mutations. A server rejection revokes the existing ownership as before. The app cannot release ownership while offline. If a network error occurs without an offline signal, the existing fail-closed behavior remains.

The outbox captures an in-memory ownership generation and lease identity at admission, then checks them again in its IndexedDB transaction before inserting. Profile identity is required for offline admission. Task writes, enqueue sequence, and offlineSince are committed together. Already admitted mutations are not erased on revocation, and eventual sync uses the existing ownership checks, mutation identity and conflict protocol. Admission is not a claim of server persistence. As with existing local mutations, a transaction already admitted cannot be retroactively undone by a later revocation. A disconnected client cannot know of remote revocation immediately, so the short remaining lease is an upper bound on local provisional admission, not guaranteed continuing remote authority.

## Acceptance

- `node --test tests/active-device-client.test.mjs tests/assistant-offline-task-ownership.test.mjs tests/offline-and-assistant.test.mjs`
- Existing browser graph harness now includes a synthetic ownership proof with real Chromium offline mode and IndexedDB; asserts revocation blocks additional admission and preserves the prior queued row.
- Full application: acquire enforced Android ownership online, wait for the account dashboard, disconnect while visible, create or edit one task, check queued status and no remote request. Reconnect before expiry, verify renewal and authoritative acknowledgement. Repeat and stay offline past the original deadline: dashboard must block and the queued row survive. Test account switch, sign-out, backgrounding, reconnect denial and process recreation. Web and background native behavior must remain unchanged.

Long-lived offline authorization, native background offline grants, revocation policy, secure lock-screen execution and actual Android acceptance remain open. Any future persistent native authorization must explicitly define capability scope, lifetime, account/session binding, revocation semantics and server ownership reconciliation. Do not convert a cached profile or stale online health response into an unrestricted mutation grant.
