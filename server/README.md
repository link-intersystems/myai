# myai server stack

`compose.yaml` runs the myai app (`app/`), SearXNG (with valkey and an MCP tool), a Docker socket proxy and nginx. The LLM services (Ollama, Strata, Open WebUI, external OpenAI-compatible ones) are not Compose services: they are added and started in the myai app, which creates their containers (`myai-<service id>`) on the network `myai-llm`.

| nginx path | Goes to |
|---|---|
| `/` | the web interface last opened at `/myai/services/<id>/web/` (e.g. Open WebUI), through the myai app; before that, the myai app |
| `/myai/` | the myai app: dashboard, LLM services, routing |
| `/router/` | the router endpoint (Anthropic and OpenAI API) for coding agents and other clients |
| `/mcp` | SearXNG web search as an MCP tool |

## Host prerequisites

1. Stop and disable any Ollama installed on the host, so it does not compete for the
   GPUs: `sudo systemctl disable --now ollama ollama-cpu`.
2. Nothing else may listen on ports 80/443, so stop and disable any nginx installed on
   the host.
3. Check `RENDER_GID` / `VIDEO_GID` in `.env` against `getent group render video`, and
   `DOCKER_GID` against `getent group docker`.

## First start

```bash
./configure.sh       # asks for the DNS name, writes nginx/ssl/myai.{crt,key} and NGINX_SERVER_NAME in .env
docker compose up -d --build --remove-orphans
docker compose logs myai | grep 'Loaded plugin'
```

Settings live in `.env` (there is no `.env.example`). `SEARXNG_SECRET_KEY` is required
(`openssl rand -hex 32`). The SearXNG volumes `searxng_core-data` and
`searxng_valkey-data` are external and must already exist. The myai app keeps its plugins in
`MYAI_PLUGINS_DIR` (default `/ai/myai-plugins`, seeded with the bundled plugins on first start)
and its LLM services and routing in the volume `myai-data`.

Then, in the browser:

1. `https://<host>/myai/services`: add the LLM services (e.g. Ollama (Vulkan) on both GPUs with
   the models host path `/ai/models/ollama-gpu`, Ollama (ROCm) on the CPU with
   `/ai/models/ollama-cpu`, Strata), assign their LLM devices, start them.
2. `https://<host>/myai/routing`: configure a routing strategy (passthrough, model-based or
   payload-based) and activate it.
3. Point clients at `https://<host>/router`.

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
curl -k https://ai.fritz.box/router/v1/models   # model list of the active routing strategy
docker compose logs --tail 20 myai nginx
../scripts/check-gpus.sh                         # GPU device nodes on the host and in the LLM service containers
```

Troubleshooting:

- **502 Bad Gateway, and the nginx container is only `Created`**: something on the host
  already holds port 80/443.
- **503 from the router**: no routing strategy is active, or the chosen LLM service is not
  running (the answer says which).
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
repository out to `/ai/myai` and starts `compose.yaml` at every boot.
See [`ansible/README.md`](ansible/README.md).

## Further reading

- [`app/README.md`](app/README.md): the myai app, its configuration and plugins.
- [`docs/2026-10-06-nginx-openwebui-searxng.md`](docs/2026-10-06-nginx-openwebui-searxng.md) and
  [`CONTEXT.md`](CONTEXT.md): history of the stack before the myai app ran the LLM services.
