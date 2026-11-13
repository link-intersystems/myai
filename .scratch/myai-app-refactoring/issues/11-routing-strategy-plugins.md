# 11 Routing strategy plugins

Status: needs-triage
Blocked by: 09

Spec: [../spec.md](../spec.md)

## What

Plugins `passthrough`, `model-based`, `payload-based` (router model via `ModelClient`, classifier instruction, route criteria, default route, prompt test button), each with its settings page; routes to deleted services shown as broken. Covers what `server/router` does today.

## Acceptance criteria

- [x] Each strategy can be configured and activated; exactly one is active.
- [x] Payload-based routing classifies a sample prompt via the test button.
- [x] Passthrough forwards `/v1/models` unchanged.

## Comments

- Implemented: plugins `plugins/passthrough`, `plugins/model-based`, `plugins/payload-based` (bundled) and the library `plugins/routing-support`; core: strategy settings pages at `/routing/<type>` (`EditRoutingStrategyPort`), `ServiceDirectory` (services, their models, `connectionTo`) for `PageContext` and `RoutingContext`, `SubmitResult.Preview`; routing text now the last 2000 characters of the latest user text, else the last four messages (as the old router).
- Instead of a `ModelClient.complete(...)`, strategies get an authenticated `ServiceConnection` to any reachable service: payload-based routing calls `/v1/systemone` with the old router's payload (model, state, keep_alive, a `choice` question with instructions and criteria), which is what the router model needs.
- The old router's disabled and bypassed modes are both passthrough.
- Classification against a real router model and Ollama's `/v1/systemone` was not run here (fake answers only); check on the myai server with the `tev1:4b` model.
