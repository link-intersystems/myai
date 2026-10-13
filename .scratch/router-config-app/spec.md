# Router configuration managed by the myai app

Status: ready-for-agent

Map: [map.md](map.md). Every decision below is recorded in a ticket under [issues/](issues/); the ticket is the place to look when a line here is too short. Vocabulary follows `GLOSSARY.md`.

## Problem Statement

The router configuration is scattered and hard to change. The route table and the route criteria are written into the router's source code. The classifier instruction is too. The models behind the routes and the router model are environment variables in the compose file and the server's `.env`. Changing which model serves coding requests means editing a file on the server and restarting the router. Adding a route, or rewording the route criteria, means editing code and rebuilding the image.

There is also no place to see what the router is currently doing. The dashboard shows which models are loaded, but nothing shows the route table, and the web application that could show it is named and addressed as if it were only a dashboard.

## Solution

The Spring Boot dashboard application becomes the **myai app**: the dashboard plus router configuration management. It is served at `/myai/` and has two pages, the dashboard and a router configuration page.

The router configuration page shows the whole router configuration and lets the operator edit all of it: the router model, the classifier instruction, and the route table with each route's name, route criteria and model, including adding, removing, renaming and reordering routes and choosing the default route. Models are picked from the models installed on the matching Ollama server. A save takes effect in the router within seconds, with no restart.

The myai app owns the router configuration and stores it on its own volume. The router fetches it from the app as JSON on an interval. The router ships a packaged default and keeps working, on the last configuration it has, whenever the app is down or serves something unusable.

## User Stories

Viewing

1. As the operator, I want one web application at `/myai/` with the dashboard and the router configuration, so that I operate the server from one place.
2. As the operator, I want the dashboard to be the first page at `/myai/`, so that the status view I use most is one click away.
3. As the operator, I want links between the dashboard and the router configuration page on both pages, so that I can switch without typing URLs.
4. As the operator, I want to see the complete route table with each route's name, model and route criteria, so that I know how requests are being routed.
5. As the operator, I want to see which route is the default route, so that I know where unclassifiable requests go.
6. As the operator, I want to see the router model and the classifier instruction, so that I know how classification is done.
7. As the operator, I want to see the revision of the router configuration I am editing, so that I can tell saved states apart.
8. As the operator, I want to fetch the router configuration as JSON from the LAN, so that I can debug what the router is being served.

Editing

9. As the operator, I want to change the model of a route, so that I can try a different model for a kind of request without touching the server.
10. As the operator, I want to change a route's criteria, so that I can tune which requests it catches.
11. As the operator, I want to add a route, so that I can introduce a new kind of request with its own model.
12. As the operator, I want to delete a route, so that the route table holds only routes I use.
13. As the operator, I want to rename a route, so that names stay meaningful as the table changes.
14. As the operator, I want to reorder routes, so that the table reads in the order I think about it.
15. As the operator, I want to make any route the default route, so that I decide where unclassifiable requests go.
16. As the operator, I want to change the router model, so that I can try another classification model.
17. As the operator, I want to change the classifier instruction, so that I can tune how the router model is asked.
18. As the operator, I want several routes to share one model, so that I can route different kinds of request to the same model.
19. As the operator, I want to run with a single route, so that I can send everything to one model without removing the router.
20. As the operator, I want all my edits collected on the page and saved with one action, so that the router never sees a half-finished change.
21. As the operator, I want to discard unsaved edits, so that I can back out of an experiment.
22. As the operator, I want the page to tell me when I have unsaved changes, so that I don't leave without saving.

Choosing models

23. As the operator, I want to pick a route's model from the models installed on the main server, so that I cannot mistype a model name.
24. As the operator, I want to pick the router model from the models installed on the router server, so that I choose from what is actually there.
25. As the operator, I want a configured model that is no longer installed to stay selected and be marked, so that I notice the problem without losing the setting.
26. As the operator, I want to still be able to save when a configured model is not installed, so that an unrelated edit is not blocked while a model is being pulled.
27. As the operator, I want model fields to become read-only when their server's model list cannot be loaded, so that I can still edit everything else.

Safety

28. As the operator, I want a save that breaks a rule to be refused with every problem listed, so that I can fix them in one pass.
29. As the operator, I want the default route to be undeletable until another route is the default, so that there is always a default route.
30. As the operator, I want a save to be refused when the router configuration changed since I loaded the page, so that a second tab cannot silently overwrite the first.
31. As the operator, I want every replaced router configuration kept as a file, so that I can go back after a bad save.
32. As the operator, I want to edit the stored file by hand and have it take effect at once, so that I have a way in when the page is not enough.
33. As the operator, I want an unreadable stored file to be reported on the page with a reset to the packaged default, so that recovery is one action and nothing is destroyed automatically.
34. As the operator, I want the dashboard to keep working when the stored router configuration is unreadable, so that one bad file does not take the whole app down.
35. As the operator, I want a web page on another site to be unable to change my router configuration through my browser, so that being on the LAN is the only way in.

Router behaviour

36. As a client of the router, I want a saved change to apply within seconds without a router restart, so that inference is not interrupted by configuration changes.
37. As a client of the router, I want requests to be served when the myai app is down, so that the app is never a single point of failure for inference.
38. As a client of the router, I want the router to start and serve before the myai app is up, so that start order does not matter.
39. As a client of the router, I want a request to go to the default route when classification fails, so that a classification problem does not turn into a failed request.
40. As a client of the router, I want an in-flight request to finish on the router configuration it started with, so that a change mid-request cannot break it.
41. As the operator, I want the router to ignore an unusable response from the app and keep its current router configuration, so that a broken app cannot break routing.
42. As the operator, I want the router's health endpoint to say whether it runs the packaged default, a fetched router configuration or a stale one, with the revision and the full document, so that I can see what the router is actually using.
43. As the operator, I want to run the router without the app by leaving the fetch URL unset, so that the router remains usable on its own.

Operations

44. As the operator, I want the first stored router configuration to equal today's routing, so that rolling out changes nothing until I edit.
45. As the operator, I want the model settings gone from the compose file and `.env`, so that there is one place where routing is configured.
46. As a developer, I want the application's names to say myai app wherever they mean the whole application, so that the code matches the vocabulary.
47. As a developer, I want to run the app locally without a path prefix and on the server under `/myai/` from the same build, so that local and deployed behaviour do not diverge.

## Implementation Decisions

### Router configuration document

One JSON document, identical as the packaged default, the endpoint response and the stored file. Shape, with today's values (criteria shortened here; the full texts are the ones in the router today):

```json
{
  "revision": 0,
  "routerModel": "tev1:4b",
  "classifierInstruction": "Choose the best model route for this software engineering request.",
  "defaultRoute": "coding",
  "routes": [
    { "name": "fast", "criteria": "Simple explanation, ...", "model": "qwen3.6-128k" },
    { "name": "coding", "criteria": "Normal software ...", "model": "qwen3-coder-next-128k" },
    { "name": "reasoning", "criteria": "Difficult root-cause ...", "model": "deepseek-r1-70b-64k" },
    { "name": "large_context", "criteria": "Task whose main ...", "model": "qwen3-coder-next-128k" }
  ]
}
```

- `routes` is an ordered array. The order is the display order and the order in which criteria are sent to the router model; it carries no priority.
- `defaultRoute` holds the name of a route that exists in `routes`.
- `revision` is an integer the app increments on every save. The packaged default carries `0`. The router reports it and does not act on it.
- No format version field. The System One `keep_alive` and the routing-text length limits are not part of the document and stay in the router.
- There is one committed default file, `default-router-configuration.json`, kept in the router's build directory. The router image packages it, and the app's build bundles the same file into the jar.

### Rules for a valid router configuration (enforced by the myai app)

- 1 to 24 routes.
- Route name: 1 to 32 characters, starting with a lowercase letter, only lowercase letters, digits, `_` and `-`. No duplicates.
- Each route's criteria: required, at most 300 characters. Classifier instruction: required, at most 300 characters. The 300 is an estimate of what fits the router model's 4096-token context, not a measured limit.
- Router model and every route's model: required. Several routes may share a model.
- Exactly one default route. Deleting it is refused until another route is the default. Renaming it keeps it the default.
- A model that is not installed is a warning, never a reason to refuse a save.
- A save is all-or-nothing, checked on the server, and a refusal lists every broken rule.

### Myai app: names

| Thing | New name |
|---|---|
| Gradle module, its directory, compose service, container | `myai-app` |
| Jar | `myai-app-1.0.0.jar` |
| Image | `local/myai-app` |
| Directory with the server's Dockerfile and application config | `server/myai-app/` |
| Base Java package | `com.linkintersystems.myai`, main class `MyaiApplication` |
| Subpackages | `dashboard` for the existing dashboard classes, `router` for router configuration |
| Property prefix and record | `myai.*`, `MyaiProperties` |

- `myai.servers[]` and `myai.timeout-seconds` are shared; the dashboard's refresh interval becomes `myai.dashboard.refresh-seconds`.
- The dashboard's controller, template, stylesheet, script and its `/dashboard/servers` paths keep the word dashboard.
- Where the Ollama client class lands is left to the implementer; both parts of the app use it.

### Myai app: server roles

- Each entry in `myai.servers[]` gets an optional `role`: `main` (the main server) or `router` (the router server).
- Startup fails unless exactly one server carries each role. Servers without a role are shown on the dashboard only.
- The packaged and the server's application config mark "AI Main" as `main` and "AI Router" as `router`.

### Myai app: URLs

- The app has no context path, locally or on the server.
- The dashboard page is the app's root. Its other paths stay as they are today.
- Everything for the router configuration is under `/router/`: the page, its form endpoints, its assets, and `GET /router/current.json`.
- `current.json` is read-only. All changes go through the page's endpoints.
- On the server the app honours forwarded headers, so every link, asset URL and redirect it emits carries the `/myai` prefix nginx sends.

### Myai app: storage

- The router configuration is one file, `router-configuration.json`, in the directory named by `myai.data-dir` (default `./data`; `/data` on the server, a named volume `myai-app-data`).
- At startup the app writes the packaged default when the file does not exist. It never changes an existing file at startup.
- The app reads the file on every request and does not cache it. A hand edit takes effect immediately and is checked like any other content.
- A save writes a temporary file in the same directory and renames it over the real one.
- A save carries the revision the page was loaded with. When the stored revision differs, the save is refused with a message to reload.
- Before replacing the file, a save copies it to `history/router-configuration-<revision>.json`. The 20 most recent are kept. A history file with the same number is overwritten. There is no restore action in the page; restoring is copying a file by hand.
- When the stored file is unreadable or breaks a rule: the app keeps running and leaves the file alone, `current.json` answers 503, and the page shows the error with a "reset to packaged default" action. Reset renames an unreadable file aside, or files a readable one into `history/`, and then writes the packaged default.

### Myai app: router configuration page

Chosen from a prototype (variant B; branch `prototype/router-configuration-ui`, never merged). Server-rendered like the dashboard, with a script kept as thin as the dashboard's.

- A list on the left and the selected item's fields on the right.
- The first list item is "Classification": router model and classifier instruction. Below it, one item per route showing its name, its model and a marker on the default route, then "Add route".
- A route's fields: name, model dropdown, criteria with a character counter, and the actions "Make default", "Move up", "Move down" and "Delete". Delete is disabled on the default route, with a hint to make another route the default first.
- Edits collect on the page. A sticky bar shows whether there are unsaved changes and the revision being edited, with "Discard" and "Save".
- A refused save lists every problem in one block at the top. A successful save confirms the new revision.
- Model dropdowns list the installed models of the server with the matching role: the main server for routes, the router server for the router model. No free text. The router model list is not filtered by capability.
- A configured model that is not installed stays selected and is marked "(not installed)" with a hint.
- When a server's model list cannot be loaded, the model fields that depend on it are disabled and show the current value; all other fields stay editable.
- Both pages share the header style and carry two links, "Models" (the dashboard) and "Router".

### Myai app: cross-site requests

- State-changing requests under `/router/` are rejected when the browser's `Origin` or `Sec-Fetch-Site` header shows they come from another site. No tokens and no Spring Security.
- Not decided: a state-changing request that carries neither header (a non-browser client). Letting it through is consistent with the no-login posture; the implementer should confirm with the operator.

### Router

- The router keeps no routing knowledge of its own beyond classifying and proxying. It starts with the packaged default.
- `ROUTER_CONFIG_URL` holds the full URL of the app's endpoint; compose sets it to `http://myai-app:8080/router/current.json`. Unset or empty means no fetching: the packaged default is used permanently.
- `ROUTER_CONFIG_REFRESH_SECONDS` is the interval, default 10. The first fetch is at startup. Each fetch has a 3-second timeout.
- A response is used only if it is HTTP 200, is JSON and passes a structural check: required fields present with the right types, at least one route, unique route names, `defaultRoute` naming an existing route. Otherwise it is rejected whole, the reason is logged, and the configuration in use is kept. The router does not apply the app's length or naming limits.
- Every usable response replaces the configuration in use, whatever its revision. A request in flight finishes on the configuration it started with.
- With one route, the router skips classification and uses that route.
- When classification fails (System One error, timeout, or an answer that names no existing route), the router uses the default route and logs the failure. It no longer answers HTTP 500 for this.
- `/health` keeps `status: ok` in every case and gains a `configuration` object: `state` (`packaged-default`, `fetched`, or `stale` when the latest fetch failed after an earlier success), `revision`, the time of the last successful fetch and the last fetch error. The full document in use replaces today's `routes` field.
- `MODEL_FAST`, `MODEL_CODING`, `MODEL_REASONING`, `MODEL_LARGE_CONTEXT` and `ROUTER_MODEL` are removed from the router, the compose file and the documented `.env`.

### Compose and nginx

- The `myai-app` service replaces `dashboard`, gets the named volume and no published port.
- The router gets no dependency on `myai-app`.
- nginx serves the app under `/myai/`: it strips the prefix and sends `X-Forwarded-Prefix: /myai`. The bare `/myai` redirects to `/myai/`.
- The `/dashboard` and `/dashboard/` locations are removed without a redirect.
- The nginx template stays without any token gate.

### Slices

Each leaves the system working. Slices 1 and 2 are independent; 3 needs both; 4 needs 3.

1. Rename and URL move: the names above, `myai.*` properties, nginx `/myai/`, forwarded headers. No behaviour change.
2. The router runs from the packaged default file instead of env vars, with the new `/health`, the fallback to the default route and the one-route case.
3. The app stores and serves the router configuration, and the router fetches it.
4. The router configuration page: server roles, editing with all rules, conflict check, cross-site check, history files, reset.

Each slice updates the documents it makes wrong: `CLAUDE.md`, `server/README.md` and the app's README, which moves with the module. The dated 2026-10-06 nginx document is left as a historical record.

### Rollout

- One step on the server: pull, then bring the stack up with a rebuild and orphan removal. A short interruption of inference while the router restarts is accepted. No transition phase.
- Nothing is migrated: today's `.env` values equal the packaged default, and the app seeds its volume from it.
- Removing the five model lines from the server's `.env` is a manual step; leftover lines are harmless.
- The operator performs, verifies and if needed rolls back the rollout himself. The live server still runs an nginx from before the current template; moving it onto the template is part of that.

## Testing Decisions

A good test here drives behaviour through an interface a user or another service really uses and checks what comes back or what ends up stored. It does not reach into classes behind that interface, so the code behind it can be reshaped freely.

Two seams, one per service:

- **Myai app: its HTTP endpoints**, run against a temporary data directory, with the Ollama servers faked. Covers: seeding an empty directory; `current.json` content; a valid save and the revision increment; each validation rule and the list of problems; the not-installed warning not blocking a save; refusal on a revision mismatch; a hand-edited file being served on the next request; an unreadable file giving 503 and the reset action; history files and the limit of 20; rejection of cross-site state-changing requests; startup failing without exactly one server per role. No separate unit tests for internal classes unless a rule is awkward to reach through the endpoints.
- **Router: its HTTP interface** (`/v1/messages` and `/health`), with the app's endpoint and both Ollama servers faked. Covers: the structural check accepting and rejecting documents; the three states reported by `/health`; keeping the configuration in use after a bad or failed fetch; a new configuration applying to the next request; the fallback to the default route when classification fails; the one-route case making no classification call; no fetching when the URL is unset.

Further decisions:

- Each side has a test that the committed default file passes its own checks, so the app's rules and the router's structural check cannot drift apart.
- The router's tests are its first. They use `pytest`, run by hand with a documented command, and are not part of the image build.
- No automated browser tests. What matters on the page is checked on the server.
- Prior art: the app's existing test class for the Ollama service, plain JUnit. There is no prior art on the router side and no CI.

## Out of Scope

- Authentication for the myai app or anything else behind nginx. The stack starts without a token gate; the operator plans to introduce one later, once everything works.
- A cross-site request check for the dashboard's existing pull and delete endpoints.
- A history list or restore action in the page.
- Measuring the real System One limits on the server. The limits above are conservative estimates; a probe script exists as an asset of the map but was not run.
- A router that accepts both the old env vars and a fetched router configuration.
- Verification and rollback procedures for the rollout.

## Further Notes

- The System One limits rest on documentation excerpts only. If long criteria or a large route table make classification fail in practice, the fallback to the default route hides it from clients; the router's log is where it shows.
- Known gap: a hand edit that leaves `revision` unchanged is invisible to the revision check, so a page loaded before the hand edit can overwrite it.
- The page was chosen in a desktop browser. It has not been looked at on a narrow screen.
- The server's stale `server/README.md` section on a `/v1/systemone` chat alias contradicts the real API and should go when that file is updated.
