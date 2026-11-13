# 13 Deployment cut over

Status: needs-triage
Blocked by: 06, 07, 08, 10, 11, 12

Spec: [../spec.md](../spec.md)

## What

Switch over in one go: new `server/compose.yaml` (app, private network, socket proxy with widened allow-list, nginx, Open WebUI, SearXNG), nginx and Open WebUI pointed at the router endpoint, `/ollama/` paths removed, Ansible role updated. Re-create LLM services and routing by hand (no import).

## Acceptance criteria

- [ ] After `docker compose up -d` on a clean host, LLM services are created in the UI and Claude Code and Open WebUI work through the router.

## Comments

- Prepared side by side (not switched): `server/app/Dockerfile` (+ `.dockerignore`), `server/compose.next.yaml`, `server/nginx/nginx.conf.next.template`; Ansible: plugin directory `/ai/myai-plugins` in `myai_data_dirs`, `myai_compose_file` documented. The old `compose.yaml` and nginx template are untouched; issue 14 renames the new ones over them.
- Checked here: `docker compose -f compose.next.yaml config` is valid; the JAR built by the Dockerfile's Gradle tasks starts with the container's settings, seeds and loads all six bundled plugins, generates `/myai/...` links and redirects behind `X-Forwarded-Prefix`, and the router answers. Not checked: building the image and running the stack (no image pulls in the sandbox), the socket proxy allow-list against docker-java, nginx syntax.
- Routes: `/` Open WebUI (now through the myai router, OpenAI API), `/myai/` the app (dashboard, services, routing), `/router/` the router endpoint, `/mcp` SearXNG MCP. Gone: `/ollama/`, `/ollama-router/`, `/strata/` (LLM services are reachable only through the router).

### Cut-over runbook (on the myai server)

1. `cd /ai/myai/server && docker compose down` (frees the GPUs and the container names).
2. `docker compose -f compose.next.yaml up -d --build`; `docker compose -f compose.next.yaml logs myai` should show six "Loaded plugin" lines.
3. `https://<host>/myai/services`: add the LLM services by hand (no import), e.g. "Ollama GPU" (Ollama (Vulkan) or (ROCm), both R9700s, models host path `/ai/models/ollama-gpu`), "Ollama CPU" (Ollama (ROCm), CPU only, `/ai/models/ollama-cpu`), "Strata" (both GPUs, roles, model, context; the API key is generated). Start them; check their logs and panels.
4. `https://<host>/myai/routing`: configure and activate a strategy (payload-based: router model service "Ollama CPU", model `tev1:4b`, a service per route; or model-based, or passthrough).
5. Clients keep `https://<host>/router`; check Claude Code and Open WebUI.
6. Make it the boot stack: `ansible-playbook ... -e myai_compose_file=compose.next.yaml` (or issue 14 renames the file).

Rollback: stop the LLM service containers the app created (`docker rm -f $(docker ps -aq --filter label=com.linkintersystems.myai.managed=true)`), then `docker compose -f compose.next.yaml down && docker compose up -d`; the old stack and its data are untouched.
