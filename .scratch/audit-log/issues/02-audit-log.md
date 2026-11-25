# 02 Audit log with agent support plugins

Status: ready-for-agent

Blocked by: 01

Spec: [../spec.md](../spec.md), "Step 2"

## What

Add `AgentPlugin`, `AgentSupport`, `SessionIdProvider`, `ThreadIdProvider` and the `Conversation` model to `plugin-api`; the library `plugins/agent-support` (API format parsers) and the bundled plugins `agent-claude-code`, `agent-opencode`, `agent-codex`, `agent-generic`. In the core: record inference requests passing through the router (stream copied, written asynchronously, serialized per audit session), assign threads, keep only the latest request and response per thread, store as described in the spec, admin switch (default off) and deletion by cutoff with admin entries, "include audit log" in backups, and the `/audit` pages. May be split into further issues when implementation starts.

## Acceptance criteria

- [ ] With the audit log off (default) nothing is recorded; an admin switches it on on `/audit`.
- [ ] A Claude Code, OpenCode and Codex conversation (requests as captured in the spec) each end up as one audit session with the right agent; subagent and compacted requests as separate threads; a continuing request replaces its thread's stored request and response.
- [ ] Requests without a session ID group by API token and a 30-minute idle gap.
- [ ] Streamed responses are stored as their complete SSE stream; failed and aborted requests with their status; forwarding is not delayed and parallel requests of one audit session are not blocked.
- [ ] Files under `<data>/audit/` are owner-only and rewritten atomically; the index is rebuilt when missing.
- [ ] Admins see all audit sessions, users only their own; deleting older than N days removes those audit sessions and records an admin entry; switching on/off records one too.
- [ ] Backups include the audit log only when "include audit log" is on.
- [ ] Plugin unit tests per agent plugin, application component, file adapter and boot (`RunningMyai`) tests; READMEs and `GLOSSARY.md` stay accurate.
