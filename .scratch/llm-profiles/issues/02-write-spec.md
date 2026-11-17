# Write the LLM profiles spec

Type: task
Status: resolved
Blocked by: 01

## Question

Write `.scratch/llm-profiles/spec.md` from the decisions in the map's Notes and Decisions so far, including the UI decided in "LLM profile UI", so the spec can be handed off for implementation tickets.

## Answer

Written: [spec.md](../spec.md). New facts it records:
- The plugin API cannot tell the core which services a routing strategy refers to, so the "needs services outside the profile" warning needs a new optional capability, `ReferencedServices` (plugin API minor bump).
- Inactive external services are made unreachable in `ServiceEndpoints`, the single place the router learns where a service is.
- Defaults chosen: a backup import sets no active LLM profile; plugin panel actions and edits to a member's settings do not end the active profile; the switch report is kept in memory only.
