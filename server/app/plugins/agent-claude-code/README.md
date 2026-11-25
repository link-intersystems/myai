# myai-plugins-agent-claude-code

Bundled agent support `claude-code` (Claude Code): recognizes the header `X-Claude-Code-Session-Id` or a `User-Agent` starting with `claude-cli/`, takes the audit session from that header and reads the conversation with `agent-support`. Threads (subagents, compaction, side calls) are found by the core's message-prefix matching.
