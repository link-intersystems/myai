# 01 One plugin interface per plugin kind

Status: ready-for-agent

Spec: [../spec.md](../spec.md), "Step 1"

## What

Split `MyaiPlugin` (`plugin-api`) into the base `MyaiPlugin` (keeps `assets()`, still the `ServiceLoader` service) and `LlmServicePlugin` (`llmServiceTypes()`) and `RoutingPlugin` (`routingStrategyTypes()`), both extending it. The core (`LlmServiceTypes`, `RoutingStrategyTypes`, `PluginWebInterfaceNames`, the plugin loader) asks a plugin for its types through the interface it implements. `ServiceLoaderPluginClassLoadingPortImplementor` rejects a plugin class that implements none or more than one of the kind interfaces. Migrate all bundled plugins and the test plugins; `myaiPluginApiVersion` / `MyaiPlugin.API_VERSION` = `1.11`. `AgentPlugin` comes with issue 02.

## Acceptance criteria

- [ ] Every bundled plugin implements exactly one of `LlmServicePlugin`, `RoutingPlugin`; behaviour is unchanged (all existing tests pass).
- [ ] A plugin class implementing neither or both is rejected when loaded, with a message naming the plugin.
- [ ] Plugin loader, application component and boot (`RunningMyai`) tests; `plugin-api/README.md`, `server/app/README.md` and ADR 0002 references stay accurate.
