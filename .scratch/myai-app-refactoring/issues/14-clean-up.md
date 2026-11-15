# 14 Clean up

Status: needs-triage
Blocked by: 13

Spec: [../spec.md](../spec.md)

## What

Remove the old app (`server/myai-app/`), `server/router`, `server/ollama`, the Strata entrypoint wrapper, `update-ollama-render-env.sh`, `dashboard.servers` / `containers.*` configuration; update `CLAUDE.md`, `server/README.md`, module READMEs.

## Acceptance criteria

- [x] No reference to removed components remains in the repo docs (except history: ADRs, `.scratch/`, `server/CONTEXT.md`, `server/docs/2026-10-06-…`, each marked as such).

## Comments

- Removed: `server/myai-app/`, `server/router/`, `server/ollama/` (custom image, entrypoint, `models-*.txt`), `server/update-ollama-render-env.sh`; the Strata entrypoint wrapper and the `dashboard.servers` / `containers.*` configuration went with the old `compose.yaml` and `server/myai-app/`.
- `compose.next.yaml` → `compose.yaml`, `nginx.conf.next.template` → `nginx.conf.template` (runbook in issue 13 updated: pull, then `docker compose up -d --build --remove-orphans`).
- Updated: `CLAUDE.md` (layout, app conventions, stack), `server/README.md` (rewritten for the new stack; the Docker-vs-native benchmark kept), `server/ansible/README.md`, `server/CONTEXT.md` (marked historical), `scripts/check-gpus.sh` (checks the LLM service containers), `server/myai` (examples).
- Left as they are (user's): `server/.benchmark/benchmark.sh` still runs `myai exec ollama-gpu ollama …`, which no longer exists; `server/.env` still has the old keys (`OLLAMA_*`, `STRATA_*`, `MODEL_*`, `ROUTER_MODEL`), now unused; `server/dashboard/` (untracked).
