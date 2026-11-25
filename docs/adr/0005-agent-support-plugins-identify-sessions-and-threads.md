---
status: accepted
---

# Agent support plugins identify audit sessions and threads; the core records them

The router sees only separate HTTP requests, while the audit log shows conversations. Each agent marks its requests differently (Claude Code `X-Claude-Code-Session-Id`, OpenCode `x-opencode-session-id`, Codex `session-id` plus thread and turn metadata, GitHub Copilot nothing), and each resends its whole conversation with every request. We decided that agent support plugins recognize an agent and decide its audit session, thread and conversation (following ADR 0002, plugins decide, the core acts), while only the core records, stores and shows the exact request and response bodies. We chose this over a header list in the core because supporting a new agent then means adding a plugin, not changing the core, and agent-specific knowledge (subagents, compaction, injected context) stays with the agent.

Because each request contains the whole conversation so far, the audit log keeps only the latest request and response of each thread instead of every request.

## Consequences

- Earlier answers in a thread remain only as the client resent them; only the last answer is stored exactly as the model sent it.
- The extractor runs on every recorded request (to assign the thread), so a slow or failing agent plugin affects the audit log, though never the forwarding.
- Requests from agents without a session ID are grouped by a heuristic (API token and idle gap) and may be split or merged wrongly.
