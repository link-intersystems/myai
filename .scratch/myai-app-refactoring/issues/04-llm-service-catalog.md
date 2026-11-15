# 04 Llm service catalog

Status: needs-triage
Blocked by: 02, 03

Spec: [../spec.md](../spec.md)

## What

Persistent LLM services (type, name, plugin settings, device assignment) with secrets stored separately and never rendered back. UI: add an LLM service by choosing its LLM service type, page shell hosting the type's settings fragment, submit via `SettingsPage.submit`. Services whose type no plugin provides are unknown-type LLM services.

## Acceptance criteria

- [x] Add, edit, remove an LLM service through the UI with a fake plugin.
- [x] A secret is stored separately and only shown as set/not set.
- [x] Deleting the plugin JAR leaves its services listed as unknown-type, removable but not editable.

## Comments

- Implemented in `server/app/`: plugin API `Settings`, `Secret`, `FormData`, `SettingsPage`, `SubmitResult`, `LlmServiceConfig`, `LlmDevice`; domain `LlmService` (id, name, type, plain settings, `DeviceAssignment`); ports `ListLlmServiceTypesPort`, `ListLlmServicesPort`, `CreateLlmServicePort`, `EditLlmServicePort`, `RemoveLlmServicePort`; JSON storage in `adapter/out/file`; web `/services`, `/services/{id}`, `CrossSiteRequestGuard`; tested end to end with the test plugin's `greeting` type.
- Secrets: never rendered because plugins only ever see `Secret.REDACTED` for stored secrets (also on submit); stored in `secrets/llm-service-secrets.json`, `rw-------`.
- Device assignment is rendered by the core (checkboxes, missing devices flagged and kept); the plugin gets the assigned devices in `LlmServiceConfig`. Submitted devices must be found or already assigned.
- Names are unique ignoring case; ids are random UUIDs. Core form fields are `service-name` / `service-devices`, everything else goes to the plugin.
- Not yet: nicer UI (plain forms, no JS), a confirmation before remove, `PageContext.services()` (issue 11).
