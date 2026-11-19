# 02 Anthropic model list

Status: ready-for-agent
Blocked by: 01

Spec: [../spec.md](../spec.md), "Model list"

## What

For `RequestKind.MODELS` the router renders the model list in the Router API mode's format: `InferenceJsonPort.modelList` takes the API; `JacksonInferenceJsonPortImplementor` adds the Anthropic list (`type`, `id`, `display_name` = id, fixed `created_at` `1970-01-01T00:00:00Z`, `has_more: false`, `first_id`, `last_id`). Paging query parameters are ignored.

## Acceptance criteria

- [ ] OpenAI mode answers exactly today's list.
- [ ] Anthropic mode answers the Anthropic list; an empty list has `first_id`/`last_id` `null`.
- [ ] JSON adapter unit tests for both formats; application component test; boot test: admin switches to Anthropic, `GET /router/v1/models` answers the Anthropic list.
