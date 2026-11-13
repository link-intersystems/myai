# 08 Openai compatible plugin

Status: needs-triage
Blocked by: 04

Spec: [../spec.md](../spec.md)

## What

Plugin `openai-compatible`: external LLM service type with URL and token (secret), models listed from `/v1/models`.

## Acceptance criteria

- [x] An external service's models appear as available models; its token is never rendered.

## Comments

- Implemented: plugin `plugins/openai-compatible` (type `openai-compatible`, bundled); core: `ExternalLlmServiceType.endpoint(config)`, `ServiceAddresses` (endpoint for external services, container address for running managed ones), service page without devices and lifecycle for services not run by myai.
- Fixed on the way: service calls dropped the endpoint's own path (`https://host/strata` + `/v1/models` went to `https://host/v1/models`).
- Not yet: custom CA / self-signed certificates (old `ssl-bundle`, `certs/ai-server.crt`); only the JDK trust store.
