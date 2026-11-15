---
status: accepted
---

# Plugins render their own UI fragments with the core's template engine

Each LLM service type needs its own settings page (parallelism, context size, GPU roles, …). We decided that a plugin renders its UI itself as HTML fragments, which the core places into its page shell, rather than declaring a settings schema for the core to render. A plugin renders a fragment by handing a template from its own JAR and a map of variables to a renderer offered by the plugin API, which uses the core's Thymeleaf; form posts reach the plugin as plain form data through the plugin API, and the plugin answers with HTML or a saved result. We chose plugin-rendered UI so that a type is not limited to what a generic form can express, and the core's renderer so that plugins need no template engine of their own and look like the core pages, without tying the plugin API to Spring.

## Considered Options

- **Schema-driven settings rendered by the core**: smaller plugin interface and a uniform UI, but every new kind of setting needs a change in the core.
- **Plugins as Spring MVC controllers with Thymeleaf templates**: familiar, but ties the plugin API to the app's Spring Boot version.
- **Plugins bringing their own template engine**: no dependency on Thymeleaf, but every plugin ships and maintains an engine and the UI drifts apart.

## Consequences

- Plugin templates depend on Thymeleaf's template syntax and on the core's CSS classes, which become part of the plugin API's contract.
- The core, not the plugin, enforces the cross-site request guard on plugin form posts.
