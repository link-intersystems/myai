# 2026-10-06: nginx fixes, Open WebUI, SearXNG MCP

Session summary of changes to the `server/` Docker Compose stack. Written for whoever
(human or Claude) next touches this stack and wants the "why" behind the current shape
of `compose.native-ollama.yaml` and `nginx/nginx.conf.template`.

## Starting point

`nginx.conf.template` referenced `$ollama_authorized` / `$mcp_authorized` in `if`
blocks, but nothing defined those variables anywhere (no `map`/`geo`/`set`). Verified
by actually booting the rendered config against the real `nginx:1.27-alpine` image:
nginx refused to start (`unknown "ollama_authorized" variable`). The `nginx` service
in `compose.native-ollama.yaml` was non-functional as committed. Two `proxy_pass` targets
(`127.0.0.1:8080` and `127.0.0.1:8000`) were also pointing at nginx's own loopback,
which can't reach anything once nginx runs in its own container.

## What changed, in order

1. **nginx crash fixed** — removed the `if ($ollama_authorized = 0)` /
   `if ($mcp_authorized = 0)` blocks on `/ollama/`, `/ollama-router/`, `/mcp`. There was
   no working auth behind them to preserve; access now depends on the LAN firewall
   only. Revisit if you want real gating back (shared-secret header, IP allowlist).
2. **Dead `upstream` block wired up** — the unused `upstream ollama_router {...}` is
   now `upstream router {...}`, used by `location /router/`.
3. **`open-webui` added as a container** — talks to `ollama-gpu` directly via
   `OLLAMA_BASE_URL`, data persisted to `${OPENWEBUI_DATA:-/srv/ai/open-webui}`. nginx's
   `/` proxies to it via a lazy-resolved variable (`resolver 127.0.0.11` + `set`) so
   nginx still starts even if `open-webui` isn't up yet.
4. **`searxng-mcp` added as a container** (`server/mcp/`, build context mirrors
   `server/router/`) — serves the web-search MCP tool (`searxng_mcp.py` /
   `web_agent.py` / `chat_with_web.py`, as provided). Caught a real bug before deploy:
   unpinned `mcp` installs v2.x, which renamed `FastMCP` → `MCPServer` and breaks the
   v1-API code as given; pinned `mcp<2` in `server/mcp/requirements.txt`.
   - `chat_with_web.py` is a debug-only script, copied in as-is per instruction. Its
     hardcoded `http://127.0.0.1:11434` won't resolve to anything useful from inside
     the container — point it at `ollama-gpu:11434` or similar when actually using it
     via `docker exec`.
5. **SearXNG folded into this compose project**, migrated from a previously separate,
   already-running stack at `/opt/searxng` (project name `searxng`, containers
   `searxng-core` + `searxng-valkey`, published on host port 8081). `compose.native-ollama.yaml` now
   defines `searxng` (container name kept as `searxng-core`) and `searxng-valkey` with
   the same images/commands, and `searxng-mcp` talks to `searxng-core:8080` directly
   over the `ai` network instead of going out to the host.
   - The pre-existing volumes are reused as `external: true` (`searxng_core-data`,
     `searxng_valkey-data`) so cached results / limiter state weren't discarded.
   - **One-time migration step required on the real host, in order:**
     `cd /opt/searxng && docker compose down` (no `-v` — that would delete the
     volumes) **before** `docker compose up` on the merged `myai` stack. Container
     names are global per Docker daemon, so the old containers must be gone first.
   - `/opt/searxng` itself wasn't deleted — still there as a fallback until the merged
     stack is confirmed working.
6. **Secrets extracted into `.env`:**
   - SearXNG's `settings.yml` had a literal `secret_key` committed in-repo. Verified
     (by reading the actual image's `entrypoint.sh`) that the official SearXNG image
     has **no** built-in env-var substitution for `secret_key` — an earlier web search
     claiming `SEARXNG_SECRET` works was wrong. Fixed by committing
     `server/searxng/core-config/settings.yml.template` (placeholder
     `__SEARXNG_SECRET_KEY__`) and overriding the `searxng` service's `entrypoint` to
     `sed`-substitute the real value from `$SEARXNG_SECRET_KEY` before handing off to
     the image's own entrypoint. The generated `settings.yml` is gitignored.
     Verified live, including rotating the key via `.env` + restart.
   - `router.py`'s hardcoded `"x-api-key": "ollama"` is now `OLLAMA_API_KEY` (env var,
     same default). Ollama doesn't actually validate this value — extracted for
     consistency, not because it's a real secret.

## Still open / worth a follow-up session

- `server/README.md` documents the old pre-merge topology (single `ollama` service,
  `split` profile, `.env.example`) — stale against current `compose.native-ollama.yaml`.
- No auth in front of `/ollama/`, `/ollama-router/`, `/mcp` beyond the LAN firewall.
- `OPENWEBUI_SECRET_KEY` is still blank by default — set a fixed value
  (`openssl rand -hex 32`) before relying on persistent Open WebUI sessions.
- Decide whether to delete `/opt/searxng` once the merged stack is confirmed stable.
