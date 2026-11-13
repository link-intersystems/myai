# 05 Container lifecycle

Status: needs-triage
Blocked by: 04

Spec: [../spec.md](../spec.md)

## What

The core creates, starts, restarts, stops and removes managed LLM services' containers from the plugin's `ContainerSpec` (ADR 0001): private network, ownership labels, recognising its containers after its own restart, never touching others. Device conflict warning with stop-other / start-anyway / cancel; restart required state; log streaming. Docker reached through the socket proxy with the widened allow-list.

## Acceptance criteria

- [ ] Start/stop/restart/remove of a managed LLM service with a fake plugin against a real Docker daemon.
- [ ] Starting a service that shares a device with a running one warns and offers the three choices.
- [ ] Changing settings of a running service shows restart required until restarted.
