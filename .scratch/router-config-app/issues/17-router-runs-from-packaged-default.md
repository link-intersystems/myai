# 17: Router runs from the packaged default

**What to build:** The router takes its whole router configuration (route table, route criteria, default route, router model, classifier instruction) from one committed default file packaged into its image, in the JSON shape given in the spec, with today's values and revision `0`. It no longer reads model names from environment variables, and its source holds no routing knowledge beyond classifying and proxying. Routing behaves exactly as today. `/health` shows what the router is using. This ticket also sets up the router's first tests.

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

Spec: [spec.md](../spec.md)

- [ ] The committed default file exists in the router's build directory, holds today's four routes, criteria, models, router model, classifier instruction and default route `coding`, and has revision `0`
- [ ] The router image contains the file and the router routes from it; requests are classified and proxied as before
- [ ] `MODEL_FAST`, `MODEL_CODING`, `MODEL_REASONING`, `MODEL_LARGE_CONTEXT` and `ROUTER_MODEL` are gone from the router, the compose file and the documented `.env`
- [ ] `/health` returns `status: ok` and a `configuration` object with `state: packaged-default`, `revision: 0` and the full document in use; the old `routes` field is gone
- [ ] `pytest` tests drive the router through `/v1/messages` and `/health` with both Ollama servers faked, and can be run with one documented command
- [ ] A test shows the committed default file passes the router's structural check
- [ ] `CLAUDE.md` and `server/README.md` no longer describe the model environment variables
