# myai app

The one pluggable myai app (see `GLOSSARY.md`, `docs/adr/` and `.scratch/myai-app-refactoring/spec.md` at the repo root). It replaced the former `server/myai-app/` (dashboard) and `server/router/`.

Hexagonal layout per `.sandbox/config/claude/ARCHITECTURE.md`; Gradle project names are `myai-<path joined with ->`. Shared build conventions live in `build-logic/`.

```bash
./gradlew build                      # compile and test everything
./gradlew :myai-boot:bootRun         # run locally on http://localhost:8080
```

Configuration: `myai.plugins.directory` (default `plugins`), the plugin directory the user may mount and edit, and `myai.plugins.bundled-directory` (default `bundled-plugins`), the plugins shipped with the image, copied into the plugin directory on first start together with a `.automatic-update` that lists them (one plugin id per line; `+id` also installs a missing one), so they are updated when the image brings a newer version or a rebuild of the same version (a different SHA-256); the user may edit or delete it.
`myai.devices.sys-root` (default `/sys`) and `myai.devices.proc-root` (default `/proc`) are where LLM devices are discovered; `myai.devices.integrated-gpus` lists the PCI ids (`0xvvvv:0xdddd`) of integrated GPUs. `myai.devices.amdgpu-ids` (default `/usr/share/libdrm/amdgpu.ids`, package `libdrm-common`) and `myai.devices.pci-ids` (default `/usr/share/misc/pci.ids`, package `pci.ids`) are the GPU name databases; in `compose.yaml` they are read from the host's `/usr/share`. A GPU found in neither gets an info icon on the dashboard that explains how to install them.
`myai.data-dir` (default `data`) holds what is edited in the UI: `llm-services.json` and, owner-only, `secrets/`.

Web UI: `/services` lists the LLM services and adds one of a plugin's LLM service type; `/services/{id}` edits its name, its LLM devices and the type's own settings (the plugin's HTML fragment). Every non-GET request from another site (`Sec-Fetch-Site`, else `Origin`) is rejected.
`myai.docker.host` (default `unix:///var/run/docker.sock`) and `myai.docker.network` (default `myai-llm`, must exist) are where managed LLM services run. A service's page starts, restarts and stops it, warns about device conflicts with running services (stop them, start anyway, cancel), shows "restart required" when its settings changed since it was started, and streams its container log (`/services/{id}/logs`, server-sent events).

Plugins: `plugins/<name>/` modules built with `myai.plugin-conventions` (manifest identity, dependencies inside the JAR, API version `myaiPluginApiVersion` in `gradle.properties` = `MyaiPlugin.API_VERSION`). `boot` collects them into `build/bundled-plugins`; `bootRun` uses that as the bundled directory and keeps its plugins and data in `boot/build/run/`. `myai.docker.device-groups` lists the group ids (render, video) added to containers that get GPU device nodes.

Router: `/router/**` is the Anthropic- and OpenAI-compatible endpoint (`/router/v1/messages`, `/router/v1/chat/completions`, `/router/v1/models`; any other path for passthrough); clients use `<app>/router` as their base URL. The active routing strategy (chosen at `/routing`, stored in `router.json` in `myai.data-dir`) decides per request; the core forwards to the chosen LLM service with its credentials (client `Authorization` / `x-api-key` are dropped), rewrites the model, and streams the answer back. Without an active strategy, or when its plugin is gone, every request gets a 503 in the client's API format. When the chosen service does not speak the client's API (`LlmServiceType.apis()`), messages and chat completions are translated between the Anthropic and OpenAI APIs, streams and tool calls included. Requests run on virtual threads.

Dashboard (`/`): every LLM device with load, memory, temperature and power and 5-minute load and temperature bars (sampled every 5 s), and every LLM service with its state and its plugin's panel. The cards refresh every 5 s through `/dashboard/cards`, the next request only after the last answer, and not while a form on the page has the focus.
