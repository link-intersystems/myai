---
status: accepted
---

# The router translates between the Anthropic and OpenAI APIs

The router accepts both Anthropic- and OpenAI-compatible requests, while an LLM service may speak only one of the two (Strata and many external services speak only OpenAI). We decided that the core translates a request and its response, including streaming and tool calls, when the routed-to LLM service does not speak the request's API, so that any route may target any LLM service. We chose this over rejecting such routes because which clients (Claude Code, Open WebUI, …) can use which LLM services should not depend on the API each service happens to speak.

## Consequences

- The translation, especially of streamed responses and tool calls, is a large and subtle part of the core and needs its own thorough tests against both APIs.
- Features that exist in only one API are lost or approximated in translation.
