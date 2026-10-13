# 16: Serve the myai app under `/myai/`

**What to build:** The dashboard opens at `https://<host>/myai/`. nginx serves the app under `/myai/`, strips the prefix and tells the app about it; the app itself has no context path and builds every link, asset URL and redirect with the forwarded prefix. The old `/dashboard/` address is gone, with no redirect. A local run still serves the dashboard at `/`.

**Blocked by:** 15 (Rename the dashboard application to the myai app)

**Status:** ready-for-agent

Spec: [spec.md](../spec.md)

- [ ] The app runs without a context path locally and on the server
- [ ] Through nginx, the dashboard page at `/myai/` loads its stylesheet and script, auto-refreshes, and can pull and delete a model
- [ ] `/myai` without the trailing slash redirects to `/myai/`
- [ ] `/dashboard` and `/dashboard/` are no longer served by the app's nginx locations, and no redirect exists for them
- [ ] A test shows that a request carrying the forwarded prefix gets a page whose asset and refresh URLs start with `/myai`, and one without it gets unprefixed URLs
- [ ] The nginx template carries no token gate
- [ ] `CLAUDE.md` and `server/README.md` describe the new address
