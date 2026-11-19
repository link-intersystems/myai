# 01 Router API mode setting

Status: resolved

Spec: [../spec.md](../spec.md), "The setting"

## What

Each `RoutingStrategyConfig` gets a Router API mode (OpenAI or Anthropic, default OpenAI). `JsonRouterSettingsRepositoryPortImplementor` stores it per strategy; a stored strategy without it reads as OpenAI. `BackupDocument` exports and imports it with each strategy. It is set beside the name on `/routing/<id>` (`routing-strategy.html`, `RoutingStrategyChanges`/`RoutingStrategyEditor`); a form without the field keeps the mode. No router behaviour changes yet.

## Acceptance criteria

- [x] A new and an existing routing strategy have mode OpenAI.
- [x] Whoever may edit a strategy sets its mode on `/routing/<id>`; each strategy keeps its own mode; a form without the field keeps it.
- [x] The mode survives an app restart and the backup round trip.
- [x] Domain, application component, file adapter, JSON adapter and boot (`RunningMyai`) tests; `server/app/README.md` and `GLOSSARY.md` stay accurate.
