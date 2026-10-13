# URL layout and nginx

Type: grilling
Status: resolved

## Question

Where do the configuration UI and the JSON endpoint live in the URL space, given the app runs with context path `/dashboard` and nginx serves Open WebUI at `/`? Does the app get a new context path with the dashboard as a sub-page, does the router call the app directly on the Docker network, and is the JSON endpoint exposed through nginx at all?

## Answer

This overrides the charting note that the dashboard page keeps its `/dashboard/` URL.

**External layout (through nginx)**

| URL | What |
|---|---|
| `https://<host>/myai/` | dashboard page |
| `https://<host>/myai/router/` | router configuration page, its form endpoints and its assets |
| `https://<host>/myai/router/current.json` | router configuration as JSON, `GET` only |

- nginx serves the myai app under `/myai/`, strips the prefix and sends `X-Forwarded-Prefix: /myai`.
- nginx redirects the bare `/myai` to `/myai/`.
- The old `/dashboard` and `/dashboard/` locations are removed with no redirect.

**Inside the app**

- No context path, on the server or locally. The dashboard is the app's root page `/`; the dashboard's other paths stay as coded today (fragment and actions under `/dashboard/servers`, assets at the app root).
- Everything for the router configuration lives under `/router/`.
- On the server the app honours `X-Forwarded-*` headers (`forward-headers-strategy: framework`), so every link, asset URL and redirect it emits carries `/myai`. Local `bootRun` runs without a prefix.

**JSON endpoint**

- The router fetches `http://<app service>:8080/router/current.json` directly on the Docker network, never through nginx.
- The same endpoint is reachable from the LAN through nginx for debugging. It is read-only; all changes go through the configuration page.
