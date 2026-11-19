# 03 Error formats follow the Router API mode

Status: ready-for-agent
Blocked by: 01

Spec: [../spec.md](../spec.md), "Errors"

## What

The router's own errors use the request's API for messages (Anthropic) and chat completions (OpenAI), and the active routing strategy's Router API mode (OpenAI without one) for every other request (model list, unknown paths): `ApiFlavors` gives the mode for `MODELS`/`OTHER`, `InferenceJsonPort.error` renders by API instead of `RequestKind`. `ApiTokenFilter` follows the same rules instead of always answering Anthropic-shaped. Responses of LLM services forwarded for unknown paths pass through unchanged.

## Acceptance criteria

- [ ] Messages errors are Anthropic-shaped and chat completions errors OpenAI-shaped in both modes, including the missing/invalid API token rejection.
- [ ] Model list and unknown-path errors (e.g. no active routing strategy, missing API token) follow the active strategy's mode, OpenAI without one.
- [ ] JSON adapter and application component tests per kind and mode; web test for `ApiTokenFilter`; the `adapter/in/web` README stays accurate.
