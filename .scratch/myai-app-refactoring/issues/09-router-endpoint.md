# 09 Router endpoint

Status: needs-triage
Blocked by: 02, 04

Spec: [../spec.md](../spec.md)

## What

Router endpoint in the core: Anthropic `/v1/messages`, OpenAI `/v1/chat/completions` and `/v1/models`, any other path for passthrough. Executes the active routing strategy's `RoutingDecision`: forwarding with credentials, model rewrite, streaming; errors for stopped or deleted services; rejects all requests when no routing strategy is available.

## Acceptance criteria

- [ ] A fake strategy's `RouteTo` streams a response from a fake service.
- [ ] A route to a stopped service returns a clear error.
- [ ] With the active strategy's plugin deleted, every request is rejected.
