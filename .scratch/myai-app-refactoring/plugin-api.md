# Plugin API sketch

Draft for discussion. Vocabulary per `GLOSSARY.md`; decisions per ADR 0001–0003. Module `myai-plugin-api`: JDK only, no Spring, versioned. Signatures are illustrative, not final.

## Entry point

One `ServiceLoader` entry per plugin JAR. Its identity (id, version, API version) is read from the JAR manifest (`Myai-Plugin-Id`, `Myai-Plugin-Version`, `Myai-Plugin-Api-Version`), so the core can seed, update and reject plugins without loading them.

```java
public interface MyaiPlugin {
    String API_VERSION = "1.0";
    List<LlmServiceType> llmServiceTypes();
    List<RoutingStrategyType> routingStrategyTypes();
    List<String> assets();                            // scripts/styles under static/, served at /plugins/{id}/…
}
```

## Shared: settings pages (ADR 0003)

LLM service types and routing strategy types both have a settings page. The core stores each one's settings as an opaque `Settings` map and never interprets it, except for secrets: a plugin marks a value as secret, and the core stores it separately with restricted permissions, never renders it back into a page (templates only see whether it is set) and keeps it out of logs.

```java
public final class Settings {                         // immutable
    Optional<String> get(String key);
    Optional<Secret> secret(String key);              // stored secrets arrive as Secret.REDACTED: reveal() throws
    Settings with(String key, String value);
    Settings withSecret(String key, Secret value);    // REDACTED kept as stored, new Secret replaces, absent deletes
    Settings without(String key);
}
```

```java
public interface SettingsPage<C> {                    // C = what the page is about
    Html render(C subject, PageContext context);
    SubmitResult submit(C subject, FormData form, PageContext context);
}

public sealed interface SubmitResult {
    record Saved(Settings settings) implements SubmitResult {}
    record Invalid(Html page) implements SubmitResult {}   // re-rendered with errors
}

public interface PageContext {
    Html render(String template, Map<String, Object> variables);  // core's Thymeleaf, template from plugin JAR
    List<LlmDevice> devices();                                     // all found, incl. missing ones
    LlmServices services();                                        // names, types, available models
    ModelClient models();                                          // e.g. a "test this prompt" button
}

public interface ModelClient {
    String complete(ServiceId service, ModelName model, String system, String user);
}
```

## LLM service types

Capabilities are separate interfaces (ISP): a type implements only what it has.

```java
public interface LlmServiceType {
    TypeId id();                                      // e.g. "ollama-rocm", "ollama-vulkan", "strata", "openai-compatible"
    String displayName();
    Set<ApiFlavor> apis();                            // OPENAI, ANTHROPIC
    Settings defaultSettings();
    SettingsPage<LlmServiceConfig> settingsPage();
    List<ModelName> availableModels(LlmServiceConfig config, ServiceConnection connection);
}

/** Runs on the myai server; the core creates and controls its container (ADR 0001). */
public interface ManagedLlmServiceType extends LlmServiceType {
    ContainerSpec containerSpec(LlmServiceConfig config);   // pure: settings + devices -> spec
}

/** Runs elsewhere; no lifecycle, no devices. */
public interface ExternalLlmServiceType extends LlmServiceType {
    Endpoint endpoint(LlmServiceConfig config);       // URL + credentials from its settings
}

/** Open model selection: user installs/removes models (Ollama). */
public interface ModelInstalling {
    Progress install(ModelName model, ServiceConnection connection);
    void remove(ModelName model, ServiceConnection connection);
}

/** Fixed model selection: catalog to choose one model from (Strata). The choice lives in its Settings. */
public interface ModelCatalog {
    List<ModelName> catalog();
}

/** Optional status card on the dashboard: loaded models, telemetry, VRAM ... */
public interface StatusReporting {
    Html renderStatus(LlmServiceConfig config, ServiceConnection connection, PageContext context);
}
```

Value types (records, provided by the core):

```java
record LlmServiceConfig(String id, String name, Settings settings, List<LlmDevice> devices) {}  // devices = assigned, incl. missing
record LlmDevice(LlmDeviceId id /* PCI slot or "cpu" */, LlmDeviceKind kind /* DISCRETE_GPU, INTEGRATED_GPU, CPU */, String name, List<String> deviceNodes) {}
// missing devices: DeviceAssignment.resolveAgainst(found) -> AssignedDevice(id, Optional<LlmDevice>)
record ContainerSpec(String image, List<String> entrypoint, List<String> command, Map<String, String> environment,
                     List<Path> deviceNodes, List<String> groups /* render, video */, List<Volume> volumes,
                     Resources resources /* shm size, memlock ulimit */, Duration stopGracePeriod,
                     int apiPort, String healthPath) {}
interface ServiceConnection { /* HTTP to the service, address and token resolved by the core */ }
```

The core adds what no plugin may decide: container name, ownership labels, private network, restart policy.

## Routing strategy types

```java
public interface RoutingStrategyType {
    TypeId id();                                      // "payload-based", "model-based", "passthrough"
    String displayName();
    Settings defaultSettings();
    SettingsPage<Settings> settingsPage();
    RoutingStrategy create(Settings settings, RoutingContext context);
}

public interface RoutingStrategy {
    RoutingDecision decide(InferenceRequest request);
    List<ModelName> advertisedModels();               // what /v1/models returns
}

public sealed interface RoutingDecision {
    record RouteTo(ServiceId service, ModelName model) implements RoutingDecision {}
    record ForwardUnchanged(ServiceId service, Optional<ModelName> replaceModel) implements RoutingDecision {}
    record Reject(String reason) implements RoutingDecision {}
}

public interface RoutingContext {
    LlmServices services();
    ModelClient models();                             // router model call
}

record InferenceRequest(ApiFlavor api, String path, Optional<ModelName> model, String routingText) {}
```

The core does forwarding, streaming, model rewrite, credentials, and the error for stopped services.

## Open questions

1. ~~API mismatch~~ Resolved (ADR 0004): the core translates between the Anthropic and OpenAI APIs, so a route may target any service whatever its `apis()`.
2. ~~Secrets~~ Resolved: plugins mark secrets via `Settings.withSecret`; the core stores them separately and never renders them.
3. ~~Static assets~~ Resolved: the core serves a plugin's JAR resources under `static/` at `/plugins/{plugin-id}/…` and includes the plugin's declared scripts and styles on pages that show its fragments (`MyaiPlugin.assets()`).
4. ~~Deleted services~~ Resolved: deleting an LLM service keeps routes to it; at runtime they fail like a stopped service. A strategy's settings page shows them as broken, using `LlmServices` from the `PageContext` to see which services no longer exist.
5. ~~Router model from settings pages~~ Resolved: `PageContext` and `RoutingContext` share `ModelClient`, so a settings page can test a classification.
