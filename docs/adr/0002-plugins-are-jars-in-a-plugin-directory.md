---
status: accepted
---

# Plugins are JARs loaded from a plugin directory, seeded with the bundled plugins on first start

LLM service types (Ollama, Strata, generic OpenAI/Anthropic, …) and routing strategy types (payload-based, model-based, passthrough, …) are plugins. We decided that every plugin, including the ones we ship, is a separate JAR that the myai app loads at startup from a plugin directory, which can be mounted from the host. The myai app image bundles the standard plugins; when the app starts for the first time it copies them into the plugin directory, and from then on the directory alone decides which plugins exist, so the user can delete the ones they don't want or add their own. Plugins depend only on a dedicated plugin API module, never on the app's internals or on each other. We chose this so that which types exist is the user's choice, not the image's, and so that bundled and third-party plugins are treated the same way.

## Considered Options

- **Plugins as modules compiled into the image**: simpler and type-safe, but adding or removing a type means rebuilding the image, and the user cannot remove a type.
- **Loading the bundled plugins directly from the image, with the plugin directory only for extra plugins**: the user could not remove a bundled plugin.

## Consequences

- The plugin API is a public contract: it must be versioned and kept stable, and the app must reject plugins built against an incompatible version.
- Each plugin's dependencies must be isolated from the app's and from other plugins'.
- Because the bundled plugins are copied only on first start, a newer app image does not by itself update the plugins already in the plugin directory. The user opts in per plugin: a file `.automatic-update` in the plugin directory lists, one per line, the plugins the app may replace with a newer bundled version when it starts. A plain entry means "update if present"; an entry prefixed with `+` means "install if missing, update if present", so a deleted plugin comes back only when the user asks for it. Every plugin therefore needs a stable identity independent of its file name.
- Plugins decide, the core acts: an LLM service type returns a declarative container spec instead of calling Docker, and a routing strategy type returns a routing decision (target LLM service and model, forward unchanged, or reject) instead of proxying the request, so that Docker access, forwarding, streaming and credentials stay in the core.
- Deleting a plugin does not delete what was configured with it: LLM services of its type become unknown-type LLM services, and if it provided the active routing strategy, the router rejects every request until the user activates another one.
