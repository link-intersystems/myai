# 07 Image registry adapter

Status: ready-for-agent
Blocked by:

Spec: [../spec.md](../spec.md), "Registry access"; [research](../research/01-registry-tag-apis.md)

## What

An out port for listing a repository's tags with published date and digest, with a `*PortMock`, and its adapter in the new module `adapter/out/registry` on the JDK `HttpClient`: anonymous OCI token, paginated `tags/list`, digest by manifest `HEAD`, Docker Hub dates from the Hub API `tags`; ghcr.io without dates.

## Acceptance criteria

- [x] Docker Hub (`ollama/ollama`, `library/...` for official images) and ghcr.io repositories are supported.
- [x] Pagination by `Link` header is followed.
- [x] 10 s timeout per request; unreachable, timeout and `429` (with `Retry-After`) are reported as distinct failures.
- [x] Tests against a local stub HTTP server; no live registry needed.
- [x] Module README; `server/app/README.md` notes that the app needs outbound HTTPS to Docker Hub and ghcr.io.

## Comments

Implemented: domain `image` (`ImageReference` with Docker Hub defaults, `ImageRepository`, `ImageDigest`, `RegistryTag`); `ImageRegistryPort` with `tags(repository)` (names, optional published date) and `digest(repository, tag)` (a separate manifest `HEAD`, so a listing costs no request per tag), failures `RegistryTimeoutException`, `RegistryUnreachableException`, `RegistryRateLimitedException` (`retryAt`), `RegistryRejectedException`; `ImageRegistryPortMock` (counts tag requests per repository for 08); module `adapter/out/registry` with stub-server integration test. Not wired in `boot` yet: 08 is its first user. `./gradlew build` passes.
