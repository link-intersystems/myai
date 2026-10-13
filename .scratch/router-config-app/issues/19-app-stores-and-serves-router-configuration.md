# 19: Myai app stores and serves the router configuration

**What to build:** The myai app owns the router configuration. It keeps it as one JSON file in its data directory, which on the server is a named volume, and serves it read-only at `/router/current.json` (so `/myai/router/current.json` on the LAN). An empty data directory is filled from the packaged default, the same committed file the router packages. The file on disk is always the truth: a hand edit shows on the next request, and an unreadable or rule-breaking file is reported, never repaired silently. See "Rules for a valid router configuration" and "Myai app: storage" in the spec.

**Blocked by:** 16 (Serve the myai app under `/myai/`), 17 (Router runs from the packaged default)

**Status:** ready-for-agent

Spec: [spec.md](../spec.md)

- [ ] The app's build bundles the same committed default file the router packages; there is no second copy in the repository
- [ ] On start with no stored file, the app writes the packaged default to `router-configuration.json` in the directory named by `myai.data-dir`; an existing file is never changed at startup
- [ ] Compose gives `myai-app` the named volume `myai-app-data` at `/data`; a local run defaults to `./data`
- [ ] `GET /router/current.json` returns the stored document; other methods on it change nothing
- [ ] After the file is edited by hand, the next request returns the edited content without a restart
- [ ] A file that is not JSON, or that breaks a rule for a valid router configuration, makes `current.json` answer 503 while the dashboard keeps working and the file stays untouched
- [ ] Tests cover the above through the app's HTTP endpoints against a temporary data directory
- [ ] A test shows the committed default file passes the app's rules
