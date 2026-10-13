# Router fetch and fallback behaviour

Type: grilling
Status: resolved
Blocked by: 01, 05

## Question

How exactly does the router fetch: env var names for the app URL and the interval, the default interval, what it does with a response that is reachable but invalid, what `/health` reports about the configuration in use (packaged default, fetched, stale), and whether compose makes the router wait for the app?

## Answer

- **Env vars.** `ROUTER_CONFIG_URL` holds the full URL; compose sets it to `http://myai-app:8080/router/current.json`. `ROUTER_CONFIG_REFRESH_SECONDS` holds the interval, default 10.
- **Timing.** The first fetch happens immediately at startup, then once per interval. Each fetch has a fixed 3-second timeout.
- **No URL set.** With `ROUTER_CONFIG_URL` unset or empty the router does not fetch and runs on the packaged default permanently.
- **Invalid response.** A response that is not 200, is not JSON, or fails the structural check is rejected as a whole; the router keeps the configuration in use, logs the reason and reports it in `/health`. The structural check: required fields present with the right types, at least one route, unique route names, `defaultRoute` names an existing route. Limits on names and criteria are the app's business, not the router's.
- **Switching.** Every valid fetch replaces the configuration in use, whatever its `revision`. Requests already in flight finish on the configuration they started with. `revision` is for reporting only.
- **`/health`.** Gains a `configuration` object with `state` (`packaged-default`, `fetched`, or `stale` when the last fetch failed after an earlier success), `revision`, the time of the last successful fetch and the last fetch error. The existing `routes` field is replaced by the full configuration document in use. `status` stays `ok` in all three states.
- **Start order.** The router gets no compose dependency on `myai-app`.
