# 02 Audit log with agent support plugins

Status: resolved

Blocked by: 01

Spec: [../spec.md](../spec.md), "Step 2"

## What

Add `AgentPlugin`, `AgentSupport`, `SessionIdProvider`, `ThreadIdProvider` and the `Conversation` model to `plugin-api`; the library `plugins/agent-support` (API format parsers) and the bundled plugins `agent-claude-code`, `agent-opencode`, `agent-codex`, `agent-generic`. In the core: record inference requests passing through the router (stream copied, written asynchronously, serialized per audit session), assign threads, keep only the latest request and response per thread, store as described in the spec, admin switch (default off) and deletion by cutoff with admin entries, "include audit log" in backups, and the `/audit` pages. May be split into further issues when implementation starts.

## Acceptance criteria

- [x] With the audit log off (default) nothing is recorded; an admin switches it on on `/audit`.
- [x] A Claude Code, OpenCode and Codex conversation (requests as captured in the spec) each end up as one audit session with the right agent; subagent and compacted requests as separate threads; a continuing request replaces its thread's stored request and response.
- [x] Requests without a session ID group by API token and a 30-minute idle gap.
- [x] Streamed responses are stored as their complete SSE stream; failed and aborted requests with their status; forwarding is not delayed and parallel requests of one audit session are not blocked.
- [x] Files under `<data>/audit/` are owner-only and rewritten atomically; the index is rebuilt when missing.
- [x] Admins see all audit sessions, users only their own; deleting older than N days removes those audit sessions and records an admin entry; switching on/off records one too.
- [x] ~~Backups include the audit log only when "include audit log" is on.~~ Split off to issue 03; backups never include it for now.
- [x] Plugin unit tests per agent plugin, application component, file adapter and boot (`RunningMyai`) tests; READMEs and `GLOSSARY.md` stay accurate.

## Comments

- Deviations from the spec, kept simpler:
  - One writer thread for all audit sessions (not a lock per session): writes are still serialized per session and never block forwarding, but writes of different sessions do not run in parallel.
  - Layout `<data>/audit/sessions/<id>/` (no start-date directory) and no separate index: the list page reads the `session.json` files, which are the index.
  - The core, not `agent-generic`, groups requests without a session ID (caller + 30-minute idle gap); the generic plugin only recognizes everything as fallback. Requests no plugin recognizes are recorded as "Unrecognized client".
  - Audit session ids are `<agent>-<first 32 hex of SHA-256 of agent, caller and the agent's session id>`, so the same agent session of two users stays apart and the id is a safe directory name.
  - Requests with an LLM service's own router token are recorded with the caller "an LLM service", without naming which.
  - Claude Code subagent requests are not marked by the plugin; message-prefix matching puts them into threads of their own.
  - `/v1/responses` (Codex) is recorded although the router has no request kind for it.
- `RouterRequest` carries the `RouterCaller` (set by `ApiTokenFilter`), `RouterResponse.routed(RoutedTo)` tells where a request went; `AuditingRouteRequestPort` decorates the router.
