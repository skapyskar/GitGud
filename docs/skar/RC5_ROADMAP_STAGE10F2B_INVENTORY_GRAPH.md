# Stage 10F2B — Live read-only graph adapter

The local graph journal is now exercised by the active Android foreground assistant's explicit typed command path. Existing mutation and device workflows remain on their existing receipt engine. No native authorization expansion, provider prompt changes, backend changes, migration or background scheduling.

## Commands

- `review inventory graph reminders then routines` (ordered), or `review inventory graph reminders and routines` (independent). Both orders of the domains are accepted. No API call until execution is authorized; the durable reviewed graph UUID is shown in the reply.
- `run inventory graph UUID` authorizes the exact reviewed read-only graph. At most two GET admissions in one invocation. Independent nodes may execute sequentially in wall-clock time, but one node's failure does not block the other unless explicitly dependent.
- `continue inventory graph UUID` admits eligible unclaimed nodes of an already-started graph; `status inventory graph UUID` reads its durable historical state. `cancel inventory graph UUID` cancels waiting nodes, not claims. New admissions expire after ten minutes. Status and cancellation require the original valid account/session binding and active device ownership.

The read adapter is shared with reviewed inventory handoffs and validates HTTP status, expected domain, unique identities, names and response limits. The graph persists counts, not titles or names; the returned counts are historical and capped by the API. Both read endpoints enforce account identity server-side. No reminder creation/scheduling or routine execution is authorized. No new network lane. No model access to the graph commands; the background worker returns foreground guidance. Claims lacking evidence remain uncertain and are never replayed. This is not yet a general side-effecting graph engine. A fresh review is a new operation, not recovery of an existing graph. Review/receipt storage remains bounded to 256 graphs per account.

## Verification

Simulated IndexedDB and injected HTTP tests cover review without network calls, explicit confirmation, dependency release, independent branches, concurrent admission, cancellation, session revocation, failed writes, invalid evidence and reserved command routing. Full React/Capacitor build, live API and physical Android acceptance remain pending.
