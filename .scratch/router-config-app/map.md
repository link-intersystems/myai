# Map: Router configuration managed by the myai app

Label: wayfinder:map

## Destination

Reached: the spec is written at [spec.md](spec.md).

A spec at `.scratch/router-config-app/spec.md` for: turning the Spring Boot dashboard into the **myai app** (dashboard + router configuration management), moving the whole router configuration out of `router.py`, and having the router fetch it from the app as JSON. Done when nothing is left to decide before implementation.

## Notes

- Domain: `server/router/router.py` (FastAPI), the Spring Boot app in `dashboard/`, `server/compose.yaml`, `server/nginx/nginx.conf.template`.
- Vocabulary: use `GLOSSARY.md` (Route, Route table, Route criteria, Router model, Main server, Router server, Default route, Router configuration, Packaged default, Myai app).
- Skills every session should consult: `grilling`, `domain-modeling`; `prototype` for the UI ticket; `to-spec` when the map is clear.
- Planning only: tickets produce decisions, not code.

Settled while charting (no ticket holds these):

- The destination is a spec, not an in-place change.
- The router configuration holds the route table, route criteria, default route, router model and the classifier instruction. `router.py` keeps no routing knowledge beyond classifying and proxying.
- The UI edits all of it, including adding, removing and renaming routes.
- The Spring Boot app is renamed for real (Gradle module, Java package, compose service).
- The myai app owns the configuration and persists it on a mounted volume, which is its database. No shared file between containers.
- The router fetches the configuration as JSON from a REST endpoint of the app, on an interval configurable through an env var.
- The router ships a packaged default (today's hardcoded values). It uses it until the first successful fetch; after that it keeps the last fetched configuration through any app outage.
- One committed default file: the router packages it and the app seeds an empty volume from it.
- `MODEL_*` and `ROUTER_MODEL` are removed from `compose.yaml` and `.env`.

## Decisions so far

<!-- one line per resolved ticket: [title](issues/NN-slug.md): gist -->

- [Router configuration JSON shape](issues/01-router-configuration-json-shape.md): one camelCase document with integer `revision` (app increments on save, packaged default `0`), flat `routerModel`, `classifierInstruction` and `defaultRoute` (a route name), and `routes` as an ordered array of `{name, criteria, model}`; no format version; `keep_alive` and routing-text limits stay in `router.py`.
- [System One choice question limits](issues/02-system-one-choice-limits.md): 2 to 26 choices per question; no rule found for choice names; the whole input must fit the 4096-token context and is never truncated, so overflow is an error. From documentation excerpts only, not verified against source or the live server.
- [Model choices in the UI](issues/04-model-choices-in-the-ui.md): dropdowns of installed models only, never free text; servers get an optional `role` (`main` for route models, `router` for the router model), exactly one of each; a configured model that is no longer installed stays selected, flagged, and saving is allowed with a warning.
- [URL layout and nginx](issues/05-url-layout-and-nginx.md): nginx serves the app under `/myai/` (prefix stripped, `X-Forwarded-Prefix` sent), dashboard at `/myai/`, configuration page and read-only JSON under `/myai/router/`; the app has no context path; the router fetches `/router/current.json` directly on the Docker network; old `/dashboard/` URL dropped without redirect.
- [Rename plan for the myai app](issues/06-rename-plan.md): everything that names the whole app becomes `myai-app` (Gradle module, directory, jar, compose service, container, `server/myai-app/`, image `local/myai-app`); base package `com.linkintersystems.myai` with `dashboard` and `router` subpackages; property prefix `myai.*`; dashboard-specific classes, templates and paths keep their names.
- [Access control for router configuration](issues/07-access-control.md): no login; the app rejects cross-site state-changing requests under `/router/` by checking `Origin` / `Sec-Fetch-Site`; `current.json` stays readable on the LAN.
- [Router fetch and fallback behaviour](issues/08-router-fetch-and-fallback.md): `ROUTER_CONFIG_URL` and `ROUTER_CONFIG_REFRESH_SECONDS` (default 10, first fetch at startup, 3 s timeout); an invalid response is rejected whole and the configuration in use is kept; every valid fetch replaces it regardless of `revision`; `/health` reports state (`packaged-default`, `fetched`, `stale`), revision and the document in use; no compose dependency on the app.
- [Persistence on the mounted volume](issues/10-persistence-on-the-volume.md): `router-configuration.json` (same JSON as the endpoint) on named volume `myai-app-data` at `/data`; seeded from `server/router/default-router-configuration.json` when missing; atomic writes; read from disk on every request; saves rejected on a `revision` mismatch; an unreadable file gives 503 on `current.json` and a "reset to packaged default" action on the page.
- [Probe System One limits on the live server](issues/11-probe-system-one-limits.md): not run, by decision; the limits stay unverified and are handled with conservative editing rules; the probe script is kept as an asset. Also found: the live nginx still answers `/ollama-router/` with 401, so the server predates the current nginx template.
- [Route editing rules](issues/03-route-editing-rules.md): 1 to 24 routes with slug names (lowercase, digits, `_`, `-`, max 32), criteria and classifier instruction required and at most 300 characters, exactly one default route, free renaming, all-or-nothing saves; the router falls back to the default route when classification fails and skips classification when there is one route.
- [Configuration UI look and flow](issues/09-configuration-ui.md): variant B of the prototype: route list on the left with "Classification" as its first item, the selected item's fields on the right, one page-wide save with discard; prototype kept on branch `prototype/router-configuration-ui`.
- [History and undo for configuration changes](issues/12-history-and-undo.md): every save files the replaced configuration under `history/` on the volume (20 most recent kept); no restore action in the page, going back is a manual file copy.
- [Rollout on the live server](issues/13-rollout-on-the-live-server.md): one step (`git pull`, `docker compose up -d --build --remove-orphans`), nothing migrated because `.env` equals the packaged default, `.env` cleaned by hand, the repo's nginx template is the source of truth; the user verifies and rolls out themselves.
- [Implementation slices, tests and documentation](issues/14-slices-tests-and-docs.md): four slices (rename and URLs; router on the packaged default file; app stores and serves, router fetches; configuration page); Java tests at the HTTP endpoints, first `pytest` tests for the router, no browser tests; each slice fixes the docs it breaks.

## Not yet specified


## Out of scope

- Authentication for the myai app or anything else behind nginx: the whole stack runs on a trusted LAN without logins, and changing that posture is a separate effort. The user plans to bring a token gate back later, once everything works. See [Access control for router configuration](issues/07-access-control.md).
- A cross-site request check for the dashboard's existing pull and delete endpoints: they are not part of the destination. See [Access control for router configuration](issues/07-access-control.md).
