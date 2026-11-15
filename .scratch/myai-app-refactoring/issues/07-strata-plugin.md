# 07 Strata plugin

Status: needs-triage
Blocked by: 05

Spec: [../spec.md](../spec.md)

## What

Plugin `strata`: managed type with fixed model selection (model catalog), context size, parallel requests, GPU roles, telemetry status card; stock image with settings as environment, memlock/shm/groups/stop grace period in the spec.

## Acceptance criteria

- [ ] Choosing a catalog model and restarting serves that model.
- [x] Telemetry card shows engine state, slots, speed and per-GPU metrics.

## Comments

- Implemented: plugin `plugins/strata` (type `strata`), bundled next to Ollama; core addition `BearerAuthenticated` (the core adds `Authorization: Bearer` to service calls; issue 09 will reuse it for forwarding). See `plugins/strata/README.md`.
- GPU roles map to card numbers in slot order of the assigned GPUs, assuming Strata/ROCm numbers the passed GPUs in PCI order. A GPU assigned in the same save gets the default role (first main, others helper) until roles are chosen.
- Tested with a fake Strata (plugin component test) and the real plugin JAR in the boot semi-integration test (two fake sysfs GPUs, in-memory runtime). Not run against a real Strata container (no image pulls in the sandbox): the first criterion ("serves that model after restart") needs a check on the myai server.
