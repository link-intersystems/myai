# Implementation slices, tests and documentation

Type: grilling
Status: resolved
Blocked by: 12, 13

## Question

How is the spec cut into implementation slices, what tests does each side need (Java for the app, Python for the router, which has none today), and which documents get rewritten as part of the work (`CLAUDE.md`, `server/README.md`, the 2026-10-06 nginx doc, `dashboard/README.md`)? Depends on [History and undo for configuration changes](12-history-and-undo.md) and [Rollout on the live server](13-rollout-on-the-live-server.md) for the full list of things to build.

## Answer

**Slices.** The spec names four, each leaving the system working; the finer cutting is left to `to-tickets`.

1. Rename and URL move: `myai-app` names, `myai.*` properties, nginx `/myai/`, forwarded headers. No behaviour change.
2. Router runs from the packaged default file instead of env vars, with the new `/health`, the fallback to the default route and the one-route case.
3. App stores and serves the configuration (volume, seeding, `current.json`), and the router fetches it.
4. Configuration page: server roles, editing with all rules, conflict check, cross-site check, history files, reset.

Slices 1 and 2 are independent of each other; 3 needs both; 4 needs 3.

**Tests.**

- **Java.** New app behaviour is tested through its HTTP endpoints against a temporary data directory: save, validation errors, conflict, seeding, unreadable file, history, cross-site rejection. No separate unit tests for internal classes unless a rule is awkward to reach that way.
- **Python.** The router gets its first tests, in `pytest`, with the upstream Ollama and app calls faked: the structural check, the three configuration states, the fallback to the default route, the one-route case. Run by hand with a documented command, not in the Docker build.
- **Shared default file.** Each side has a test that the committed default file passes its own checks.
- **No browser tests.** The page's script stays as thin as the dashboard's; everything that matters is checked on the server.

**Documentation.** Each slice updates the documents it makes wrong: `CLAUDE.md`, `server/README.md`, and the app's README, which moves with the module. The dated 2026-10-06 nginx doc is left as a historical record.
