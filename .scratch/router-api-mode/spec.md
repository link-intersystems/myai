# Spec: Router API mode

Terms: **Router API mode**, **Router configuration**, **Router**, **Routing strategy** (`GLOSSARY.md`).

## Goal

Each routing strategy tells the router, while it is active, whether to answer in OpenAI's or Anthropic's format on the requests whose path does not say which API the client uses: the model list (`GET /router/v1/models`, the same path in both APIs) and the router's own errors for any request that is neither messages nor chat completions. Today these always answer in OpenAI's format, so an Anthropic client (e.g. Claude Code) gets an OpenAI-shaped model list.

## Behaviour

### The setting

- Every routing strategy has its own Router API mode: **OpenAI** or **Anthropic**, **OpenAI by default** (today's behaviour). New strategies and stored strategies without the setting are OpenAI. The active strategy's mode applies; with no active strategy (or its plugin gone) the router answers in OpenAI's format.
- It is set beside the strategy's name on `/routing/<id>` by whoever may edit the strategy (any logged-in user). The core renders and saves it for every strategy type; plugins do not see it. A submitted form without the field keeps the strategy's mode.
- It is a fixed choice: the router does not detect the API per request (no `anthropic-version` header sniffing).
- Backup and restore carry it with each routing strategy.
- It needs no separate on/off switch: OpenAI is the "off" state.

### Model list

- OpenAI mode, unchanged:
  `{"object":"list","data":[{"id":"<model>","object":"model","owned_by":"myai"}]}`
- Anthropic mode:
  ```json
  {
    "data": [
      {"type": "model", "id": "<model>", "display_name": "<model>", "created_at": "1970-01-01T00:00:00Z"}
    ],
    "has_more": false,
    "first_id": "<first model or null>",
    "last_id": "<last model or null>"
  }
  ```
  `display_name` is the model id; `created_at` is a fixed timestamp (the router knows no creation date). No paging: all models in one page, `has_more` always `false`. Query parameters such as `limit`, `before_id`, `after_id` are ignored.

### Errors

- Requests for messages answer errors in Anthropic's format and chat completions in OpenAI's format, as today, whatever the mode.
- This includes the rejection of a missing or invalid API token, which today is always Anthropic-shaped.
- Every other request (model list, unknown paths) gets the router's own errors (no active routing strategy, service deactivated or unreachable, missing API token, …) in the mode's format:
  - OpenAI: `{"error":{"message":…,"type":…,"code":<status>}}` (today)
  - Anthropic: `{"type":"error","error":{"type":<anthropic type for the status>,"message":…}}`
- A request to an unknown path that is forwarded to an LLM service passes the service's own response through unchanged; the mode only shapes what the router itself answers.

## Where it lands (orientation, not prescription)

- `domain/routing/RoutingStrategyConfig`: the mode (`RouterApiMode`) per strategy.
- `adapter/out/file/JsonRouterSettingsRepositoryPortImplementor`, `adapter/out/json/BackupDocument`, `application/backup/RestoredRouting`: persist and restore it, defaulting to OpenAI.
- `application/router/RouteRequestPortImplementor` / `ApiFlavors`: for `MODELS` and `OTHER`, the API is the active strategy's mode (OpenAI without one) instead of none; `InferenceJsonPort.modelList` and `error` take the API to render.
- `adapter/out/json/JacksonInferenceJsonPortImplementor`: the Anthropic model list.
- `adapter/in/web` `routing-strategy.html` + `RoutingPageController`: the field beside the name.
- `adapter/in/web/ApiTokenFilter`: today it rejects a missing/invalid token always in Anthropic's format; it follows the error rules above instead (messages Anthropic, chat completions OpenAI, everything else the mode).

## Testing

- Unit: both model list formats (empty list: `first_id`/`last_id` `null`), both error formats per request kind and mode.
- Boot semi-integration (`RunningMyai`): a strategy set to Anthropic and activated makes `GET /router/v1/models` answer the Anthropic list; another strategy keeps OpenAI; a stored strategy without the setting answers OpenAI.

## Out of scope / later

- Richer Anthropic model fields (`max_input_tokens`, `max_tokens`, `line`, `lifecycle`, a real `display_name`/`created_at`): would come from the LLM services (e.g. Ollama's context length) and needs research into which fields Anthropic documents and clients read.
- Per-request detection or per-API-token mode; a server-wide mode.
- Anthropic paging of the model list.
