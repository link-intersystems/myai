# myai-plugins-agent-opencode

Bundled agent support `opencode` (OpenCode): recognizes the header `x-opencode-session-id` or a `User-Agent` starting with `opencode/`, takes the audit session from `x-opencode-session-id` (else `x-session-id`) and reads the conversation with `agent-support`.
