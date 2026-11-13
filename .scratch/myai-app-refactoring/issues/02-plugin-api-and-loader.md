# 02 Plugin api and loader

Status: needs-triage
Blocked by: 01

Spec: [../spec.md](../spec.md)

## What

Create the `plugin-api` module (JDK only, versioned) per `plugin-api.md`, and the loader that reads plugin JARs from the plugin directory: API version check, isolated class loading, first-start seeding of the bundled plugins, `.automatic-update` (plain = update if present, `+` = install if missing), serving `static/` assets at `/plugins/{id}/…` (ADR 0002, 0003).

## Acceptance criteria

- [ ] A test plugin JAR in the plugin directory is found; an incompatible API version is rejected with a clear message.
- [ ] First start copies the bundled plugins; a later start does not, except per `.automatic-update`.
- [ ] Plugin templates render through the core's Thymeleaf via `PageContext.render`.
