# myai-plugins-agent-codex

Bundled agent support `codex` (Codex CLI): recognizes the header `x-codex-turn-metadata` or an `originator` starting with `codex`, takes the audit session from `session-id` and the thread from `x-codex-window-id`, reads the conversation with `agent-support` and adds `turn`, `agent` and `sandbox mode` from `x-codex-turn-metadata` to its metadata.
