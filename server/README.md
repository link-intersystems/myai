# Local AI Docker Compose

Docker Compose stack for the dual AMD Radeon AI PRO R9700 server. Ollama itself is
**not** part of the stack: it runs natively on the Docker host, and the containers here
provide everything around it.

## Architecture

On the host (systemd):

- `ollama.service`: main Ollama with both GPUs, port `11434`
- `ollama-cpu.service`: CPU-only Ollama for the router's classifier model, port `11435`

In `compose.native-ollama.yaml` (project name `myai`):

- `nginx`: LAN-facing TLS reverse proxy on ports 80/443, the only way in
- `open-webui`: chat UI
- `myai-app`: the myai app, with the loaded-models dashboard as its homepage
- `router`: model router, Anthropic-compatible (`POST /v1/messages`) and
  OpenAI-compatible (`GET /v1/models`, `POST /v1/chat/completions`), plus `GET /health`.
  OpenAI clients such as IntelliJ use base URL `https://<NGINX_SERVER_NAME>/router/v1`
  and model `auto`; every request is routed regardless of the model requested.
- `searxng`, `searxng-valkey`: web search
- `searxng-mcp`: web-search MCP tool for coding agents

Routes served by nginx at `https://<NGINX_SERVER_NAME>`:

| Path | Target |
|---|---|
| `/` | Open WebUI |
| `/myai/` | myai app |
| `/router/` | router |
| `/mcp` | SearXNG MCP tool |
| `/ollama/` | host Ollama (GPU), unauthenticated |
| `/ollama-router/` | host Ollama (CPU), unauthenticated |

Only nginx publishes ports to the LAN. SearXNG is additionally published on
`127.0.0.1:8081`; every other service is reachable through nginx only.

## Host prerequisites

The containers reach the host's Ollama servers as `host.docker.internal`, so both must
accept connections from the Docker networks.

1. Let both servers listen on all interfaces by setting `OLLAMA_HOST` in their systemd
   units (`sudo systemctl edit ollama` / `ollama-cpu`):

   ```ini
   [Service]
   Environment="OLLAMA_HOST=0.0.0.0:11434"   # 0.0.0.0:11435 for ollama-cpu
   ```

   ```bash
   sudo systemctl daemon-reload && sudo systemctl restart ollama ollama-cpu
   sudo ss -ltnp | grep -E ':1143[45]\s'      # both must show *: or 0.0.0.0:
   ```

2. Allow Docker's bridge networks through ufw, which keeps the LAN out:

   ```bash
   sudo ufw allow from 172.16.0.0/12 to any port 11434:11435 proto tcp
   ```

3. Nothing else may listen on ports 80/443, so stop and disable any nginx installed on
   the host.

## First start

```bash
./configure.sh       # asks for the DNS name, writes nginx/ssl/myai.{crt,key} and NGINX_SERVER_NAME in .env
docker compose -f compose.native-ollama.yaml up -d --build
docker compose -f compose.native-ollama.yaml ps
```

Settings live in `.env` (there is no `.env.example`). `SEARXNG_SECRET_KEY` is required
(`openssl rand -hex 32`). The SearXNG volumes `searxng_core-data` and
`searxng_valkey-data` are external and must already exist.

To recreate every container after a change:

```bash
docker compose -f compose.native-ollama.yaml up -d --build --force-recreate --remove-orphans
```

## Configuration

| Variable | Default | Purpose |
|---|---|---|
| `NGINX_SERVER_NAME` | `ai.fritz.box` | DNS name nginx answers on |
| `HTTP_BIND` | `0.0.0.0` | host address nginx binds 80/443 to |
| `HOST_OLLAMA_URL` | `http://host.docker.internal:11434` | main (GPU) Ollama |
| `HOST_OLLAMA_ROUTER_URL` | `http://host.docker.internal:11435` | CPU Ollama used for routing |
| `ROUTER_MODEL` | `tev1:4b` | classifier model on the CPU Ollama, router fallback only |
| `MODEL_FAST`, `MODEL_CODING`, `MODEL_REASONING`, `MODEL_LARGE_CONTEXT` | see compose file | model per route, router fallback only |
| `OPENWEBUI_DATA` | `/srv/ai/open-webui` | Open WebUI data directory |
| `OPENWEBUI_SECRET_KEY` | empty | set a fixed value so sessions survive restarts |

The dashboard's server list is in `myai-app/application.yml`.

## Router configuration

The routing table is edited in the myai app at `/myai/router`: the classifier model
and its instructions, and per route a name, the model it maps to and the condition the
classifier uses to pick it. One route is the default, used when a request has no text
to classify.

- Models are picked from dropdowns listing what is installed: routed models from the
  server named in `router.model-server`, the classifier model from
  `router.classifier-server` (both in `myai-app/application.yml`). Saving a model that
  is not installed is rejected. If that Ollama server does not answer, the fields
  become free text and are not checked.
- The app saves it as `router-config.json` in its `/data` directory, the
  `myai-app-data` Docker volume, so it survives recreating the containers.
- The router fetches it from `http://myai-app:8080/api/router-config` for every
  request, without caching, so a saved change applies to the next request.
- If nothing is saved yet, or the app is down, slow (2 s timeout) or returns something
  invalid, the router uses its built-in table with the `ROUTER_MODEL` / `MODEL_*`
  values above. "Reset to router defaults" in the app deletes the saved file.
- `/router/health` shows the table in effect and `config_source` (`myai-app` or
  `default`).

Like the rest of the app, the page and its endpoint have no authentication: anyone who
can reach nginx can change the routing table.

## Ollama in containers instead

`compose.dockerized-ollama.yaml` is the same stack plus two Ollama containers that
replace the host's services: `ollama-gpu` (both GPUs) and `ollama-cpu` (classifier).
None of the host prerequisites for Ollama apply; stop the host's services instead so
they don't compete for the GPUs.

```bash
sudo systemctl disable --now ollama ollama-cpu
docker compose -f compose.dockerized-ollama.yaml up -d --build --remove-orphans
```

Both files use the project name `myai`, so starting one replaces the other. The
containers keep their models in `OLLAMA_GPU_DATA` / `OLLAMA_CPU_DATA` (default
`/ai/models/ollama-gpu` and `/ai/models/ollama-cpu`) and pull whatever is listed in
`ollama/models-gpu.txt` / `ollama/models-cpu.txt` and missing there, which is a large
download on first start. Check `RENDER_GID` / `VIDEO_GID` in `.env` against
`getent group render video`.

## Benchmark: Docker vs native

Measured on 2026-10-13 with `qwen3-coder-next-128k`, model already loaded, same
prompt for every run. Running Ollama in a container costs no measurable speed.

Both sides used the same weights (blob `sha256-30e51a7c…328a2ffb`) and the same
parameters (`num_ctx 131072`, `temperature 1`, `top_k 40`, `top_p 0.95`). Native Ollama
was 0.35.0; the container (`OLLAMA_GPU_IMAGE`) was 0.34.3 for the first two runs and
0.35.0 for the third. The version made no measurable difference either.

| Run | Eval rate | Tokens | Eval duration |
|---|---|---|---|
| Docker #1 (`ollama-gpu`, 0.34.3) | 68.05 tok/s | 534 | 7.85 s |
| Docker #2 (`ollama-gpu`, 0.34.3) | 67.96 tok/s | 503 | 7.40 s |
| Docker #3 (`ollama-gpu`, 0.35.0) | 68.44 tok/s | 457 | 6.68 s |
| Native #1 (`ollama.service`, 0.35.0) | 67.93 tok/s | 454 | 6.68 s |
| Native #2 (`ollama.service`, 0.35.0) | 68.12 tok/s | 450 | 6.61 s |

Averages: Docker 68.15 tok/s, native 68.03 tok/s. The spread within each setup is
larger than the gap between them. The token counts differ because the model samples
at `temperature 1`, so every run produces a different answer. Only this one model with a short prompt was
measured; large contexts and models that don't fit fully on the GPUs were not.

To repeat it, run each command twice and take the second run (the first includes
loading the model), with only one of the two Ollama servers running at a time:

```bash
# Docker
docker exec -it ollama-gpu ollama run qwen3-coder-next-128k --verbose \
  "Write a Java method that parses an ISO-8601 date, then explain it in about 200 words."

# Native
ollama run qwen3-coder-next-128k --verbose \
  "Write a Java method that parses an ISO-8601 date, then explain it in about 200 words."
```

## Checks

```bash
curl -k https://ai.fritz.box/router/health      # router config
curl -k https://ai.fritz.box/router/v1/models   # model list for OpenAI clients
curl -k https://ai.fritz.box/ollama/api/tags    # host Ollama through nginx
docker compose -f compose.native-ollama.yaml logs --tail 20 nginx
```

Troubleshooting:

- **502 Bad Gateway, and the nginx container is only `Created`**: something on the host
  already holds port 80/443.
- **Dashboard shows "Unavailable / Connection failed or timed out"**: the host
  prerequisites above are not met (Ollama still on `127.0.0.1`, or ufw blocks the bridge).
- **IntelliJ IDEA's Claude agent fails on the first prompt of a session with
  `ACP session failed to apply model preference 'opus': ... Couldn't confirm model "<model>"`**
  (router bypassed): the model is not loaded yet, and the agent's model check times out while
  Ollama loads it; a second prompt works. Map the agent's model aliases to the local model in
  its environment (e.g. `env` in `~/.claude/settings.json`), so `opus` needs no check against the server:

  ```json
  "ANTHROPIC_MODEL": "qwen3-coder-next-128k:latest",
  "ANTHROPIC_DEFAULT_OPUS_MODEL": "qwen3-coder-next-128k:latest",
  "ANTHROPIC_DEFAULT_SONNET_MODEL": "qwen3-coder-next-128k:latest",
  "ANTHROPIC_DEFAULT_HAIKU_MODEL": "qwen3-coder-next-128k:latest"
  ```

## Setting up a new server

`ansible/` holds a playbook that installs Docker on a plain Ubuntu server, checks this
repository out to `/ai/myai` and starts `compose.dockerized-ollama.yaml` at every boot.
See [`ansible/README.md`](ansible/README.md).

## Further reading

- [`docs/2026-10-06-nginx-openwebui-searxng.md`](docs/2026-10-06-nginx-openwebui-searxng.md):
  background on the nginx fixes, Open WebUI and the SearXNG migration.
- `../scripts/check-gpus.sh` belongs to an earlier setup and expects a service named
  `ollama`, which no longer exists.
