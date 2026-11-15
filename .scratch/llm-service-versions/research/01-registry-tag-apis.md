# Registry tag APIs: tags, publish dates and digests without credentials

Research for [issue 01](../issues/01-registry-tag-apis.md), 2026-11-15.

Method: primary sources read from their source repositories (shallow clones from github.com): Docker docs, OCI specs, moby, GitHub docs and GitHub's OpenAPI description. **Not tested live**: the sandbox firewall blocks `hub.docker.com`, `registry-1.docker.io`, `auth.docker.io` and `ghcr.io` (approval pending), so no request was sent to them. Facts marked **[unverified]** are widely known behaviour that the sources cited here do not state. Check them with one curl each before implementation.

## Sources

- Docker Hub API OpenAPI: https://github.com/docker/docs/blob/553482ce632f00c6e7faabab863422b4916e7c18/content/reference/api/hub/latest.yaml (operations `ListRepositoryTags`, `GetRepositoryTag`; schemas `tag`, `image`, `page`, `paginated_tags`; tag `rate-limiting`). Rendered: https://docs.docker.com/reference/api/hub/latest/
- Docker Hub usage and limits: https://github.com/docker/docs/blob/553482ce632f00c6e7faabab863422b4916e7c18/content/manuals/docker-hub/usage/_index.md and `pulls.md` in the same folder. Rendered: https://docs.docker.com/docker-hub/usage/ and https://docs.docker.com/docker-hub/usage/pulls/
- Docker registry API + token auth: same commit, `content/reference/api/registry/latest.yaml` and `auth.md`. Rendered: https://docs.docker.com/reference/api/registry/latest/ and https://docs.docker.com/reference/api/registry/auth/
- OCI Distribution Spec: https://github.com/opencontainers/distribution-spec/blob/97274622c11112caa21efb8c52acca3c6b8fa7f1/spec.md
- OCI Image Spec (`config.md`, `annotations.md`): https://github.com/opencontainers/image-spec/tree/4feed4a6674e59d301b9294f187ac46acb2de99f
- Docker Engine API 1.57: https://github.com/moby/moby/blob/06db1734267bf7770914b417bff6556d835bf8cc/api/openapi.yaml (`ImageInspect`, `DistributionInspect`)
- GitHub docs: https://github.com/github/docs/tree/d59b2631959db46d71ca5f7748ec04311c6d0870 (`data/reusables/package_registry/visibility-and-access-permissions.md`, `container-registry-benefits.md`, `content/rest/packages/packages.md`, `data/reusables/rest-api/primary-rate-limit-unauthenticated-users.md`)
- GitHub REST OpenAPI: https://github.com/github/rest-api-description/blob/2a33d9cc5d1dc6ca603b908e0796454af88c1999/descriptions/api.github.com/api.github.com.yaml (`/orgs/{org}/packages/{package_type}/{package_name}/versions`, schema `package-version`)
- myai: `server/compose.yaml` (socket-proxy allow-list), `server/app/adapter/out/docker/README.md`

## Two kinds of API

1. **Registry API** (OCI Distribution, `/v2/<name>/...`), the same on both registries: tags (names only), manifests and digests. It has **no dates**.
2. **Vendor API**: Docker Hub API (`hub.docker.com/v2/namespaces/...`) has tags with dates and per-platform digests. GitHub's Packages REST API has versions with dates, but **only with a token** (see ghcr.io).

## Registry API (both registries)

- **Token flow** (Docker `auth.md`): a request without a token gets `401` with `WWW-Authenticate: Bearer realm="…",service="…",scope="repository:<name>:pull"`. The client sends `GET <realm>?service=<service>&scope=<scope>` (no credentials for anonymous), gets JSON `token` (also as `access_token`) and `expires_in` (seconds, "when omitted, this defaults to 60 seconds"), then retries with `Authorization: Bearer <token>`. Read realm and service from the challenge; don't hard-code them.
  - Docker Hub: realm `https://auth.docker.io/token`, service `registry.docker.io`, registry host `registry-1.docker.io` (Docker `pulls.md` and registry API examples). Official images have the `library/` prefix (`library/ubuntu`). `ollama/ollama` and `searxng/searxng` are used as they are.
  - ghcr.io: "public packages allow anonymous access and can be pulled without authentication" (GitHub `visibility-and-access-permissions.md`). Realm `https://ghcr.io/token`, service `ghcr.io` **[unverified]**. Name `open-webui/open-webui`.
- **Tag list** (OCI spec, end-8a/8b): `GET /v2/<name>/tags/list` returns `{"name":…, "tags":[…]}` in lexical order. Pagination: `?n=<int>&last=<tag>`. Follow a `Link: <…>; rel="next"` header when there is one ("clients should prefer the `Link` header over using the `last` parameter"). The response has tag names only: no dates, no digests.
- **Digest of a tag** (OCI spec, end-3): `HEAD /v2/<name>/manifests/<tag>` with an `Accept` header listing the index and manifest types (`application/vnd.oci.image.index.v1+json`, `application/vnd.docker.distribution.manifest.list.v2+json`, `application/vnd.oci.image.manifest.v1+json`, `application/vnd.docker.distribution.manifest.v2+json`). The digest is in the `Docker-Content-Digest` header. For a multi-arch tag this is the digest of the **index / manifest list**. `GET` returns the body; for an index, `manifests[]` gives the per-platform digests and `platform` (Docker registry API "Pulling Images").
- **Dates through the registry API** (OCI Image Spec): the only dates are the **build** time, not the push time. They are the config blob's optional `created` field and the optional annotation `org.opencontainers.image.created`, which some images set on the manifest/index. Reading them takes manifest (+ platform manifest) + config blob, 2 to 3 requests per tag.

## Docker Hub API (anonymous, public repos)

- `GET https://hub.docker.com/v2/namespaces/{namespace}/repositories/{repository}/tags?page=<n>&page_size=<n>` (`ListRepositoryTags`). `page` starts at 1, and `page_size` defaults to 10 (the spec gives no maximum; 100 **[unverified]**). The response is `{count, next, previous, results[]}`; follow `next` until it is `null`. Single tag: `…/tags/{tag}` (`GetRepositoryTag`).
- The spec marks these operations `bearerAuth`. That they answer anonymously for public repositories is **[unverified]** for the tag endpoints; the spec says that only for the repository endpoints ("Public repositories are accessible to everyone"). It is common practice and used by Docker's own Hub UI.
- Per tag (schema `tag`): `name`, `last_updated`, **`tag_last_pushed`** (datetime of last push), `tag_last_pulled`, `tag_status`, `full_size`, `images[]`. Per `images[]` entry (schema `image`): `architecture`, `os`, `variant`, **`digest`** (of the platform manifest), `size`, `status`, `last_pushed`, `last_pulled`.
- The schema has no tag-level digest of the manifest list. A top-level `digest`/`media_type` that real responses carry is **[unverified]** and undocumented. For floating-tag comparison, use the registry `HEAD` (above).
- The spec gives no sort parameter for tags (the repository list has `ordering`). Results come newest-pushed first **[unverified]**.

## ghcr.io

- Tags and digests: only through the registry API above, anonymously.
- Publish dates: the GitHub REST endpoint `GET /orgs/{org}/packages/container/{package}/versions` (schema `package-version`) has `name` (the digest), `created_at`, `updated_at` and `metadata.container.tags[]`. But "To use the REST API to manage GitHub Packages, you must authenticate using a personal access token (classic)… must include the `read:packages` scope" (`rest/packages/packages.md`, and the endpoint description). **Not anonymous.**
- So without credentials, ghcr.io has **no push date per tag**. The fallback is the build date from the config `created` field or the `org.opencontainers.image.created` annotation (2 to 3 requests per tag), or no date shown.

## Rate limits (anonymous)

- **Docker Hub pulls**: 100 per 6 hours per IPv4 address or IPv6 /64 (`usage/_index.md`, `pulls.md`). A pull is counted on manifest **GET**. "Using GET emulates a real pull and counts towards the limit. Using HEAD won't." "Version checks do not count." A multi-arch pull counts once per architecture. Headers on GET and HEAD: `ratelimit-limit: 100;w=21600`, `ratelimit-remaining`, `docker-ratelimit-source`. Over the limit you get `429` with a "You have reached your pull rate limit" body. The docs don't say whether token requests and `tags/list` count; they are not manifest GETs.
- **Docker Hub API** (hub.docker.com): a per-minute limit, number unpublished. Headers `X-RateLimit-Limit`, `X-RateLimit-Remaining`, `X-RateLimit-Reset`; `429` + `Retry-After` when hit (Hub API `rate-limiting`).
- **Docker Hub abuse limit**: applies to all Hub requests (web, API, pulls), per IPv4 or IPv6 /64, "in the order of thousands of requests per minute", plain `429` (`usage/_index.md`).
- **ghcr.io**: no anonymous rate limit is published in GitHub's docs (searched the `packages` content and reusables). The GitHub REST limit of 60 requests/hour unauthenticated is for `api.github.com` and doesn't matter here, since the packages endpoints need a token anyway.
- Consequence: a daily check uses `tags/list` + one manifest `HEAD` per floating tag, which costs no Hub pulls. Opening the dialog adds one paginated Hub API listing (Docker Hub) or one `tags/list` (ghcr.io).

## Docker Engine side: digest of the running image

- `GET /containers/{id}/json` → `Image` (image ID). `GET /images/{name}/json` (`ImageInspect`) → `RepoDigests`: "List of content-addressable digests of locally available image manifests that the image is referenced from… usually only available if the image was either pulled from a registry, or … pushed". Entries look like `ollama/ollama@sha256:…`. For a multi-arch pull, the entry is the index digest, the same value as the registry `HEAD` `Docker-Content-Digest` **[unverified]** (standard Docker behaviour).
- An image built locally or loaded without a pull has empty `RepoDigests`. Then the service can't be compared, so it is never marked updateable.
- `ImageInspect` also has `Descriptor` (OCI descriptor of the index/manifest list), but only with the containerd image store and marked experimental.
- `GET /distribution/{name}/json` (`DistributionInspect`) makes the daemon ask the registry for the digest. It would need a new socket-proxy allow-list entry and goes through the daemon's anonymous auth, so it is not needed.
- **Allow-list**: `server/compose.yaml` already allows `GET …/containers/<id>/json` and `GET …/images/[^?]+/json`, and the docker adapter README lists "inspect image". No new Docker API call is needed.
