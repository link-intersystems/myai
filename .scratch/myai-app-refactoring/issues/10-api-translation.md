# 10 Api translation

Status: needs-triage
Blocked by: 09

Spec: [../spec.md](../spec.md)

## What

Translate between the Anthropic and OpenAI APIs in both directions when the target service does not speak the request's API, including streaming and tool calls (ADR 0004).

## Acceptance criteria

- [ ] Claude Code works against an OpenAI-only service through the router, including tool use.
- [x] Streaming events are translated in order, tested against recorded responses of both APIs.

## Comments

- Implemented: `LlmServiceType.apis()` (Ollama: both; Strata, OpenAI-compatible: OpenAI), `ApiTranslationPort` with adapter `adapter/out/translation` (requests both ways, JSON answers, streams, errors), used by the router for `/v1/messages` ↔ `/v1/chat/completions` when the service lacks the client's API; also for passthrough, so Claude Code works through passthrough to Strata. Untranslatable bodies get a 400.
- Tested with hand-written recordings of both APIs (tool calls with split arguments, lines split across chunks, missing `[DONE]`) and end to end through the app with a fake OpenAI stream. Not yet run with Claude Code against a real OpenAI-only service: the first criterion needs that check on the myai server (Strata).
- Not translated: Anthropic thinking blocks and OpenAI `reasoning_content`, `n` > 1, logprobs, `/v1/models` formats.
