# myai refactoring: result

All 14 issues are done in the working tree. Nothing is committed yet, and all 203 tests in `server/app/` pass.

## What exists now

- **One app instead of a stack.** `server/app/` is a hexagonal Spring Boot app with one Gradle module per layer and adapter. It replaced `server/myai-app/` and `server/router/`.
- **Plugins.** Six bundled plugin JARs are copied into a plugin directory on the app's first start:
  - **Service types:** Ollama (ROCm, Vulkan), Strata, and external OpenAI-compatible services.
  - **Routing strategies:** passthrough, model-based and payload-based.
- **LLM services.** You add them in the UI and assign GPUs or the CPU to each. The app runs each one as a Docker container it creates and owns. You can start, stop and restart them; it warns about device conflicts, shows when a restart is needed, and streams the logs. Secrets are stored separately and never rendered on a page.
- **Router.** It serves `/router` for Anthropic and OpenAI clients. Exactly one routing strategy is active at a time. The router translates between the two APIs, including streaming and tool calls, whenever a service speaks only one of them.
- **Dashboard.** It shows every service with its plugin's live panel, and every GPU and the CPU with load, VRAM, temperature, power and a 5-minute history.
- **Deployment.** `server/compose.yaml` runs the app, Open WebUI, SearXNG, nginx and a socket proxy. The LLM services are no longer Compose services.
- **Docs.** `GLOSSARY.md`, `docs/adr/0001`–`0004`, `CLAUDE.md`, `server/README.md`, and a cut-over runbook in `issues/13-deployment-cut-over.md`.

## Removed

- `server/myai-app/`
- `server/router/`
- `server/ollama/`
- `server/update-ollama-render-env.sh`
- The old Compose services and nginx paths: `/ollama/`, `/ollama-router/`, `/strata/`

## Not yet verified on the real server

The sandbox could neither pull images nor reach the hardware, so these still need checking:

- **Stack:** the Docker image builds and the stack runs, and the socket-proxy allow-list lets the app's Docker calls through.
- **GPUs:** ROCm sees only the GPUs whose render nodes are passed in, and Strata numbers the GPUs in slot order.
- **Strata:** it serves the chosen model after a restart.
- **Router model:** payload-based routing gets real answers from `tev1:4b` via `/v1/systemone`.
- **API translation:** Claude Code works through the router against Strata.
- **Dashboard:** the values read from sysfs match the real hardware.

## Left for you

- `server/.benchmark/benchmark.sh` still uses `ollama-gpu`, which no longer exists.
- `server/.env` still has the old `OLLAMA_*`, `STRATA_*`, `MODEL_*` and `ROUTER_MODEL` keys, which nothing uses now.
