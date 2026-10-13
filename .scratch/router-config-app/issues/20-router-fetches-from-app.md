# 20: Router fetches the router configuration from the myai app

**What to build:** The router picks up the router configuration from the myai app on its own. It asks the app at startup and then on an interval, and every usable answer replaces what it is using, so a change to the stored configuration reaches routing within seconds and without a restart. The app is never a single point of failure: an unreachable app or an unusable answer leaves the router on the configuration it has, and a router started without a fetch URL runs on the packaged default permanently. See "Router" in the spec.

**Blocked by:** 17 (Router runs from the packaged default), 19 (Myai app stores and serves the router configuration)

**Status:** ready-for-agent

Spec: [spec.md](../spec.md)

- [ ] `ROUTER_CONFIG_URL` and `ROUTER_CONFIG_REFRESH_SECONDS` (default 10) control fetching; compose sets the URL to the app's endpoint on the Docker network
- [ ] The first fetch happens at startup; each fetch times out after 3 seconds
- [ ] A 200 JSON response that passes the structural check replaces the configuration in use, whatever its revision, and the next request is routed by it
- [ ] A request in flight finishes on the configuration it started with
- [ ] A non-200 response, a non-JSON body or a document failing the structural check is rejected whole, logged, and leaves the configuration in use unchanged
- [ ] `/health` reports `fetched` after a success and `stale` when the latest fetch failed after an earlier success, with the revision, the time of the last success, the last error and the document in use
- [ ] With the URL unset or empty the router never fetches and reports `packaged-default`
- [ ] The router has no compose dependency on `myai-app` and starts while the app is down
- [ ] Tests cover the above through the router's HTTP interface with the app's endpoint faked
- [ ] On the running stack, editing the stored file by hand changes what the router's `/health` shows within the interval
