# 07 Strata plugin

Status: needs-triage
Blocked by: 05

Spec: [../spec.md](../spec.md)

## What

Plugin `strata`: managed type with fixed model selection (model catalog), context size, parallel requests, GPU roles, telemetry status card; stock image with settings as environment, memlock/shm/groups/stop grace period in the spec.

## Acceptance criteria

- [ ] Choosing a catalog model and restarting serves that model.
- [ ] Telemetry card shows engine state, slots, speed and per-GPU metrics.
