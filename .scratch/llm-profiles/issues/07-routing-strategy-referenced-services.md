# 07 Warn when the routing strategy needs services outside the profile

Status: ready-for-agent
Blocked by: 04

Spec: [../spec.md](../spec.md), "Editing" (second warning), "Design" (plugin-api `ReferencedServices`)

## What

Add the optional plugin-api capability `ReferencedServices` with `Set<String> referencedServices(Settings settings)`, which returns the URL names a routing strategy's routes and router model refer to. Bump `myaiPluginApiVersion` (minor) and `MyaiPlugin.API_VERSION`. Implement it in the payload-based routing, model-based routing and passthrough plugins (shared code in `plugins/routing-support`). The core maps the URL names to LLM services, and `LlmProfileWarnings` adds "<strategy> sends requests to <service>, which is not in this profile".

## Acceptance criteria

- [ ] Each bundled routing strategy type reports exactly the services its routes and router model use.
- [ ] The warning appears live in the edit form and on the row, and never blocks saving or switching.
- [ ] A strategy type without `ReferencedServices` produces no such warning.
- [ ] Plugin tests per strategy type, a `LlmProfileWarnings` domain test, and the plugin-api README/version updated.
