# Spec: one pluggable myai app

Status: needs-triage

Vocabulary per `GLOSSARY.md`. Decisions per `docs/adr/0001`–`0004`. Plugin interfaces per [plugin-api.md](plugin-api.md).

## Goal

Replace the hand-maintained stack (flat `server/myai-app`, separate `server/router`, `ollama-gpu` / `ollama-cpu` / `strata` services in `server/compose.yaml`, settings files read by entrypoint wrappers) with one hexagonal myai app in which the user, through the web UI:

- adds, configures, starts, restarts, stops and removes managed LLM services and adds external LLM services, each of an LLM service type contributed by a plugin;
- assigns LLM devices (GPUs by slot, the CPU) found on the myai server, with device conflicts warned about;
- installs models (open model selection) or picks one from a model catalog (fixed model selection);
- chooses and configures exactly one active routing strategy (payload-based, model-based, passthrough), each contributed by a plugin, for the router endpoint the app serves for Anthropic and OpenAI clients;
- watches all LLM services and LLM devices on the dashboard.

## Target shape

- **Deployment**: `server/compose.yaml` runs the myai app (plus nginx, Open WebUI, SearXNG, which stay outside the app). It creates a private network for the app and the LLM service containers it creates. LLM services are not published; clients reach them only through the router endpoint.
- **Modules** (hexagonal, per `.sandbox/config/claude/ARCHITECTURE.md`): `domain`, `port/in`, `port/out`, `application`, `adapter/in/{web,router,scheduler}`, `adapter/out/{docker,sysfs,file,plugin-loader}`, `boot`, plus `plugin-api` (JDK only, versioned) and one module per bundled plugin under `plugins/` (`ollama`, `strata`, `openai-compatible`, `payload-based`, `model-based`, `passthrough`), each built as a JAR into the image and seeded into the plugin directory on first start.

## Migration steps

Each step leaves a working system. Issues go to `issues/NN-<slug>.md`.

1. **Module skeleton**: set up the new app in `server/myai/` with its hexagonal Gradle modules, empty but building, separate from the untouched old app in `server/myai-app/`; useful old code is ported in the steps that need it.
2. **Plugin API and loader**: `plugin-api` module; loading JARs from the plugin directory, API version check, first-start seeding, `.automatic-update` (`+` entries), plugin static assets.
3. **LLM devices**: discover GPUs (identified by slot, discrete and integrated, marked as such) and the CPU; missing devices.
4. **LLM service catalog**: persistent LLM services (type, name, plugin settings, secrets stored separately, device assignment); UI shell that hosts plugin settings fragments via the core's Thymeleaf; unknown-type LLM services.
5. **Container lifecycle**: core creates/starts/restarts/stops/removes containers from a `ContainerSpec` on the private network with ownership labels; recognises its containers after its own restart; device conflict warning; restart required; log streaming.
6. **Ollama plugin**: one plugin contributing two managed LLM service types, **Ollama (ROCm)** and **Ollama (Vulkan)**, with open model selection (install/remove, load/unload) and a status card. They share all behaviour except image and device passing: ROCm passes `/dev/kfd` and the render nodes and selects GPUs via `ROCR_VISIBLE_DEVICES`; Vulkan passes only the assigned GPUs' render nodes (what `server/update-ollama-render-env.sh` works out by hand today). Replaces `ollama-gpu` and `ollama-cpu` in Compose.
7. **Strata plugin**: managed type with model catalog, context size, parallelism, GPU roles, telemetry card. Replaces `strata` in Compose and its entrypoint settings files.
8. **OpenAI-compatible plugin**: external type with URL and token.
9. **Router endpoint in the core**: Anthropic `/v1/messages`, OpenAI `/v1/chat/completions` and `/v1/models`, forwarding and streaming per routing decision, error for stopped or deleted services.
10. **API translation**: Anthropic ↔ OpenAI, streaming and tool calls (ADR 0004).
11. **Routing strategy plugins**: passthrough, model-based, payload-based (router model via `ModelClient`, test button). Replaces `server/router` and the `router` Compose service.
12. **Dashboard**: overview of LLM services (state, loaded models, plugin status cards) and LLM devices (load, VRAM, temperature, history).
13. **Deployment cut-over**: final `compose.yaml` (app + private network, Docker access widened for create/remove), nginx and Open WebUI pointed at the router endpoint, direct `/ollama/` paths removed, Ansible role updated.
14. **Clean-up**: remove the old router, settings-file entrypoint wrappers, `dashboard.servers` / `containers.*` configuration; update `CLAUDE.md`, READMEs.

## Open questions

1. ~~Existing data~~ Resolved: no import. The user re-creates LLM services and routing strategies by hand; the old configuration files are not read.
2. ~~Docker access~~ Resolved: keep a socket proxy (today's `docker-proxy`) with an allow-list widened to the operations the app needs (create, remove, start, stop, restart, inspect, logs, network connect, image pull); everything else, such as `exec` and image builds, stays blocked. Restricting to the app's own containers is the app's job.
3. ~~Step order~~ Resolved: all at once. Steps 1–12 build and test the new app without touching the running stack (the "replaces …" notes describe the end state); step 13 switches over in one go.
4. ~~LLM service images~~ Resolved: stock upstream images (`ollama/ollama:rocm`, Strata's published image); the plugin passes all settings as environment and command, so `server/ollama/` and the Strata entrypoint wrapper go away. What `server/ollama/entrypoint.sh` does today moves into the Ollama plugin: device selection becomes environment (`ROCR_VISIBLE_DEVICES` …); pulling the models in `models-*.txt` and creating context-size variants (`target base context`) become model installs through the Ollama API after start; the readiness marker becomes the spec's health path.
