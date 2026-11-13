# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

Record conventions, preferences and other durable guidance in this file (version-controlled), not in Claude's per-user memory under `~/.claude/projects/`.

Keep answers shorter. If a step by step guide is the answer, provide one step at a time and do not list all steps at once.

## Repository Layout

Everything lives under **`server/`**: the Docker Compose stack for the physical `myai` inference server — Ollama (GPU + CPU variants), a Spring Boot model router (`server/router/`), an nginx reverse proxy — and, in **`server/myai-app/`**, the myai app: a Spring Boot (Java) web app that polls one or more Ollama servers and shows loaded models/VRAM usage. `server/myai-app/` and `server/router/` are each a self-contained single-project Gradle build (`myai-app`, `myai-router`) and also their Docker build context.

## Dashboard (Java/Spring Boot)

Spring Boot 3.5.16, Java 25 toolchain (Java 17+ source-compatible per README), Gradle Kotlin DSL. Run Gradle from `server/myai-app/`. Hexagonal layout per `.sandbox/config/claude/ARCHITECTURE.md`, one Gradle project per directory (`myai-app-<path joined with ->`, `build-logic/` holds the shared conventions): `domain/`, `port/in/`, `port/out/` (with `*PortMock` test-jar), `application/`, `adapter/in/{web,scheduler}`, `adapter/out/{ollama,ollama-library,docker,sysfs,file}`, `boot/`. Each module has a `README.md`.

```bash
./gradlew :myai-app-boot:bootRun                                 # run locally, queries http://localhost:11434/api/ps by default
OLLAMA_URL=https://ai.fritz.box/ollama ./gradlew :myai-app-boot:bootRun   # against a reverse-proxied Ollama
./gradlew clean test :myai-app-boot:bootJar                        # full build + tests
./gradlew :myai-app-boot:test --tests ViewServersPortImplementorComponentTest   # single test class
java -jar boot/build/libs/myai-app-1.0.0.jar
```

Multi-server config lives in `server/myai-app/boot/src/main/resources/application.yml` (packaged defaults) or an external `application.yml` next to the JAR, under `dashboard.servers[]` (`name`, `url`, optional `token`, optional `ssl-bundle`, optional `api: ollama|openai` — `openai` servers such as Strata are listed from `/v1/models`, with Strata's `/v1/telemetry` (engine state, slots, speed, RAM, per-GPU VRAM/util/temp/power) shown when it answers, and no pull/load/stop/delete; optional `container`: its Docker container, which the card can then start and stop via `ManageContainersPort` and the Docker API at `myai.docker-url` / `MYAI_DOCKER_URL`, and give a model (one of `containers.models` in `application.yml`), a context size and a role per GPU (`containers.gpus` cards, roles from `containers.gpu-roles`): and parallel requests (0 to 7 beside the first, 0 = one at a time, the default `STRATA_PARALLEL`): saved as `containers/<container>.family` / `.model` / `.context` / `.gpu-roles` / `.parallel` in `myai.data-dir`, read by Strata's entrypoint wrapper in Compose as `FAMILY` / `MODEL` / `CONTEXT` / `GPU_ROLES` / `PARALLEL` (= parallel + 1), applied by restarting the container; its log streams in the page's Logs section as server-sent events from `GET /dashboard/servers/{server}/container/logs`, resumed after a restart via `Last-Event-ID`). All servers are queried concurrently; a failed server gets its own error card instead of failing the whole page. Front-end polling (`GET /dashboard/servers`, fragment `dashboard :: servers`) self-paces so refreshes never overlap.

Architecture (packages `com.linkintersystems.myai.<layer>` under each module; dependencies point inward, inner modules are JDK-only):
- `adapter/in/web`: `DashboardController` serves `/` (full page) and `/dashboard/servers` (HTMX-style fragment refresh, `Cache-Control: no-store`); calls input ports only; `CrossSiteRequestGuard`; `*View`/`*Dto` types for templates and JSON.
- `application`: `ViewServersPortImplementor` queries all servers through `ModelServerPort` concurrently and turns failures/timeouts/malformed JSON into a per-server `error` string rather than throwing. GPU share is `size_vram / size` from Ollama's response, not real GPU utilization.
- `adapter/out/ollama`: `OllamaModelServerPortImplementor` / `OllamaModelManagementPortImplementor` (one `HttpClient` per server, built in `boot` with its SSL bundle if set); `adapter/out/ollama-library`: `OllamaComModelLibraryPortImplementor`.
- `boot`: `MyaiApplication`, explicit `@Configuration` wiring, and `DashboardProperties` — `@ConfigurationProperties("dashboard")` record, binding only; maps to domain `ServerCatalog`/`ServerDefinition`, which validate server URLs are HTTP(S), host-only, no query/fragment/userinfo. `ContainerProperties` / `RouterProperties` likewise.

- `GpuController` / `GpuPortImplementor` / `SysfsGpuMetricsPortImplementor` — the GPUs tab (`/gpus`, fragment `/gpus/metrics`, refreshed by `dashboard.js` via the body's `data-refresh-target`): load, VRAM, temperatures and power of every amdgpu card, read from sysfs (`myai.gpu-sysfs`, default `/sys/class/drm`; Docker's read-only `/sys` is the host's, so no mount is needed); domain `GpuHistory` samples each card's load and edge temperature every 5 s (`GpuHistorySampler` in `adapter/in/scheduler`), shown as 5-minute bar histograms beside them).

- `RouterConfigController` / `ManageRouterConfigPortImplementor` / `ServeRouterTablePortImplementor` / `JsonFileRouterConfigRepositoryPortImplementor` / domain `RouterConfig` — the model router's routing table (classifier model, instructions, default route, and per route a name, model, condition and optional server — a `dashboard.servers` name; the router sends that route there, with the server's token, else to its own Ollama). Edited at `/router` (master-detail page; model fields are dropdowns of the models installed on the route's server / the `router.classifier-server` entry of `dashboard.servers`, via `ListInstalledModelsPort`, and `PUT` rejects models that are not installed), served to the router (`server/router/`) at `GET /api/router-config` (404 until something is saved; each route with its server's `url`, and its `token` only for requests without `X-Real-IP`, i.e. not through nginx), changed with `PUT` / `DELETE`. Stored as `router-config.json` in `myai.data-dir` (`MYAI_DATA_DIR`, default `data`; `/data` volume `myai-app-data` in Compose). The router mode is set at `/router` (`GET`/`PUT /api/router-state`, `{mode: enabled|disabled|bypassed|model, bypassServer, bypassModel}`, stored as `router-state.json` next to it; `enabled` is shown as content-based). Model-based: the request's `model` picks the route instead of the classifier — model routes `{defaultRoute: {server, model}, routes: [{name, server, model}]}` (`GET`/`PUT /api/router-model-routes`, `ModelRoutes`, stored as `router-model-routes.json`, kept when the mode changes) are served as `{modelRouting: {defaultRoute, routes}}` with each server's `url` (and `token`); a request whose model equals a route's `name` goes to that route's server with the route's model, any other to the default route; an empty model (CLIENT) keeps the request's model, no server means the router's own Ollama, and `/v1/models` lists the route names. Disabled: `/api/router-config` serves only the default route, and the router skips classification when a config has a single route. Bypassed: it serves `{bypass: {server, url, token?, model?}}` (the `dashboard.servers` entry's URL), and the router forwards every request unchanged there, except that a set `bypassModel` replaces `model` in JSON bodies that have one; empty (shown as CLIENT, the default) keeps the client's model, including `/v1/models` and any other path, so clients see and choose that server's models.

The app can pull, load (into memory, in the background), stop (unload from memory) and delete models (`POST /dashboard/servers/{server}/pull`, `POST /dashboard/servers/{server}/load`, `POST /dashboard/servers/{server}/stop`, `DELETE /dashboard/servers/{server}/models`, all with `?model=`) but has no built-in auth — put it behind a trusted LAN or authenticated reverse proxy. Cross-site requests are blocked by `CrossSiteRequestGuard`: every non-GET request needs an `X-Requested-With` header (the app's own JS sends it; add it to any `curl` that changes something).

Local HTTPS certs for the SSL bundle live at `certs/ai-server.crt` (repo root).

## Server stack (`server/`, Docker Compose)

Not a Gradle module — Docker Compose plus the two Spring Boot builds above. See `server/README.md` for full operational steps (first start, GPU group IDs, split-GPU mode, migration notes) — note it predates the Open WebUI/SearXNG work below and is stale on topology. See [`server/docs/2026-10-06-nginx-openwebui-searxng.md`](server/docs/2026-10-06-nginx-openwebui-searxng.md) for a detailed account of nginx bug fixes, the Open WebUI and SearXNG-MCP containers, and the SearXNG migration from `/opt/searxng`.

```bash
cd server
# server/.env holds RENDER_GID/VIDEO_GID, routing model names, and ports — edit directly, no .env.example
./configure.sh                  # generates nginx/ssl/myai.{crt,key} from a DNS name, updates NGINX_SERVER_NAME in .env
docker compose up -d --build
docker compose ps
../scripts/check-gpus.sh        # sanity-check /dev/kfd, /dev/dri, and GPU visibility inside the ollama container
```

Services defined in `server/compose.yaml` (the only compose file; the former native-Ollama variant was removed):
- `ollama-gpu` and `ollama-cpu` — Ollama containers built from `server/ollama/` (both the ROCm image with the GPU devices); `ollama-gpu` uses all GPUs, `ollama-cpu` (the router's classifier) the CPU only, unless the dashboard sets other devices: its card for an Ollama server with a `container` saves `cpu` or GPU cards (`0,2`) as `containers/<container>.devices` in `myai.data-dir` (`ManageContainersPortImplementor`, `PUT .../container/settings?devices=`), which `server/ollama/entrypoint.sh` turns into `ROCR_VISIBLE_DEVICES` (`MYAI_DEVICES_FILE`, app data mounted read-only at `/myai`); applied by restarting the container. Container names `OLLAMA_GPU_CONTAINER` / `OLLAMA_CPU_CONTAINER` (default `myai-ollama-gpu-1` / `myai-ollama-cpu-1`).
- `router` — Spring Boot app in `server/router/` (package `com.linkintersystems.router`, port 8000, virtual threads; `RouterController`, `ConfigSource`, `ModelChooser`, `Upstream`), built from `server/router/Dockerfile`. Implements `POST /v1/messages` (Anthropic-compatible): unless model-based (see the router mode above), classifies the latest user message via a small local "System One" model (`ROUTER_MODEL`, queried against `ollama-cpu`'s `/v1/systemone`) into one of `fast` / `coding` / `reasoning` / `large_context`, rewrites `body["model"]` to that route's model, then streams the proxied response from `ollama-gpu`'s `/v1/messages`. Uses the default route when there's no usable routing text. The routing table (routes, models, conditions, classifier model) is fetched from the myai app (`MYAI_APP_URL` + `/api/router-config`) on every request, uncached; on 404 or any error it uses the built-in defaults (`router.defaults` in `application.yml`, `ROUTER_MODEL` / `MODEL_*` env vars). Also serves the OpenAI-compatible `GET /v1/models` / `POST /v1/chat/completions`. `GET /health` reports the config in effect and its source. Tests: `cd server/router && ./gradlew test`.
- `docker-proxy` — `wollomatic/socket-proxy` on the internal `docker-control` network (only it and `myai-app`), passing nothing but inspect/logs/start/stop/restart of the Strata and Ollama containers to the host's Docker socket, so the dashboard can start, stop and reconfigure them. Needs `DOCKER_GID` in `server/.env`.
- `nginx` — LAN-facing TLS terminator (`server/nginx/nginx.conf.template`, env-substituted via `NGINX_SERVER_NAME`) fronting Open WebUI (`/`), the myai app with the dashboard as its homepage (`/myai/`), the raw Ollama servers (`/ollama/` = `ollama-gpu`, `/ollama-router/` = `ollama-cpu`), an MCP endpoint (`/mcp`), and the router (`/router/`). TLS cert/key come from `server/nginx/ssl/`, generated by `configure.sh`.

`server/ansible/` — playbook (`site.yml`, roles `common`, `docker`, `myai`) that sets up a plain Ubuntu server: installs Docker, checks the repo out to `/ai/myai`, and installs `myai.service`, which starts `compose.yaml` at boot. See `server/ansible/README.md`.

The fallback routing model names (`MODEL_FAST`, `MODEL_CODING`, `MODEL_REASONING`, `MODEL_LARGE_CONTEXT`, `ROUTER_MODEL`) are overridable via `server/.env`.

## Coding-agent scripts (`coding-agents/`)

Every script under `coding-agents/` exists twice, with the same behaviour and options: a Linux (bash) version without extension and a Windows PowerShell version with the same name plus `.ps1` (e.g. `claude/sandbox/sbx-claude` + `sbx-claude.ps1`). When you add or change one, add or change the other in the same change. `sbx-claude COMMAND ...` only dispatches to the script `sbx-claude-COMMAND` next to it (`sbx-claude-run` starts Claude Code in the project's sandbox, `sbx-claude-login` runs `claude auth login` in it); add a command by adding such a script pair. `sbx-claude run` reads per-server settings from an optional ssh-config-style file shared by all agents, `~/.myai/host.conf` (`$MYAI_HOST_CONFIG_PATH`; keys `BaseUrl`, `Model`, `ApiToken`, `DiskSize`, `ServerCertPath`) (`DefaultHost`, then `Host` sections; chosen with `-H`), not JSON/YAML, because bash has no built-in parser for those; see `coding-agents/claude/sandbox/README.md`. They name a project's sandbox `claude-<lowercased dir>-<first 8 hex of SHA-256 of the lowercased path>`. `server/ansible` always uses the Linux version. Agent-specific files live in `~/.myai/<agent>/`: the MCP file `mcp.json` (format differs per agent, so it is not a `host.conf` key; a missing default MCP file just means no MCP servers); `~/.myai/server.pem` and `~/.myai/specs/` are shared. `run` also copies the user's own agent instructions, agents and rules into the workspace (`.sandbox/config/<agent>/`): Claude's `~/.claude/CLAUDE.md` (appended to the system prompt) and `~/.claude/agents/` (as local plugin `user`) and `~/.claude/rules/` (as `.claude/rules` of a `--add-dir` directory, with `CLAUDE_CODE_ADDITIONAL_DIRECTORIES_CLAUDE_MD=1`), OpenCode's `~/.config/opencode/AGENTS.md`, `agents/` and `rules/` (as `OPENCODE_CONFIG_DIR`; the rules via `instructions` in `opencode.json`).

`opencode/sandbox/sbx-opencode` (+ `.ps1`) is the same tool for OpenCode, with the same commands and options: `sbx-opencode run` (sandbox `opencode-<dir>-<hash>`) and `sbx-opencode login` (`opencode auth login`). Differences from Claude: the MCP file is in OpenCode's format (`{"mcp": {...}}`, default `~/.myai/opencode/mcp.json`, `$MYAI_OPENCODE_MCP_CONFIG_PATH`); on a myai server `run` writes it plus an OpenAI-compatible provider `myai` (`BaseUrl/v1`, key from `API_TOKEN`) to `.sandbox/config/opencode.json` (`OPENCODE_CONFIG`) and starts `--model myai/<model>`; natively a `Model` without `/` becomes `anthropic/<model>`; `--debug-log` means `--log-level DEBUG`.

When the user asks for a feature or change to the agent scripts, implement it for every coding agent under `coding-agents/` (currently Claude and OpenCode) and for both platforms (bash and PowerShell). Before implementing, check that it can be applied to all agents on all platforms; if it cannot, stop and ask the user what to do.

Apply the single responsibility principle to scripts: one command per script file. A tool with several commands is a thin main script that only dispatches `tool COMMAND ...` to the script `tool-COMMAND`, resolved relative to the main script (following symlinks in bash, `$PSScriptRoot` in PowerShell), so adding a script adds a command. Don't grow one script with a `case`/`switch` over commands, and keep each command script runnable on its own.

Scripts use built-in commands wherever possible, so they need nothing installed first beyond the tool they drive (e.g. `sbx`). In bash use builtins, parameter expansion and `[[ =~ ]]` instead of `sed`, `awk`, `grep`, `cut`, `sort`, `realpath`, `jq` etc.; only coreutils commands without a bash equivalent (`sha256sum`, `mkdir`, `cp`, `readlink -f`) are acceptable. In PowerShell use cmdlets and .NET (e.g. `ConvertFrom-Json`, `[System.Security.Cryptography.SHA256]`) instead of external programs.

## Other tools

- `tools/idea/formatter/` — Dockerized IntelliJ IDEA command-line formatter for batch-formatting the repo using `.idea/codeStyles/Project.xml`; see `tools/idea/formatter/README.md` for build/run invocations and flag details.
- `scripts/check-gpus.sh` — run from repo root against a running `server` Compose stack to verify GPU device nodes and container GPU visibility.

## Agent skills

### Issue tracker

Issues and specs live as local markdown files under `.scratch/<feature-slug>/`. See `docs/agents/issue-tracker.md`.

### Triage labels

Default five-role vocabulary (`needs-triage`, `needs-info`, `ready-for-agent`, `ready-for-human`, `wontfix`), recorded as a `Status:` line in each issue file. See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: one `GLOSSARY.md` and `docs/adr/` at the repo root. See `docs/agents/domain.md`.

---

# MYAI Server – Compact Summary

## Current Hardware

Self-built **4U myai rack server** for local LLM inference, Java/software development and coding agents.

| Component | Model |
|---|---|
| Case | SilverStone RM4A 4U |
| GPUs | **2 × ASUS Turbo Radeon AI PRO R9700 32 GB** |
| Aggregate VRAM | **64 GB** |
| CPU | AMD Ryzen 9 9900X |
| Motherboard | ASUS ProArt X870E-CREATOR WIFI |
| RAM | 64 GB DDR5-6000 CL30 |
| SSD | Lexar NM790 4 TB |
| PSU | Corsair HX1200i 1200 W ATX 3.1 |
| CPU cooler | Noctua NH-U9S |
| Front fans | 3× Noctua NF-P12 redux-1700 PWM |
| Rear fans | 2× Noctua NF-A8 PWM |
| OS | Ubuntu 26.04.1 LTS |

With both GPUs installed, the main PCIe slots run at **PCIe 5.0 x8/x8**.  
**M.2_2 should preferably remain unused** because of PCIe resource sharing.

## GPU Configuration

The server now uses **two identical R9700 32 GB cards**.

Per GPU:

- RDNA 4
- 32 GB GDDR6
- ~640 GB/s memory bandwidth
- 64 CUs / 4096 stream processors
- true 2-slot blower design
- ~300 W
- ~266.7 × 111 × 40 mm

Advantages of the current dual-R9700 setup:

- symmetric performance
- identical architecture
- identical VRAM capacity
- simpler ROCm configuration
- easier llama.cpp/Ollama multi-GPU tuning
- predictable layer/tensor splitting
- good support for parallel agent workloads

The **64 GB VRAM is distributed**, not one unified 64-GB memory pool.

## Main Software / Workloads

- Ollama
- llama.cpp
- ROCm
- Claude Code using local Ollama
- Docker / NGINX / SSH
- Java development
- coding agents, skills and subagents
- large Java repositories
- potentially vLLM / SGLang

Primary objective: **high-quality agentic coding**, especially repository-scale Java work, debugging, tool use and multi-file changes.

## Important Ollama Observation

Previously, with one R9700:

```text
devstral:24b-small-2505-q8_0
69 GB
54%/46% CPU/GPU
131072 context
```

That local Devstral Q8 model is therefore about **69 GB**.

With the current **2 × R9700 = 64 GB VRAM**, much more of the model can reside on GPU, but a 69-GB model still does not necessarily fit fully because VRAM is also needed for:

- runtime/compute buffers
- KV cache
- context
- backend overhead

A smaller quantization may fit much more comfortably across both GPUs.

## Interesting Models

| Model | Current Relevance |
|---|---|
| Qwen3-Coder 30B-A3B | Strong coding model; fits one R9700 |
| Qwen3-Coder-Next 80B-A3B | Interesting dual-GPU candidate |
| Qwen3.6 35B-A3B | Fast MoE coding/all-round option |
| Qwen3.8 27B | Strong dense single-GPU option |
| Qwen2.5-Coder 32B | Established coding model |
| Devstral 24B | Strong repo exploration / multi-file candidate |
| Devstral 24B Q8 | Local model ~69 GB |
| DeepSeek-Coder-V2 Lite 16B | Fast subagent model |
| Codestral 22B | Compact coding model |
| Phi-4 Reasoning 14B | Debugging/reasoning candidate |
| Llama 3.3 70B | Practical in Q4/Q5 across both GPUs |
| DeepSeek-R1 Distill 70B | Interesting reasoning/debugging option |
| GPT-OSS 20B | Tool/reasoning candidate |
| GPT-OSS 120B | May require suitable quantization/offload |
| DeepSeek-Coder-V2 236B | Too large without heavy CPU offload |
| Qwen3-Coder 480B | Far too large |

The **27–35B class** is especially attractive because many models fit on one R9700, leaving the second GPU free for another model or subagent.

## Dual-GPU Usage

Two main operating modes are attractive.

### 1. Large model across both GPUs

```text
GPU 1 + GPU 2
32 GB + 32 GB
= 64 GB aggregate VRAM
```

Useful for:

- 70B Q4/Q5 models
- larger coding models
- large contexts
- difficult reasoning tasks

### 2. One model per GPU

Example:

```text
GPU 1 → main coding agent
GPU 2 → subagent / secondary model
```

This may provide better real-world productivity for agentic coding than splitting every workload across both GPUs.

## 70B-Class Models

Quantized 70B models are now realistic.

Examples:

- Llama 3.3 70B
- DeepSeek-R1 Distill 70B
- other dense 70B models in Q4/Q5

Practical limits depend on:

- quantization
- GGUF size
- KV-cache format
- context length
- Ollama / llama.cpp version
- ROCm backend behavior
- runtime buffers

Previous rough estimates for Llama 3.3 70B Q4/Q5 were around **11–13 tok/s**, but local benchmarking is required.

## Claude Code / Ollama Issue

A Claude Code subagent previously failed with:

```text
model_not_found
model sent to the API: claude-opus-5-5
```

Likely cause: the subagent explicitly requests an Anthropic model instead of inheriting the local Ollama model.

Check for:

```yaml
model: opus
```

and consider:

```yaml
model: inherit
```

Useful search:

```bash
grep -RniE 'model:|opus|sonnet|haiku' .claude ~/.claude 2>/dev/null
```

## Power and Thermals

The GPUs alone can consume approximately:

```text
2 × 300 W = ~600 W
```

The **Corsair HX1200i 1200 W** provides substantial headroom for the complete system.

Cooling layout:

- front: 3× 120 mm intake
- GPUs: 2× blower coolers
- rear: 2× 80 mm exhaust

The blower cards are well suited to the RM4A because they exhaust heat toward the rear.

Monitor under sustained inference:

- GPU temperature
- hotspot temperature
- GPU power
- blower RPM
- chassis exhaust temperature

## Current Position

The final GPU choice is now:

**2 × ASUS Turbo Radeon AI PRO R9700 32 GB = 64 GB aggregate VRAM**

Compared with the previously considered R9700 + W7800 48 GB setup, the current configuration sacrifices some maximum VRAM but gains:

- full RDNA 4 symmetry
- simpler ROCm behavior
- balanced performance
- easier multi-GPU tuning
- simpler layer splitting
- strong parallel-agent capability

## Main Next Steps

1. Benchmark Ollama with both GPUs.
2. Inspect per-GPU VRAM and layer distribution.
3. Test llama.cpp tensor splitting.
4. Benchmark Qwen3-Coder / Qwen3-Coder-Next.
5. Retest the ~69-GB Devstral Q8 model.
6. Compare Devstral Q8 with smaller quantizations.
7. Benchmark 70B Q4/Q5 models.
8. Compare one-large-model vs one-agent-per-GPU workflows.
9. Measure sustained thermals and power.

## Main Goal

Build a **fast local AI coding environment** for repository-scale Java development, debugging, tool use, subagents and autonomous multi-file work.

The current dual-R9700 system provides a strong balance of:

- **64 GB aggregate VRAM**
- high RDNA 4 performance
- symmetric dual-GPU operation
- strong single-GPU capability
- support for large quantized models
- parallel coding-agent workloads
