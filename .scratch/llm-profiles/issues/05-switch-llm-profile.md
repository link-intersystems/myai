# 05 Switch to an LLM profile

Status: ready-for-agent
Blocked by: 03, 04

Spec: [../spec.md](../spec.md), "Switching", "Editing" (save and apply), "Persistence, restart and backup" (restart), "UI" (header dropdown, switch banner), "Design" (`LlmProfileSwitcher`); [prototype](../prototype/profile-ui-prototype.html) variant A

## What

This ticket adds `SwitchLlmProfilePort` and `LlmProfileSwitcher` in `application/profile`. The switcher owns the server-wide switch lock and the step plan:

1. stop or deactivate the services not in the profile
2. start or activate its services, with device conflicts resolved as "start anyway"
3. activate its routing strategy, or deactivate the router

It runs the plan on a background thread and records the per-step outcomes. It also covers `POST /profiles/switch` for any logged-in user; the header dropdown in `layout.html`; the Switch button and "active" state on `/profiles`; "Save and apply" for the active profile; and the switch banner (live steps and the in-memory report for the switching user, "Another user is switching…" for the others, a polling script).

## Acceptance criteria

- [ ] The steps run in the spec's order. Services already in the right state are untouched, and a running *restart required* member keeps running.
- [ ] A failed step is reported and the remaining steps run; the profile stays active (orange report). An empty profile deactivates the router.
- [ ] "No active profile" changes nothing and starts no run.
- [ ] A second switch during a run is rejected with `SwitchInProgressException`; the dropdown and Switch buttons are disabled for everyone while it runs.
- [ ] Saving the active profile re-applies it.
- [ ] The active profile survives an app restart without being re-applied. An interrupted switch is not resumed.
- [ ] Turning the feature off clears the active profile without stopping anything.
- [ ] Application component tests for every case above; a boot test where a non-admin switches between two profiles and a restart keeps the active one.
