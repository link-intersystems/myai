# 07 Image registry adapter

Status: ready-for-agent
Blocked by:

Spec: [../spec.md](../spec.md), "Registry access"; [research](../research/01-registry-tag-apis.md)

## What

An out port for listing a repository's tags with published date and digest, with a `*PortMock`, and its adapter in the new module `adapter/out/registry` on the JDK `HttpClient`: anonymous OCI token, paginated `tags/list`, digest by manifest `HEAD`, Docker Hub dates from the Hub API `tags`; ghcr.io without dates.

## Acceptance criteria

- [ ] Docker Hub (`ollama/ollama`, `library/...` for official images) and ghcr.io repositories are supported.
- [ ] Pagination by `Link` header is followed.
- [ ] 10 s timeout per request; unreachable, timeout and `429` (with `Retry-After`) are reported as distinct failures.
- [ ] Tests against a local stub HTTP server; no live registry needed.
- [ ] Module README; `server/app/README.md` notes that the app needs outbound HTTPS to Docker Hub and ghcr.io.
