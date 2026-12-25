# RC5 Stage 10E — bounded shared mixed-capability planning

Baseline: Stage 10D4B (705 exported source files). Native compilation and lint passed on the user's actual repository before this increment.

## Scope

The existing local workflow engine already supports one ordinary task edit followed by either a historical server-confirmed-change read or an unlinked Focus start. This increment shares one terminal capability contract between the deterministic workflow parser and the tool-free `action-plan-v1` provider boundary. It accepts a bounded paraphrased first edit (rename, priority or today/tomorrow reschedule) plus one explicitly ordered read or Focus start. A canonical first edit with supported terminal wording stays local. No new execution engine, scheduler, persistence keys, native API or dependency is introduced.

The provider may return a `mixed` variant with exactly two typed steps. The second step must exactly match the user-derived contract. Only an explicit `and then` connector is supported. Manual is the default; `automatically` authorizes foreground continuation and `automatically` with `in background` or `in the background` authorizes the existing background continuation. Neither the model nor the compiler may upgrade consent. No task-linked Focus, arbitrary dependency graph, conditional execution, additional effects or model-supplied executable references. Duration must be an explicit integer from 1–180 minutes. Confirmed-change reporting is historical, not a current-state read.

All plans compile to the existing canonical `workflow edit` envelope; noncanonical internal envelopes are rejected. Existing exact task/version resolution, durable review, commit, outbox, server acknowledgement, Focus authority, native authorization and notification reconciliation remain unchanged. A previous backend that does not support the new mixed variant may reject these AI requests; a compatible staged backend is required for live AI acceptance. Existing canonical commands retain local behavior.

## Verification

- 6 new test cases, including adversarial model plans, unsupported mixed utterances, provider privacy, no-provider local routing, durable review and historical result, and simulated authorized background execution after server acknowledgement.
- Assistant-only comparison: baseline 631/644 passed; new 637/650 passed; same 13 failing checks caused by missing dependencies or excluded source files.
- Both modified planner modules passed strict ES2017 TypeScript checking in isolation.
- Full project lint/TypeScript, live provider compatibility, real IndexedDB/cross-WebView behavior, native alarm delivery and physical acceptance remain pending for this increment.

This is not completion of general mixed-capability execution. Arbitrary dependency graphs, multiple edits combined with terminal capabilities, audio/reminder/routine effects, and general workflow cancellation/compensation remain outside the bounded local compiler. Do not count Stage 10 complete based on this increment alone.
