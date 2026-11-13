# 04 Llm service catalog

Status: needs-triage
Blocked by: 02, 03

Spec: [../spec.md](../spec.md)

## What

Persistent LLM services (type, name, plugin settings, device assignment) with secrets stored separately and never rendered back. UI: add an LLM service by choosing its LLM service type, page shell hosting the type's settings fragment, submit via `SettingsPage.submit`. Services whose type no plugin provides are unknown-type LLM services.

## Acceptance criteria

- [ ] Add, edit, remove an LLM service through the UI with a fake plugin.
- [ ] A secret is stored separately and only shown as set/not set.
- [ ] Deleting the plugin JAR leaves its services listed as unknown-type, removable but not editable.
