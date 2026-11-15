# 08 Update check, storage and settings

Status: ready-for-agent
Blocked by: 06, 07

Spec: [../spec.md](../spec.md), "Feature switch and interval", "Update check", "Failures"

## What

Store one check result per managed LLM service (`image-update-checks.json`), the feature switch and interval (`image-update-settings.json`), run the update check from `adapter/in/scheduler` (due check every minute), and show the switch, interval and last errors on `/services` for admins.

## Acceptance criteria

- [x] On by default, interval daily; switching on runs a check at once; off stops checks and keeps results.
- [x] All managed services are checked, stopped ones too; one registry request per repository per run.
- [x] On start a check runs only if the last one is older than the interval; interval changes need no restart.
- [x] A failure keeps the last tags and records error and time; after `429` the next scheduled check waits until `Retry-After`.
- [x] Removing a service removes its result.
- [x] Boot semi-integration test with `RunningMyai` and the port mocks.

## Comments

Implemented: domain `ImageUpdateSettings` (on, 24 h; 1 to 168 h; remembers `switchedOnAt`), `ImageUpdateCheck` (`isDue`: interval passed, other repository, or switched on since; held back by `Retry-After`), `ImageUpdateFailure`; ports `ImageUpdateCheckPort` (`checkDue`, `problems`), `ImageUpdateSettingsPort`, out-ports for checks and settings with mocks; JSON stores `image-update-checks.json`, `image-update-settings.json`; `ImageUpdateScheduler` (every minute); `/services` form for admins posting to `/image-updates` (admin-only), failures listed; removing a service deletes its check; boot wiring with `HttpImageRegistryPortImplementor` (10 s timeout), replaced by `ImageRegistryPortMock` in `RunningMyai`. The check also stores the registry digest of a floating tag a service is set to (for 09). `./gradlew build` passes.

Deviation: "switching on runs a check at once" means within the next scheduler minute, not inside the web request (a Docker Hub listing of Ollama takes several requests). The admin-only test covers a logged-out browser, not a logged-in non-admin.
