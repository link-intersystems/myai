# 02 Plugin api and loader

Status: needs-triage
Blocked by: 01

Spec: [../spec.md](../spec.md)

## What

Create the `plugin-api` module (JDK only, versioned) per `plugin-api.md`, and the loader that reads plugin JARs from the plugin directory: API version check, isolated class loading, first-start seeding of the bundled plugins, `.automatic-update` (plain = update if present, `+` = install if missing), serving `static/` assets at `/plugins/{id}/…` (ADR 0002, 0003).

## Acceptance criteria

- [x] A test plugin JAR in the plugin directory is found; an incompatible API version is rejected with a clear message.
- [x] First start copies the bundled plugins; a later start does not, except per `.automatic-update`.
- [x] Plugin templates render through the core's Thymeleaf via `PageContext.render`.

## Comments

- Implemented in `server/app/`: `plugin-api` (`MyaiPlugin`, minimal `LlmServiceType` / `RoutingStrategyType`, `PageContext`, `Html`, `TypeId`, `PluginManifest`), domain `PluginId` / `PluginVersion` / `PluginApiVersion` / `AutomaticUpdatePolicy` / `PluginResourcePath`, `LoadPluginsPort` and `ReadPluginAssetPort`, `PluginRegistry` and `PluginPageContext` in `application`, adapters `plugin-loader` (JDK only) and `thymeleaf`, asset endpoint `/plugins/{id}/**`, wiring in `boot` (`myai.plugins.directory`, `myai.plugins.bundled-directory`); plugins load before the web server starts.
- Plugin identity comes from manifest attributes, not from code, so seeding, updates and the API check work without loading classes. API compatible = same major, plugin minor ≤ app minor. Updates only replace with a strictly newer version.
- Isolation: each plugin gets its own class loader whose parent sees only the JDK and `com.linkintersystems.myai.plugin.api`; a plugin's own third-party dependencies must be packed into its JAR (handled by the bundled-plugin build convention in issue 06).
- Not yet: `PageContext.devices()/services()/models()` (issues 03, 04, 11), the Gradle convention that builds bundled plugin JARs into the image (first real plugin, issue 06).
