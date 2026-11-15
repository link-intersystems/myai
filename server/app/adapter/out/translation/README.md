# myai-adapter-out-translation

`ApiTranslationPort` with Jackson (ADR 0004): translates a request between the Anthropic Messages and the OpenAI Chat Completions API and the answer back, when the routed-to LLM service does not speak the client's API.

- Request: model, max tokens, temperature, top p, stop sequences, stream (+ usage in OpenAI streams), system prompt, text and image parts, tool definitions, tool choice, assistant tool calls and tool results (Anthropic `tool_result` blocks ↔ OpenAI `tool` messages). Thinking blocks are dropped.
- Answer: JSON messages and completions with text, tool calls, stop reason and usage; streams event by event (OpenAI chunks ↔ Anthropic `message_start` / `content_block_*` / `message_delta` / `message_stop`), including tool-call argument deltas, even when lines arrive in pieces; errors in the client's error format.
