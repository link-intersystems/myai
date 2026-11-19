# 01 Router API mode setting

Status: ready-for-agent

Spec: [../spec.md](../spec.md), "The setting"

## What

`RouterSettings` gets the Router API mode (OpenAI or Anthropic, default OpenAI) beside `activeStrategy` and `strategies`. `JsonRouterSettingsRepositoryPortImplementor` stores it; a stored file without it reads as OpenAI. `BackupDocument` / `RestoredRouting` export and import it. Admins set it on `/routing` (`routing.html` + controller) beside the routing strategies; other users see it read-only. No router behaviour changes yet.

## Acceptance criteria

- [ ] A new and an existing router configuration have mode OpenAI.
- [ ] An admin can switch the mode on `/routing`; a non-admin cannot (sees it read-only, a forged POST is rejected).
- [ ] The mode survives an app restart and the backup round trip.
- [ ] Domain, file adapter and boot (`RunningMyai`) tests; the `adapter/out/file` and `adapter/in/web` READMEs and `server/app/README.md` stay accurate.
