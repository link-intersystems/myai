# 13 Deployment cut over

Status: needs-triage
Blocked by: 06, 07, 08, 10, 11, 12

Spec: [../spec.md](../spec.md)

## What

Switch over in one go: new `server/compose.yaml` (app, private network, socket proxy with widened allow-list, nginx, Open WebUI, SearXNG), nginx and Open WebUI pointed at the router endpoint, `/ollama/` paths removed, Ansible role updated. Re-create LLM services and routing by hand (no import).

## Acceptance criteria

- [ ] After `docker compose up -d` on a clean host, LLM services are created in the UI and Claude Code and Open WebUI work through the router.
