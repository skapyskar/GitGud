# RC5 resource checkpoint: wake status bridge

## Source audit

`VoiceAssistantDock` previously held a one-second interval for the entire mounted lifetime, including hidden periods. Hidden callbacks returned before native reads, but still ran whenever the WebView scheduled them. Slow native bridge responses could stack. The native `wakeState` method peeks the pending wake ticket; `acknowledgeWake` separately consumes it. The revised poll cancels its timer when hidden, starts a fresh peek when visible, serializes requests for each effect lifetime and discards results from stale visibility generations or disposed effects. Account/nonce checks still apply before any presentation or acknowledgement. If a native read never settles, that effect will not issue another read until remounted; this is an intentional single-flight limitation, not a new timeout or replay path. Actual foreground polling is spaced one second after each completed read. Native microphone capture, wake detection, notification conversation, authorization and background sync are unchanged.

Existing resource boundaries: the worker host creates a lazy per-operation WebView, destroys it before delivering completion, and allows one active host; post-conversation synchronization is bounded to one pass and at most one retry. Those should remain unchanged until measured evidence justifies modifications. This checkpoint does not claim model memory reduction, microphone duty-cycle reduction, energy savings or faster voice response.

## Measurement protocol (no build/install by this script)

Use the same physical device, OS, app settings, network, wake model, battery/power and thermal state for before/after trials. Only compare installed builds whose versions and source are known. Allow each state to settle. Repeat trials under foreground idle, background idle (wake enabled), background idle (wake disabled), and a consistent voice-turn workload. For example:

```sh
bash scripts/measure-rc5-resources.sh baseline_foreground_idle 5 10 > /tmp/gitgud-baseline-foreground.txt
```

After an authorized installation of the integrated candidate, repeat with a different label. Compare median PSS/RSS per process and recent CPU observations; missing rows are missing data, not zero. The script reports only package-specific memory summaries, app-named processes and app CPU rows. Isolated Chromium renderer names may be omitted; this is not total device or WebView-attributed memory. It does not measure battery energy, mic uptime, network request counts or end-to-end latency. CPU is the OS's recent observation, not a controlled interval measurement. Device diagnostics may vary by OEM. For actual battery and latency acceptance, use controlled repeated workloads with Android profiler/Perfetto and existing sanitized Nova diagnostics, and measure p50/p95 turn latency, wake misses/false wakes, and energy over a sufficiently long matched workload. Do not reset battery statistics or alter production accounts to gather a baseline.

## Acceptance

- Unit checks: hidden timer count zero; at most one in-flight read per poll; hidden/stale result ignored; immediate refresh on resume; ordinary retry; cleanup.
- Full TypeScript/lint and regression checks on complete checkout.
- Physical test after integrated installation: wake while visible; wake after resume; lock/unlock; notification reply; sign-out/re-login; no missed or duplicate wake; native mic ownership unchanged.
- Compare resource measurements before declaring savings. Current signed Preview 5.1 and production remain unchanged.
