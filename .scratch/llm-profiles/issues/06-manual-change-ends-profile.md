# 06 Manual changes end the active LLM profile

Status: ready-for-agent
Blocked by: 05

Spec: [../spec.md](../spec.md), "Switching" (manual actions rejected during a run), "Ending the active LLM profile", "Design" (`ActiveLlmProfileGuard`)

## What

`ActiveLlmProfileGuard` is shared by the in-port implementors for the LLM service lifecycle (start, stop, restart), external activation, and routing strategy activation and deactivation. Before the change, it rejects with "A switch to the LLM profile <name> is in progress" while a switch runs. After the change, it ends the active LLM profile. The page then shows "<profile> is no longer the active LLM profile." `LlmProfileSwitcher` keeps driving the underlying operations directly, so its own steps do not end the profile.

## Acceptance criteria

- [ ] A manual start, stop, restart, activation or deactivation (service or routing strategy) while a profile is active leaves no active LLM profile and shows the notice.
- [ ] A crash, the app's suspend/resume, a plugin panel action, and editing a member's settings do not end it.
- [ ] During a switch, every manual action above is rejected by the application (not only by disabled buttons).
- [ ] Application component tests for each trigger and non-trigger; a boot test for the notice.
