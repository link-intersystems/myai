# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

Record conventions, preferences and other durable guidance in this file (version-controlled), not in Claude's per-user memory under `~/.claude/projects/`.

Keep answers shorter. If a step by step guide is the answer, provide one step at a time and do not list all steps at once.

## Repository Layout

Everything lives under **`server/`**: `server/compose.yaml` (the stack: the myai app, which serves HTTPS itself, and a Docker socket proxy; Open WebUI, SearXNG and the SearXNG MCP server are myai services, `plugins/open-webui`, `plugins/searxng`, `plugins/searxng-mcp` with its image from `server/mcp`; `plugins/generic` runs any image configured on the service page) and **`server/app/`**, the myai app: one Spring Boot app that runs the services (Ollama, Strata, … as Docker containers it creates), routes inference requests to them (`/router/`), and shows the dashboard. Domain vocabulary: `GLOSSARY.md`; decisions: `docs/adr/`; the refactoring that produced it: `.scratch/myai-app-refactoring/`.

## myai app (`server/app/`)

Spring Boot 3.5, Java 25 toolchain, Gradle Kotlin DSL; run Gradle from `server/app/`. Hexagonal, one Gradle project per directory (`myai-<path joined with ->`, conventions in `build-logic/`): `domain/`, `port/in/`, `port/out/` (in-memory `*PortMock`s in its test-jar), `application/`, `adapter/in/{web,scheduler}`, `adapter/out/{docker,file,http,json,plugin-loader,registry,sysfs,thymeleaf,translation}`, `boot/`, `plugin-api/`, `plugins/*`, `testing/http-stub` (test support). Each module's `README.md` says what it does; `server/app/README.md` lists the configuration properties and pages.

```bash
./gradlew build                     # compile and test everything
./gradlew :myai-boot:bootRun        # http://localhost:8080, bundled plugins from boot/build/bundled-plugins, data in boot/build/run
```

Conventions that the code does not show:
- Place related things next to each other: in a UI, a control or message sits right beside the field or item it acts on (e.g. "Browse versions" beside the image field, not below the form); in code, put what changes together in the same module or class.
- Users read **service**, **device**, **profile** (and service type, managed/external service): no "LLM" prefix in the UI, messages and docs (`GLOSSARY.md`). The code keeps `LlmService…`, `LlmDevice…`, `LlmProfile…` (also plugin API, packages, stored file names such as `llm-services.json`), to keep them apart from Spring profiles, Docker/Compose services and `ServiceLoader`.
- Every new feature can be enabled and disabled (by an admin, on the page that configures it), unless the user says otherwise; choose a sensible default state and say which.
- Plugins decide, the core acts (ADR 0002): a service type returns a `ContainerSpec`, a routing strategy a `RoutingDecision`; only the core talks to Docker, forwards, streams and holds credentials. Plugins depend only on `plugin-api` (JDK only, versioned by `myaiPluginApiVersion` in `gradle.properties` = `MyaiPlugin.API_VERSION`).
- Every service type, routing strategy type and agent support is a plugin JAR in `plugins/` (built by `myai.plugin-conventions`, its dependencies inside the JAR), implementing exactly one of `LlmServicePlugin`, `RoutingPlugin`, `AgentPlugin`; a new bundled plugin is added to `bundledPlugins` in `boot/build.gradle.kts`. Shared code of routing plugins goes into `plugins/routing-support`, of agent plugins into `plugins/agent-support` (libraries, not plugins).
- Plugin pages are Thymeleaf templates in the plugin JAR rendered by the core (ADR 0003), outside a web context: template variables must be public types, and action forms post to the relative URL `|${serviceId}/actions/<action>|`.
- Secrets reach plugin pages only as `Secret.REDACTED`; containers and `BearerAuthenticated` get them revealed.
- POJO means only the official JRE API (`java.*`, `javax.*`), also in tests: no `com.sun.*`/`sun.*` (stub HTTP servers in tests: `testing/http-stub`, on `java.net.ServerSocket`, not `com.sun.net.httpserver`).
- Tests per `.sandbox/config/claude/TESTING.md`; boot semi-integration tests start the app with `RunningMyai`, which replaces Docker, HTTP to services and forwarding with the port mocks.
- Users (`domain/user`): every page needs a login (`AuthenticationFilter`, session cookie, or the "remember me" cookie whose token hash is stored like API tokens), `/users` only for admins; `/router/**` needs a user's API token (`ApiTokenFilter`, Bearer or `x-api-key`; only its SHA-256 is stored) unless an admin allows anonymous router access on `/users`. On first start the app creates `admin` with a random password in `<data>/secrets/initial-admin-password` (`docker exec myai get-pass`), deleted once the admin changes it. Registration is off until an admin opens it (manual or automatic approval); admins can set any user's password on `/users`. Boot tests log in as admin through `RunningMyai`. Non-GET requests from other sites are rejected (`CrossSiteRequestGuard`).

## Server stack (`server/`)

`server/compose.yaml` plus `server/.env` (edited directly: `RENDER_GID`, `VIDEO_GID`, `DOCKER_GID`, secrets, ports; no `.env.example`). `docker compose up -d --build` in `server/`; `./configure.sh` generates the TLS cert in `server/tls/`. The app publishes HTTPS on 443 (`myai.tls.*`, that certificate) and redirects 80 there (`myai.tls.redirect.*`); its plain HTTP port 8080 is only for the services on `myai-llm` (router URL `http://myai:8080/router`). Paths: `/` the app (`/myai/…` redirects there; service web UIs only below `/services/<id>/web/direct/`), `/router/` the app's router. The services are not in Compose: the app creates them on the network `myai-llm` through `docker-proxy`, whose allow-list must cover the Docker API calls listed in `server/app/adapter/out/docker/README.md`. `server/ansible/` sets up a plain Ubuntu server and installs `myai.service`, which starts `compose.yaml` at boot (`server/ansible/README.md`). `server/README.md`, `server/CONTEXT.md` and `server/docs/` partly describe the stack before the myai app took over the services.

## Coding-agent scripts (`coding-agents/`)

Every script under `coding-agents/` exists twice, with the same behaviour and options: a Linux (bash) version without extension and a Windows PowerShell version with the same name plus `.ps1` (e.g. `claude/sandbox/sbx-claude` + `sbx-claude.ps1`). When you add or change one, add or change the other in the same change. `sbx-claude COMMAND ...` only dispatches to the script `sbx-claude-COMMAND` next to it (`sbx-claude-run` starts Claude Code in the project's sandbox, `sbx-claude-login` runs `claude auth login` in it); add a command by adding such a script pair. `sbx-claude run` reads per-server settings from an optional ssh-config-style file shared by all agents, `~/.myai/host.conf` (`$MYAI_HOST_CONFIG_PATH`; keys `BaseUrl`, `Model`, `ApiToken`, `DiskSize`, `ServerCertPath`) (`DefaultHost`, then `Host` sections; chosen with `-H`), not JSON/YAML, because bash has no built-in parser for those; see `coding-agents/claude/sandbox/README.md`. They name a project's sandbox `claude-<lowercased dir>-<first 8 hex of SHA-256 of the lowercased path>`. `server/ansible` always uses the Linux version. Agent-specific files live in `~/.myai/<agent>/`: the MCP file `mcp.json` (format differs per agent, so it is not a `host.conf` key; a missing default MCP file just means no MCP servers); `~/.myai/server.pem` and `~/.myai/specs/` are shared. `run` also copies the user's own agent instructions, agents and rules into the workspace (`.sandbox/config/<agent>/`): Claude's `~/.claude/CLAUDE.md` (appended to the system prompt) and `~/.claude/agents/` (as local plugin `user`) and `~/.claude/rules/` (as `.claude/rules` of a `--add-dir` directory, with `CLAUDE_CODE_ADDITIONAL_DIRECTORIES_CLAUDE_MD=1`), OpenCode's `~/.config/opencode/AGENTS.md`, `agents/` and `rules/` (as `OPENCODE_CONFIG_DIR`; the rules via `instructions` in `opencode.json`).

`opencode/sandbox/sbx-opencode` (+ `.ps1`) is the same tool for OpenCode, with the same commands and options: `sbx-opencode run` (sandbox `opencode-<dir>-<hash>`) and `sbx-opencode login` (`opencode auth login`). Differences from Claude: the MCP file is in OpenCode's format (`{"mcp": {...}}`, default `~/.myai/opencode/mcp.json`, `$MYAI_OPENCODE_MCP_CONFIG_PATH`); on a myai server `run` writes it plus an OpenAI-compatible provider `myai` (`BaseUrl/v1`, key from `API_TOKEN`) to `.sandbox/config/opencode.json` (`OPENCODE_CONFIG`) and starts `--model myai/<model>`; natively a `Model` without `/` becomes `anthropic/<model>`; `--debug-log` means `--log-level DEBUG`.

When the user asks for a feature or change to the agent scripts, implement it for every coding agent under `coding-agents/` (currently Claude and OpenCode) and for both platforms (bash and PowerShell). Before implementing, check that it can be applied to all agents on all platforms; if it cannot, stop and ask the user what to do.

Apply the single responsibility principle to scripts: one command per script file. A tool with several commands is a thin main script that only dispatches `tool COMMAND ...` to the script `tool-COMMAND`, resolved relative to the main script (following symlinks in bash, `$PSScriptRoot` in PowerShell), so adding a script adds a command. Don't grow one script with a `case`/`switch` over commands, and keep each command script runnable on its own.

Scripts use built-in commands wherever possible, so they need nothing installed first beyond the tool they drive (e.g. `sbx`). In bash use builtins, parameter expansion and `[[ =~ ]]` instead of `sed`, `awk`, `grep`, `cut`, `sort`, `realpath`, `jq` etc.; only coreutils commands without a bash equivalent (`sha256sum`, `mkdir`, `cp`, `readlink -f`) are acceptable. In PowerShell use cmdlets and .NET (e.g. `ConvertFrom-Json`, `[System.Security.Cryptography.SHA256]`) instead of external programs.

## Other tools

- `tools/idea/formatter/` — Dockerized IntelliJ IDEA command-line formatter for batch-formatting the repo using `.idea/codeStyles/Project.xml`; see `tools/idea/formatter/README.md` for build/run invocations and flag details.
- `scripts/release.sh` — releases `myaiVersion` (Maven style, `<major>.<minor>.<service>-SNAPSHOT` between releases, `server/app/gradle.properties`): commits it without `-SNAPSHOT`, tags that commit `v<version>`, commits the next service version with `-SNAPSHOT`, then asks whether to push branch and tag (`-f` pushes without asking, `-n` dry run, `-y` no question before committing, `-r` remote); the tag builds and pushes the image.
- `scripts/check-gpus.sh` — run on the myai server to list the host's GPU device nodes, each GPU's VRAM use and load by PCI address (the kernel's view, to compare with the devices page), and the device nodes Docker passed into each running service container.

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
