# 09 Router endpoint

Status: needs-triage
Blocked by: 02, 04

Spec: [../spec.md](../spec.md)

## What

Router endpoint in the core: Anthropic `/v1/messages`, OpenAI `/v1/chat/completions` and `/v1/models`, any other path for passthrough. Executes the active routing strategy's `RoutingDecision`: forwarding with credentials, model rewrite, streaming; errors for stopped or deleted services; rejects all requests when no routing strategy is available.

## Acceptance criteria

- [x] A fake strategy's `RouteTo` streams a response from a fake service.
- [x] A route to a stopped service returns a clear error.
- [x] With the active strategy's plugin deleted, every request is rejected.

## Comments

- Implemented in `server/app/`: plugin API `RoutingStrategyType` / `RoutingStrategy` / `RoutingDecision` (RouteTo, ForwardUnchanged, ListModels, Reject) / `InferenceRequest` / `RoutingContext`; `RouteRequestPort` with `ServiceEndpoints` (where a service is reachable, with its credentials); adapters `adapter/out/json` (Jackson) and `JdkForwardingPortImplementor` (streaming); router settings in `router.json`; web `/router/**` and the page `/routing` (activate a strategy; settings pages per strategy come with issue 11).
- The endpoint is under `/router/` so passthrough can forward any path and it never collides with UI paths; nginx mapping in issue 13.
- Forwarded client headers: content-type, accept, anthropic-version, anthropic-beta, openai-organization, openai-project, user-agent; then the service's credentials. No translation yet: a request goes out in the client's API (issue 10).
- `RoutingContext.models()` (router model calls) comes with payload-based routing (issue 11).
