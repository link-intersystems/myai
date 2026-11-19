# 02 Anthropic model list

Status: resolved
Blocked by: 01

Spec: [../spec.md](../spec.md), "Model list"

## What

For `RequestKind.MODELS` the router renders the model list in the active routing strategy's Router API mode (OpenAI without an active strategy): `InferenceJsonPort.modelList` takes the API; `JacksonInferenceJsonPortImplementor` adds the Anthropic list (`type`, `id`, `display_name` = id, fixed `created_at` `1970-01-01T00:00:00Z`, `has_more: false`, `first_id`, `last_id`). Paging query parameters are ignored.

## Acceptance criteria

- [x] OpenAI mode answers exactly today's list.
- [x] Anthropic mode answers the Anthropic list; an empty list has `first_id`/`last_id` `null`.
- [x] JSON adapter unit tests for both formats; application component test; boot test: an active strategy set to Anthropic makes `GET /router/v1/models` answer the Anthropic list.
