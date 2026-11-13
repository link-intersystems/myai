# 10 Api translation

Status: needs-triage
Blocked by: 09

Spec: [../spec.md](../spec.md)

## What

Translate between the Anthropic and OpenAI APIs in both directions when the target service does not speak the request's API, including streaming and tool calls (ADR 0004).

## Acceptance criteria

- [ ] Claude Code works against an OpenAI-only service through the router, including tool use.
- [ ] Streaming events are translated in order, tested against recorded responses of both APIs.
