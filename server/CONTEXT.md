# Context: server stack, state of 2026-10-13

> Historical. Since the myai refactoring (`.scratch/myai-app-refactoring/`) `compose.yaml` runs the
> myai app, which runs the LLM services itself; `ollama-gpu`, `ollama-cpu`, `router`, `strata` and
> `myai-app` below no longer exist. Before that (2026-11-11) the native-Ollama stack was removed.

Condensed hand-over of the session that produced the two compose files. Read this
first, then `README.md` for the operational steps.

## Where things stand

There are two alternative stacks, both with project name `myai`, so starting one
replaces the other (use `--remove-orphans` when switching):

| File | Ollama runs | Other services reach it as |
|---|---|---|
| `compose.native-ollama.yaml` | on the host (systemd `ollama.service` :11434, `ollama-cpu.service` :11435) | `host.docker.internal` |
| `compose.dockerized-ollama.yaml` | as containers `ollama-gpu` and `ollama-cpu`, built from `ollama/` | service name, port 11434 |

Everything else is identical in both: `nginx` (the only LAN entry point, 80/443),
`open-webui`, `myai-app`, `router`, `searxng`, `searxng-valkey`, `searxng-mcp`. All sit
on the compose bridge network and find each other by service name; nothing uses host
networking any more. The old `compose.yaml` and `compose.testdrive.yaml` are gone.

Shared files:

- `nginx/nginx.conf.template`: one template for both stacks. The `/ollama/` and
  `/ollama-router/` targets come from `NGINX_OLLAMA_URL` / `NGINX_OLLAMA_ROUTER_URL`,
  which each compose file sets.
- `myai-app/application.yml`: one dashboard config for both stacks. The two server
  URLs come from `OLLAMA_MAIN_URL` / `OLLAMA_ROUTER_URL`, set by each compose file.

Git: branch `router-config-app`. Committed up to `6f0d882 Dockerized ollama.`
Uncommitted when this was written: the benchmark section in `README.md` and this file.

## Router configuration in the myai app (added later the same day)

The routing table is now edited in the myai app (`/myai/router`), saved to
`/data/router-config.json` (volume `myai-app-data`), and fetched by `router.py` from
`GET /api/router-config` on every request without caching. With nothing saved, or on
any error, the router uses its built-in defaults. Covered by tests on both sides and
checked with the real app and router running together locally. The page is a
master-detail layout (chosen from four prototypes kept on branch
`prototype/router-ui-variants`), and models are picked from those installed on the
Ollama servers. See "Router configuration" in `README.md`.

## Changes made on the server itself (not in the repo)

These were done by hand for the native stack and are still in place:

- `/etc/systemd/system/ollama.service.d/override.conf`: `OLLAMA_HOST` changed from
  `127.0.0.1:11434` to `0.0.0.0:11434`.
- `/etc/systemd/system/ollama-cpu.service.d/listen.conf`: new,
  `OLLAMA_HOST=0.0.0.0:11435`.
- ufw: `allow from 172.16.0.0/12 to any port 11434:11435 proto tcp` (Docker's default
  bridge range; the LAN stays blocked from Ollama directly).
- The nginx installed on the host had to give up ports 80/443 for the compose nginx.

## Lessons from this session

- **502 with the nginx container stuck in `Created`**: something on the host already
  holds 80/443. `docker compose logs nginx` printing nothing is the tell.
- **Dashboard "Unavailable / Connection failed or timed out"**: containers cannot reach
  the host's Ollama. Check the listen address (`ss -ltnp`), then ufw.
- **systemd drop-ins are read alphabetically**: an existing `override.conf` wins over a
  `listen.conf` that sets the same variable.
- **Host `ollama` CLI talks to `127.0.0.1:11434`**: with the dockerized stack that is
  not the container (no port published). Use `docker exec ollama-gpu ollama ...`.
- **Pulling images in the Claude sandbox** needs approval for three hosts:
  `registry-1.docker.io`, `auth.docker.io`, `production.cloudfront.docker.com`.

## Benchmark result

Docker and native Ollama are equally fast: 68.15 vs 68.03 tok/s on average with
`qwen3-coder-next-128k` (three Docker runs, two native). Same weights and parameters on
both sides. The container was on Ollama 0.34.3 for two runs and 0.35.0 (now pinned in
`.env`) for the third; native is 0.35.0. Details and the commands are in `README.md`.
Choose between the stacks on convenience, not speed.

## Open points

- **Certificate**: the compose nginx serves `nginx/ssl/myai.{crt,key}` from
  `configure.sh`. The wish was to use the same certificate as the host's nginx; its
  paths were never looked up (`sudo nginx -T | grep ssl_certificate`).
- **Ollama exposed without auth**: `/ollama/` and `/ollama-router/` are open to the LAN
  through nginx in both stacks.
- **No host port for the router or Ollama** in either stack. Host tools that used
  `127.0.0.1:8082` (router) or, in the dockerized stack, `127.0.0.1:11434` have to go
  through nginx.
- **Dockerized stack, first start**: pulls every model in `ollama/models-gpu.txt` /
  `models-cpu.txt` that is missing from `/ai/models/ollama-gpu` / `ollama-cpu`.
- **Stale leftovers**: `ollama/README.md` and `../scripts/check-gpus.sh` describe a
  service named `ollama`; `.env` still has `ROUTER_PORT`, which nothing reads.
- **Not verified from the sandbox**: neither stack was started there. Only
  `docker compose config` and `nginx -t` were run; everything live was checked by
  hand on the server.
