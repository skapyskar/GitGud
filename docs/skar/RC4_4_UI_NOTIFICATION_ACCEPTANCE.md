# RC4.4 UI and notification candidate

## Baseline and limits

Work resumed in ~/gitgud-rc2-repair, integration/v3.2-rc4, from 0dd8b0b0342e11c3d29a73650ec95afdd4e7e56f. The original Projects/gitgud checkout and the untracked agent configuration directories were preserved. Source edits remain uncommitted for review.

Read-only checks confirmed production alias gitgud-hq.vercel.app points to RC4.3 deployment dpl_2ZvNFG75yQSF9KmijQqYAr2Eftea with Sydney function builds. Remote main was a93965da8ac0908c42a4a4a3e5b2a3748d326f11. The previous signed APK still hashes to c76026f1c002593c383534eff7519316d13369f10988c85b393173001bac3e37. No ADB device was connected. The installed package and post-upgrade phone behavior therefore remain unverified. Production data, deployment, migrations, region and enforcement settings were not changed. Sydney database placement is inherited from the handover, not independently queried here.

## Implemented

- Focus now gives its content a bounded flex height. The timer and characters occupy separate grid rows, and fixed controls retain their space. Native notification text is shorter. Error messages or accessibility scaling can still use safe overflow instead of hiding controls.
- Settings now opens a menu for Themes and appearance, Account settings, Assistant settings, then Sign out. Theme selection has its own screen, and Back returns through the hierarchy. Account credentials and device access live together. The existing assistant settings portal stays mounted and is visible only in its section.
- All 21 scenery files were already tracked. Representative production scenery and character URLs returned 200. Selecting a theme now enables its wallpaper, so a saved wallpaper-off preference cannot leave a newly selected theme showing colours alone. The wallpaper toggle remains available. Desktop scene banners use cover/no-repeat to prevent the tiled scenery observed in the browser.
- GitGudAssistantNotification exposes only a notification presentation and event bridge. Wake handling no longer launches the compact MainActivity through SkarSessionService. A ready resident runtime receives the wake event directly. Inline Reply, a single eligible Approve action, Cancel request and Open GitGud use existing assistant handlers. Only two recent messages are presented. Approval previews must fit and be complete; otherwise the app review is required. Notification changes are not stored in a new chat database or sent to another provider.
- Action tickets are one-use, expire after five minutes, rotate on display changes and are invalidated on logout. The JS listener checks its account/session scope and exact conversation/proposal revision before dispatch. Lock-screen actions are blocked. Existing server approval expiry, reauthentication, ownership and receipt checks remain authoritative. Reply cancels active recognition so a late transcript cannot duplicate a mutation. Dismissing the notification stops updates until another wake or explicit open.
- Background notification voice turns use the existing bounded speech session, mic handoff and follow-up rules. A native microphone-release event supports rearming after teardown without adding polling. No extra executor, always-on recognizer or service restriction bypass was added.

## Important notification boundary

This reuses the resident Capacitor assistant runtime. It does not create an independent headless execution service. If Android kills that runtime, the notification directs the user to Open GitGud once to reconnect and does not replay the submitted command. Background microphone, audio focus, TTS, OS suspension, lock-screen presentation and repeated wake performance require physical acceptance. Permission or platform failures remain possible and must not be reported as confirmed voice success. Inline reply uses Android's input UI, including its dictation support where available.

## Verification

- npm test passed 528 tests. Added tests cover two-message bounds, complete approval previews, superseded/ambiguous previews and conversation binding.
- Full lint, TypeScript and production web build passed. Gradle debug JVM tests and release compilation passed. NotificationActionGate tests cover duplicate, stale, expired, busy, unknown and revoked actions.
- tests/rc44-ui.integration.mjs passed against isolated PostgreSQL 16 with the actual mobile bundle and simulated Capacitor APIs. Timer controls fit at 360px width and heights 640, 726 and 800, without overlapping the bottom navigation. Settings sections were checked. Notification callbacks started/paused the real JS timer, created exactly one persisted task, rejected stale callbacks, and canceled a recognizer whose late duplicate transcript was rejected. Zero assistant chat API calls were made. These are browser effects with simulated native callbacks, not Android evidence.
- tests/rc44-website.integration.mjs decoded and applied all 21 scenes, verified wallpaper restoration and checked each desktop banner layer does not repeat.
- tests/mobile-local-first.integration.mjs passed offline reopening, unobstructed sync dialog, cached Fam/profile and 320/390/430px Timer/Audio horizontal layout checks.
- tests/browser-sync.integration.mjs passed full recovery, conflict, account isolation, duplicate reward, pagination and outbox assertions. Its older click assumption was corrected to use Sync now inside the badge dialog. Its concurrent-edit check now waits for the actual automatic follow-up pull, since the existing RC4 mutation scheduler coalesces requests. Assertions on PostgreSQL state and outbox contents remain. Earlier attempts hit fixture quotas after repeated debugging runs; final acceptance ran in a fresh isolated test environment with limits intact. Final local sample was 22 pulls, P95 20.3 ms, mean 267 bytes. This is a loopback API metric, not hosted propagation latency.
- Source structure tools were checked, but the graph indexes the older Projects/gitgud checkout. Exact repair-tree source was used for current decisions. Astra UI and verification skills guided the checks. Android notification API documentation was consulted through Context7. No new package was installed.

## Visual comparison

| Reported mismatch | Change | Evidence |
| --- | --- | --- |
| Focus cue below the fold | Bounded content height and compact cue copy | Native-mode browser checks at three heights |
| Timer overlaps artwork | Separate grid rows | focus.png |
| Settings starts with long theme list | Category menu | settings.png |
| Account and assistant controls mixed | Independent subpages | UI navigation assertions |
| Website scenery absent after choosing a theme | Theme choice restores wallpaper; all assets decoded | 21-theme test and website.png |
| Repeating scene banner | Cover/no-repeat | Website computed styles and screenshot |
| Wake opens compact activity | Notification bridge replaces the launch path | Native compilation and callback acceptance; physical pending |

Browser screenshots are in /tmp/gitgud-rc44-ui and contain disposable fixture data. Previous user screenshots were reviewed for comparison. A signed local code-18 candidate is prepared under ~/gitgud-releases/v3.2.0-rc4.4. Its source manifest and checksum accompany the APK. No installation or publication was performed.

## Phone acceptance and release gate

1. After separately authorizing installation, update in place with the matching signer. Keep RC4.3 artifacts and all offline data. Confirm code 18 and the existing account.
2. Open Focus on the actual device, including Timer and Audio, task selection, start/pause/reset and the end cue. Check Settings menu, each section, Back and sign-out placement.
3. Enable notification access and use Assistant settings → Show Skar in notifications. Reply with a read, start/pause Focus and create one uniquely named test task. Check the two messages, actual state and synchronization.
4. With the app in the background, test wake, immediate command, repeated wakes, recognition/TTS and follow-up expiry. Check that the compact activity does not open. Verify notification cancellation during an online request, safe approval/rejection, stale actions and account switching. Never resend an uncertain mutation without checking its receipt.
5. Test lock/unlock, notification dismissal, permissions, app/process termination and Open GitGud recovery. Complete the RC4.3 online, cross-device and idle-network checklist separately. No such physical or live-model result is claimed here.

Production deployment of the website changes, source push/merge, migration, enforcement enablement and release publication remain outside the authorization for this work. There is no new migration. Retain Sydney placement in any later approved deployment. Existing RC4.3 remains the backend rollback target; Android does not ordinarily allow downgrading code 18 to 17 in place, so use a reviewed forward fix rather than uninstalling or clearing data.


## Review continuation

The first candidate was independently checked against the requested final behavior. Three presentation/recovery gaps were found and repaired before physical acceptance.

- The native bridge now checks the Skar conversation channel as well as app-wide notification permission. A muted channel cannot silently accept a wake command whose notification cannot be shown. The explicit open method reports which category must be enabled.
- A reply to the current expired ticket presents Open GitGud recovery without executing or replaying it. Stale buttons from replaced notifications remain rejected. A JVM regression distinguishes a current expired ticket from stale and revoked tickets.
- The two messages now use Android MessagingStyle, preserving speaker identity in the system conversation layout. Dismissal hides the notification and revokes tickets while retaining only the existing account's latest two-message snapshot, so an explicit reopen can show it. Logout still clears the snapshot entirely.

The Android API reference and channel guidance were consulted after Context7 was unavailable.
[MessagingStyle](https://developer.android.com/reference/android/app/Notification.MessagingStyle) and [notification channels](https://developer.android.com/develop/ui/views/notifications/channels).

The reviewed candidate and exact source manifest are kept in ~/gitgud-releases/v3.2.0-rc4.4/review2. The first candidate is preserved. No source checkpoint commit, installation, deployment or publication was made.

| Requirement | Current evidence | Outstanding gate |
| --- | --- | --- |
| Actual RC4.3 source and deployment | Repair branch/base, live alias ID, Sydney builds and RC4.3 checksum checked | Installed device identity needs device access |
| Focus controls fit without overlap | Compiled UI tested at three heights and multiple widths, screenshots reviewed | Actual phone and its font scaling |
| Settings grouped as requested | Navigation tests and rendered category screens | Actual phone Back/navigation |
| Assistant through notifications | Shared execution path, persisted task and timer effects through simulated callbacks; native compilation and ticket tests | Android notification delivery, wake, microphone, suspension and process death |
| Theme scenery on website | All 21 images decode and apply; theme selection restores wallpaper | Authorized deployment of these website changes |
| Preserve architecture and safety | No new executor or backend mutation route; existing ownership/approval/receipt logic reused; region and enforcement unchanged | Production and device acceptance remain separate |
| Local reviewable release | Compatible signed APK and exact patch/manifest | Installation and publication require authorization |

Notification operation still depends on the resident Capacitor runtime. Killing that runtime requires Open GitGud to reconnect. This remains a declared boundary, not a claim of independent headless execution or physical success. The original RC4.3 ten-turn live-provider, cross-device and repeated acoustic wake checks have not been replaced by browser tests. The goal remains open for those external acceptance gates.
