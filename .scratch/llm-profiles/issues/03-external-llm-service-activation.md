# 03 External LLM service activation

Status: resolved

Spec: [../spec.md](../spec.md), "Active LLM service (external services)", "Design"

## What

External LLM services get an active/inactive state. It covers the domain value of inactive external services, `ExternalServiceActivationRepositoryPort` (JSON file in `adapter/out/file`, `PortMock`), and `ExternalLlmServiceActivationPort` (activate/deactivate). `ServiceEndpoints` returns `Unreachable("<name> is deactivated")` for an inactive one. Activate/Deactivate buttons go beside the state in `service-title.html` (on `/services` and the service page), and the dashboard shows the state. Backup exports and imports the inactive set.

## Acceptance criteria

- [x] Existing and new external services are active; a removed service drops out of the inactive set.
- [x] Any logged-in user can activate and deactivate an external service; managed services keep Start/Stop.
- [x] The router rejects a request routed to an inactive external service with "<name> is deactivated"; its models are not listed.
- [x] The state survives an app restart and the backup round trip.
- [x] Domain, application component and router tests; the `adapter/out/file` and `adapter/in/web` READMEs and `GLOSSARY.md` stay accurate.
