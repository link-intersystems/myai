# 11 Routing strategy plugins

Status: needs-triage
Blocked by: 09

Spec: [../spec.md](../spec.md)

## What

Plugins `passthrough`, `model-based`, `payload-based` (router model via `ModelClient`, classifier instruction, route criteria, default route, prompt test button), each with its settings page; routes to deleted services shown as broken. Covers what `server/router` does today.

## Acceptance criteria

- [ ] Each strategy can be configured and activated; exactly one is active.
- [ ] Payload-based routing classifies a sample prompt via the test button.
- [ ] Passthrough forwards `/v1/models` unchanged.
