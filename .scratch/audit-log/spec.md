# Spec: Audit log

Terms: **Audit log**, **Agent**, **Agent support**, **Audit session**, **Thread**, **Router**, **Plugin** (`GLOSSARY.md`). Decision: ADR 0005.

## Goal

Every conversation that any agent (Claude Code, OpenCode, Codex, GitHub Copilot, Open WebUI, curl, …) has through the router is recorded, so that admins, and each user for their own conversations, can read the complete history of prompts and answers in the myai app. The clients are not involved: the router records what passes through it.

## Step 1: one plugin interface per plugin kind

- `MyaiPlugin` stays the base interface the loader finds through `ServiceLoader` and keeps `assets()`.
- Three interfaces extend it: `LlmServicePlugin` (`llmServiceTypes()`), `RoutingPlugin` (`routingStrategyTypes()`) and `AgentPlugin` (`agentSupports()`, added in step 2).
- A plugin JAR's plugin class implements exactly one of the three; the loader rejects a class that implements none or more than one.
- `myaiPluginApiVersion` = `MyaiPlugin.API_VERSION` goes to `1.11`. Nothing has been released, so there is no compatibility code for older plugins.
- All bundled plugins are migrated; no behaviour changes.

## Step 2: the audit log

### Agent support (plugins decide, the core records; ADR 0005)

- `AgentPlugin.agentSupports()` returns `AgentSupport`s. Each has a `TypeId` and:
  - `recognizes(request headers)`: whether the request comes from its agent;
  - a `SessionIdProvider`: the audit session ID from the request, if the agent sends one;
  - an optional `ThreadIdProvider`: the thread ID, if the agent names its threads;
  - an extractor: turns an exact request body and response body into a `Conversation` plus agent metadata (`Map<String,String>`, e.g. turn ID, subagent, working directory).
- `Conversation(List<Message>)`, `Message(role, List<Part>)`, `Part` = text, tool call, tool result, or unknown (raw JSON). JDK only, in `plugin-api`. The core renders it; plugins never produce HTML for it.
- The first `AgentSupport` that recognizes a request handles it; the generic one is always tried last and recognizes everything.
- Modules, all bundled:
  - `plugins/agent-support`: a library (not a plugin) with the parsers for the API formats OpenAI chat completions, OpenAI Responses and Anthropic messages, shared by the agent plugins.
  - `plugins/agent-claude-code`: header `X-Claude-Code-Session-Id`; marks subagent requests; handles `<system-reminder>` blocks.
  - `plugins/agent-opencode`: header `x-opencode-session-id` (also sent as `x-session-id`, `x-session-affinity`).
  - `plugins/agent-codex`: header `session-id`; thread from `x-codex-window-id`; metadata from `x-codex-turn-metadata` (JSON: `session_id`, `turn_id`, `agent_name`, …).
  - `plugins/agent-generic`: no session ID (GitHub Copilot CLI, Open WebUI, curl): groups requests into an audit session by API token and a 30-minute idle gap.
- Headers verified on 2026-11-25 against Claude Code, OpenCode 1.19.6, Codex CLI 0.172.0 and GitHub Copilot CLI 1.0.115 (the last sends no session ID, neither in a header nor in the body).

### What is recorded

- Only inference requests (OpenAI chat completions, OpenAI Responses, Anthropic messages); not model lists, token counting or probes.
- Per request, core metadata: user (or anonymous), API token name, time, routing strategy, LLM service, model, status, duration, token usage when the response reports it, agent support type, audit session ID, thread.
- The exact request body as received and the exact response body as returned (a streamed response as its complete SSE stream).
- Failed requests and requests the client aborts are recorded with what arrived until then and their status (error, aborted).
- The core copies the response while it streams to the client and writes the entry asynchronously after the response ends; the client never waits on the audit log.

### Threads: only the latest conversation is kept

Agents resend the whole conversation with every request, so only the latest request of a thread is kept.

- An audit session has one or more threads. A request belongs to the thread named by the `ThreadIdProvider`; without one, to the thread whose last request plus its answer its messages extend (message-prefix match, using the extractor at write time); otherwise it starts a new thread (after compaction, a subagent, a side call such as title generation).
- A request that continues a thread replaces the thread's stored request and response; earlier answers therefore remain only as the client resent them (e.g. without thinking blocks). The last answer of each thread is stored exactly as the model sent it.
- The extractor runs at write time only to assign the thread; its result is not stored. Display extracts again from the exact bodies, so a better plugin also improves old entries.
- Writes for the same audit session happen one after another (a lock per audit session around the asynchronous write only); forwarding and streaming never wait on it, so parallel subagents do not block each other. Different audit sessions are written in parallel.

### Storage

- `<data>/audit/<session-start-date>/<session-id>/session.json`: audit session metadata and the list of its requests (core metadata, no bodies).
- `<data>/audit/<session-start-date>/<session-id>/thread-<n>.json`: the thread's latest exact request and response.
- Each file is rewritten in full on every write (temporary file, then atomic rename). Directory and files are readable by the owner only, like `secrets/`.
- An index of audit sessions (for the list page) is rebuilt from these files when it is missing or does not match them.
- No hash chain.

### Administration

- Off by default; an admin switches it on and off on `/audit`.
- The audit sessions table filters by user, agent, active since and last active more than N days ago. Above it an admin exports (ZIP of the stored files) or deletes exactly the filtered audit sessions, deleting after a confirmation naming the filter and the count. Single requests cannot be deleted. There is no automatic retention.
- Switching the audit log on or off and each export and deletion are recorded as admin entries (who, when; for an export or deletion the filter and the count), shown on `/audit`.
- Backups leave the audit log out unless an admin turns on "include audit log" on the backup settings page.
- Viewing is not recorded.

### Pages

- `/audit`: list of audit sessions (agent, user, start, last activity, number of requests, model), filterable by user, agent and date. Admins see all, including anonymous router requests; other users see only their own (no switch, deletion or admin entries), linked from their account page.
- An audit session page: each thread as a chat thread (prompts, answers, tool calls and results folded), and per request its metadata and exact bodies, foldable beside it.

## Open, for later

- An admin setting for additional session ID headers.
- Recording who viewed an audit session.
