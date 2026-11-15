# 01 Module skeleton

Status: needs-triage

Spec: [../spec.md](../spec.md)

## What

Set up the new app in a new directory `server/app/` as its own Gradle build with hexagonal modules (per `.sandbox/config/claude/ARCHITECTURE.md` and spec "Target shape"), empty but building, with the boot module starting a Spring Boot app that serves an empty page shell. The running app (`server/myai-app/src`, its `Dockerfile`) must keep building and deploying unchanged until issue 13.

Existing pieces worth porting later rather than moving now: sysfs GPU metrics, Docker client and log streaming (`ContainerService`), Strata telemetry and Ollama calls (`OllamaService`), router streaming (`server/router`).

## Acceptance criteria

- [x] Modules exist and `./gradlew build` passes for the new app.
- [ ] The old app's image still builds from its unchanged `Dockerfile`.
- [x] Each module has a `README.md`.

## Decision

The new app lives in `server/app/`, fully separate from the old app; it replaces `server/myai-app/` in issue 14.

## Comments

- Implemented in `server/app/` (`server/myai` is the Compose wrapper script). Modules: `domain`, `port/in`, `port/out` (test-jar), `application`, `plugin-api`, `adapter/in/web`, `boot`; the other adapters (`docker`, `sysfs`, `file`, `plugin-loader`, `router`, `scheduler`) are added by the issues that need them. Conventions in `build-logic/`: `myai.java-conventions`, `myai.test-jar-conventions`, `myai.spring-adapter-conventions`, `myai.spring-boot-conventions`.
- Packages are `com.linkintersystems.myai.<layer>`; adapters drop the direction because `in` is a Java keyword: `com.linkintersystems.myai.adapter.web`.
- Old app untouched (no file under `server/myai-app/` changed); its Docker image build was not run.
