# myai-plugin-api

The versioned plugin API that LLM service type and routing strategy type plugins implement (ADR 0002, 0003; sketch in `.scratch/myai-app-refactoring/plugin-api.md`). JDK only, no Spring.

A plugin is a JAR with:

- manifest attributes `Myai-Plugin-Id`, `Myai-Plugin-Version` and `Myai-Plugin-Api-Version` (`PluginManifest`); the app loads it if the API version has the same major and at most the minor of `MyaiPlugin.API_VERSION`;
- exactly one `MyaiPlugin` registered in `META-INF/services/com.linkintersystems.myai.plugin.api.MyaiPlugin`;
- Thymeleaf templates under `templates/` (rendered via `PageContext.render(name, variables)`) and assets under `static/` (served at `/plugins/{id}/…`).

An `LlmServiceType` has `defaultSettings()` and a `SettingsPage<LlmServiceConfig>`: `render` returns the type's settings fragment, `submit` gets the posted `FormData` and returns `Saved(settings)` or `Invalid(page)`. `Settings` holds plain values and `Secret`s; the core stores secrets separately. While rendering and submitting, stored secrets are `Secret.REDACTED` (`reveal()` throws), so a page can only show whether one is set; returning a redacted secret in `Saved` keeps the stored value, a new `Secret` replaces it, leaving it out deletes it.

A `ManagedLlmServiceType` also returns a `ContainerSpec` (built with `ContainerSpec.Builder`) from the service's config with its secrets revealed: image, entrypoint, command, environment, device nodes, groups, named volumes, shm size, unlimited memlock, stop timeout and API port. Name, network, labels and volume names are the core's. A running service needs a restart when the spec it would get now differs from the one it was started with.

Templates are evaluated with Thymeleaf's standard (OGNL) dialect, outside a web context: objects passed as variables must be of public types to be read in expressions, and links must not be context-relative (`@{/…}`); a service page's actions are posted to the relative URL `|${serviceId}/actions/<action>|` (the page is `/services/<id>`). On a settings page, `<button type="button" data-generate-secret="<field>">Generate</button>` fills the input named `<field>` with a random 48-character hex key and shows it; the key is saved with the form. Settings pages are laid out as a grid (label, input, extras) when each row is `<p><label>Text <input></label> extras</p>`; a `<fieldset class="rows">` keeps its rows as plain lines instead. `<button type="button" class="suggest" data-suggest="<field>" data-values="<v1> <v2> …" title="Default values"></button>` opens an overlay of the space-separated values (multiples of 1024 shown as e.g. `32k`); choosing one fills the input named `<field>`, which still accepts any typed value. Device telemetry is shown like the dashboard's device rows with `<div class="telemetry-rows"><div class="telemetry-row"><span class="name">GPU</span><div class="readings"><span class="reading" title="Memory"><svg class="icon" …></svg><span>30.0 / 32.0 GB</span></span> …</div></div></div>`, readings in the order memory, load, temperature, power (the icons are inline SVGs; the Strata panel has them).

A managed type that implements `WebInterface` exports a web UI of its service: `webInterfacePath(config)` returns the path on the API port (empty: not exported, e.g. switched off in its settings); the core shows it framed at `/services/<id>/web/` and forwards `/services/<id>/web/direct/**` to it, with the type's credentials, and the dashboard links it while the service runs. The UI must use relative links, since it is served below that path. (API 1.1.)

A `ServicePanel` may also render a panel while its service is stopped (`renderStoppedPanel`, API 1.2). A managed type that implements `RouterClient` (API 1.3) uses the router itself: `routerEnvironment(config, access)` returns the environment the core adds to its container, from `RouterAccess` (the router URL inside the Docker network and the service's own router token, which the router accepts while the service exists).

A type that implements `BearerAuthenticated` gets its `bearerToken(config)` sent as `Authorization: Bearer …` on every call the core makes to its service.

An `ExternalLlmServiceType` runs elsewhere: it returns the service's `endpoint(config)`, which the core calls instead of a container (paths are appended to the endpoint, including its own path); it has no lifecycle and no LLM devices.

A `RoutingStrategyType` creates a `RoutingStrategy` from its settings and a `RoutingContext` (the LLM services and whether they are reachable). For each request it gets an `InferenceRequest` (kind: messages, chat completions, models or other; the requested model; the latest user text) and returns a `RoutingDecision`: `RouteTo(service, model)`, `ForwardUnchanged(service, replaceModel?)`, `ListModels(models)` or `Reject(status, reason)`. The core does the forwarding.

`PageContext` and `RoutingContext` give plugins the LLM services (`services()`, with whether they are reachable), the available models of a service (`modelsOf`, pages only) and an authenticated `ServiceConnection` to a reachable one (`connectionTo`). A routing strategy type has a `SettingsPage<Settings>` shown at `/routing/<id>` for each routing strategy of that type (each has its own `Settings`); `SubmitResult.Preview(page)` shows a page without saving (e.g. to test settings).

`LlmServiceType.apis()` names the APIs a service speaks (`ANTHROPIC`, `OPENAI`); the router translates a request when the chosen service does not speak the client's.
