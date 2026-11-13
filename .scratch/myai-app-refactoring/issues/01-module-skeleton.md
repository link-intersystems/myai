# 01 Module skeleton

Status: needs-triage

Spec: [../spec.md](../spec.md)

## What

Set up the new app in a new directory `server/myai/` as its own Gradle build with hexagonal modules (per `.sandbox/config/claude/ARCHITECTURE.md` and spec "Target shape"), empty but building, with the boot module starting a Spring Boot app that serves an empty page shell. The running app (`server/myai-app/src`, its `Dockerfile`) must keep building and deploying unchanged until issue 13.

Existing pieces worth porting later rather than moving now: sysfs GPU metrics, Docker client and log streaming (`ContainerService`), Strata telemetry and Ollama calls (`OllamaService`), router streaming (`server/router`).

## Acceptance criteria

- [ ] Modules exist and `./gradlew build` passes for the new app.
- [ ] The old app's image still builds from its unchanged `Dockerfile`.
- [ ] Each module has a `README.md`.

## Decision

The new app lives in `server/myai/`, fully separate from the old app; it replaces `server/myai-app/` in issue 14.
