# 08 LLM profiles in the backup file

Status: resolved
Blocked by: 04

Spec: [../spec.md](../spec.md), "Persistence, restart and backup"

## What

`BackupPortImplementor` exports the LLM profiles (with their services and routing strategy, without the active id) and imports them by adding or replacing profiles. The service and strategy references are mapped the same way the backup already maps routing strategies to services.

## Acceptance criteria

- [x] Export, then import into an empty server, restores the profiles with their members.
- [x] Import sets no active LLM profile and starts or stops nothing.
- [x] References to services or strategies missing from the imported file are dropped.
- [x] Application component test and a boot backup round-trip test.
