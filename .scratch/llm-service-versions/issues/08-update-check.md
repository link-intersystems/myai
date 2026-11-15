# 08 Update check, storage and settings

Status: ready-for-agent
Blocked by: 06, 07

Spec: [../spec.md](../spec.md), "Feature switch and interval", "Update check", "Failures"

## What

Store one check result per managed LLM service (`image-update-checks.json`), the feature switch and interval (`image-update-settings.json`), run the update check from `adapter/in/scheduler` (due check every minute), and show the switch, interval and last errors on `/services` for admins.

## Acceptance criteria

- [ ] On by default, interval daily; switching on runs a check at once; off stops checks and keeps results.
- [ ] All managed services are checked, stopped ones too; one registry request per repository per run.
- [ ] On start a check runs only if the last one is older than the interval; interval changes need no restart.
- [ ] A failure keeps the last tags and records error and time; after `429` the next scheduled check waits until `Retry-After`.
- [ ] Removing a service removes its result.
- [ ] Boot semi-integration test with `RunningMyai` and the port mocks.
