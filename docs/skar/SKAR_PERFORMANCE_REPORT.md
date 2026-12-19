# Skar performance and reliability evidence

**Updated:** 2026-12-13
**Source checkpoint:** `762e003` (`repair/skar-master-repair`)
**Scope:** Current source and retained synthetic/local acceptance evidence. This report does not claim production, live-model, hosted Realtime, or physical-device performance.

## Measurement status

The master specification asks for a baseline before performance-sensitive changes and measurements of wake detection, false activations, wake-to-ready time, first-word loss, transcription errors, voice completion, intent and factual accuracy, mutation/tool/clause correctness, continuity, first useful feedback, end-to-end and sync latency, memory, battery, provider/token/network use, and workflow recovery. The available retained evidence is not a representative performance dataset; unmeasured values remain explicitly open.

| Area | Observed evidence | Interpretation |
|---|---|---|
| Synthetic wake recognition candidate | The isolated sibling candidate recorded 20/24 generated positive clips accepted and 5/96 generated negative clips falsely accepted. | Synthetic-only, small sample; not Android wake accuracy. The false positives need mitigation and physical evaluation before integrating the candidate. |
| Browser workflow | A local authenticated browser run completed task lookup/follow-up and persisted the selected task completion in disposable PostgreSQL. | One successful synthetic-provider workflow; the trace contains no request timing, so it cannot establish response latency or a percentile. |
| Device workflow | The same browser acceptance records a 25-minute Focus timer and music pause with durable receipts. | The 1500-second timer duration is an application setting, not execution latency. Browser effects are not Android hardware measurements. |
| Synchronization | Refreshed `tests/browser-sync.integration.mjs` against the current source, loopback Next.js server, and disposable PostgreSQL: 22 incremental pull requests, P95 26.4 ms response time, mean response body 266 bytes. Browser recovery and account-isolation assertions passed. The endpoint reported Supabase Realtime disabled. | This is local HTTP pull latency and payload size, not event-to-visible cross-device propagation. Hosted Realtime delivery and foreground cross-device P95 remain unmeasured; fallback polling can delay passive discovery and does not prove the under-two-second target. |
| Automated checks | Latest recorded closure: `npm test` 333/333, TypeScript no-emit, ESLint, browser runner syntax checks, and `npm run build` passed; 43 static pages generated. | Correctness/build evidence only. Test counts and static generation are not performance measurements. |
| Live provider | No authorized live-provider run is recorded for this checkpoint. | Provider latency, token use, request count and live-model accuracy are unmeasured. |
| Native resource use | No current physical device, Android runtime session, battery trace, memory sample, or acoustic test is recorded. | Wake latency, first-word loss, voice completion, battery and native memory remain unmeasured. |

## Targets and status

The targets remain those in `SKAR_MASTER_REPAIR.md` §18: at least 95% controlled unlocked-device wake activation; at least 95% supported held-out intent and scenario correctness; zero unauthorized writes, duplicate task/reward effects in tested retries, and account-isolation violations; exact deterministic read answers; foreground cross-device sync P95 below two seconds; fast local handling without unnecessary provider calls; and useful feedback during longer operations.

None of the aggregate percentage or latency targets can be declared met from the retained sample. Existing deterministic tests provide bounded safety evidence for the exercised cases, not proof of universal zero-violation behavior. The wake candidate’s nonzero false activations are a concrete reason not to integrate that capture path without additional gating and physical validation.

## Measurement needed to close the gaps

1. **Voice, on a supported unlocked Android device:** retain a fixed, consented test corpus; report positive/negative sample counts, recognition transcripts, false activations, first-word loss, wake-to-ready and end-to-end latency distributions, and device/model/OS/audio route. Keep synthetic clips separate from spoken trials.
2. **Intelligence:** use the frozen synthetic held-out cases and actual live provider only when authorized quota exists; report per-case intent, argument, clause, safety, clarification and verified-state outcomes, plus latency and provider request/token counts. Do not mix normalized output with raw proposals.
3. **Sync:** use two independently authenticated clients against isolated hosted Realtime; timestamp committed source changes and the other client’s authoritative rendered state. Report sample size, P50/P95/max, duplicates, missed events, catch-up, conflicts and request/payload counts. A local browser pair cannot stand in for hosted cross-device delivery.
4. **Resources:** compare the same device, OS, network and scenario against the existing release for memory and battery. No arbitrary improvement claim is valid without this paired baseline.

## Blockers

Live model credentials/quota, hosted Supabase Realtime configuration, Android Java/JDK and attached physical device are not available in the recorded environment. Production changes or publication additionally require the documented approval. Continue deterministic local verification, but leave the affected metrics open until those exact environments are available.

## Evidence links

- `SKAR_MASTER_REPAIR.md` §18, performance targets and measurement requirements.
- `SKAR_MASTER_CHECKPOINT.md`, current verification and evidence boundaries.
- `DEVICE_BROWSER_ACCEPTANCE_TRACE.json`, sanitized browser effect and workflow trace.
- `tests/browser-sync.integration.mjs`, current local pull response sample and browser recovery/account-isolation assertions; this is not hosted Realtime evidence.
- `SKAR_DIAGNOSTIC_LEDGER.md`, user observations and reproduced regressions.
- `PROJECT_HANDOVER.md`, operational blockers and resumption instructions.
