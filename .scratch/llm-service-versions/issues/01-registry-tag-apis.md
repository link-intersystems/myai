# How do Docker Hub and ghcr.io expose an image's tags, publish dates and digests anonymously?

Type: research
Status: resolved
Blocked by:
Parent: [LLM service image versions](../map.md)

## Question

For public images on Docker Hub and ghcr.io, accessed without credentials:

- How does a client list all tags (endpoints, auth-token flow, pagination)?
- Which API gives each tag's published or last-pushed date, and the digest of each tag, including multi-arch manifest lists?
- What rate limits apply to anonymous requests?
- On the Docker Engine API side: how does the core get the repo digest of a local image (e.g. `RepoDigests` via image inspect)?

Use the examples `ollama/ollama`, `ghcr.io/open-webui/open-webui` and `searxng/searxng`.

## Answer

Both registries list tags and digests anonymously through the OCI registry API: token from the `WWW-Authenticate` realm, `tags/list` paginated by `Link`/`n`+`last`, and a manifest `HEAD` whose `Docker-Content-Digest` is the index digest. Only Docker Hub has per-tag push dates anonymously (Hub API `tags`: `tag_last_pushed`, per-platform `images[].digest`). For ghcr.io, GitHub's Packages API has dates but needs a `read:packages` token, so the anonymous fallback is the image build date (`created`), or no date. Docker Hub anonymous: 100 manifest GETs per 6 h per IP (HEAD doesn't count), and the Hub API has an unpublished per-minute limit. ghcr.io publishes no limit. The local digest comes from image inspect `RepoDigests`, which the socket-proxy already allows. Live calls were not tested (firewall). Details: [research/01-registry-tag-apis.md](../research/01-registry-tag-apis.md).
