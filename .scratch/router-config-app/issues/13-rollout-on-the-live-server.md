# Rollout on the live server

Type: grilling
Status: resolved

## Question

In what order does the change reach the running server, and what happens to inference requests meanwhile? To decide: how the current model values in `server/.env` get into the first stored configuration (edit the packaged default before deploying, or enter them in the page afterwards); the order of bringing up `myai-app`, the router and nginx; what breaks for bookmarks and clients when `/dashboard/` moves to `/myai/`; and how to reconcile the deployed nginx configuration with the repo template, since the server gates Ollama with a bearer token that the template lacks (see [Probe System One limits on the live server](11-probe-system-one-limits.md)).

## Answer

- **First stored configuration.** Nothing is moved. The values in the server's `.env` equal the packaged default, so the app seeds the volume from it. Later differences are entered in the page.
- **One step.** `git pull`, then `docker compose up -d --build --remove-orphans`. No transition phase and no router that understands both old env vars and fetched configuration. A short interruption of inference while the router restarts is accepted.
- **`.env`.** Removing `ROUTER_MODEL` and the four `MODEL_*` lines is a manual step in the rollout notes. Leftover lines are harmless.
- **nginx.** `server/nginx/nginx.conf.template` is the source of truth, and the spec changes it: add `/myai/`, remove `/dashboard/`. Corrected after the user pointed at the template: the token gate was removed from it on 2026-10-06 (see `server/docs/2026-10-06-nginx-openwebui-searxng.md`), so the 401 seen on the live server means the server has not yet been switched to the current template. Nothing needs to be brought into the repo. Getting the server onto the current template is part of the rollout the user does.
- **`/myai/` has no gate.** The template gates nothing, and `/myai/` follows that.
- **Verification and rollback.** The user checks the result and handles the rollout themselves ("I will check everything and rollout"). The spec therefore carries no verification checklist and no rollback procedure. Asked again, the user confirmed: "I rollout on the live server". Rollback is theirs as well.
- **Token later.** Confirmed by the user: start without a token gate and introduce one later, once everything works. That later step is not part of this effort.
