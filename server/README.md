# Local AI Docker Compose

Starter stack for the dual AMD Radeon AI PRO R9700 server.

## Architecture

- `ollama`: default Ollama ROCm backend with both GPUs visible
- `router`: local API/model router; exposes host `127.0.0.1:11434`
- `nginx`: LAN-facing reverse proxy on port 80
- `ollama-gpu0`, `ollama-gpu1`: optional `split` profile, one Ollama instance per GPU

Persistent models/config live outside Docker at `/srv/ai/ollama` by default.

## First start

```bash
cp .env.example .env
getent group render video
```

Update `RENDER_GID` and `VIDEO_GID` in `.env` if those group IDs differ, then:

```bash
sudo mkdir -p /srv/ai/ollama
sudo chown -R "$USER":"$USER" /srv/ai/ollama
docker compose pull
docker compose build
docker compose up -d
docker compose ps
curl http://127.0.0.1:11434/api/tags
```

## Router alias test

```bash
curl http://127.0.0.1:11434/v1/systemone \
  -H 'Content-Type: application/json' \
  -d '{"messages":[{"role":"user","content":"Say OK"}],"stream":false}'
```

`/v1/systemone` maps to `SYSTEMONE_MODEL`; `/v1/systemtwo` maps to `SYSTEMTWO_MODEL`.
Other Ollama API paths pass through unchanged.

## Split GPU mode

Do not run the default `ollama` service at the same time unless you intentionally want it competing for both GPUs.

```bash
docker compose stop ollama router
docker compose --profile split up -d ollama-gpu0 ollama-gpu1
```

Then:

- GPU 0 Ollama: `127.0.0.1:11435`
- GPU 1 Ollama: `127.0.0.1:11436`

The split services use `ROCR_VISIBLE_DEVICES=0` and `1` respectively.

## Important migration note

Stop the current host Ollama/router services before starting Compose, otherwise port 11434 will already be occupied.
Do not delete your existing `/srv/ai/ollama` or `~/.ollama` data until the containerized setup has been verified.

If the current Ollama data is under `~/.ollama`, either change `OLLAMA_DATA` in `.env` to that absolute path or copy it to `/srv/ai/ollama` first.
