# How do registries accept a user name and token, and how does a Docker pull get them?

Type: research
Status: resolved
Blocked by:
Parent: [Registry credentials](../map.md)

## Question

For a user name plus password or access token (PAT):

- **OCI registry API** (ghcr.io and generic registries such as Harbor, GitLab, `registry:2`): how does a client authenticate on a `401` with a `Bearer` challenge (token request to the realm with Basic auth, scopes) and on a `Basic` challenge? What answer tells a rejected login apart from a missing permission?
- **Docker Hub**: the update check lists tags through the Hub API (`hub.docker.com/v2/namespaces/{ns}/repositories/{name}/tags`) and reads digests through `registry-1.docker.io`. How does each accept a user name plus PAT (e.g. `POST /v2/auth/token`, `/v2/users/login`, `auth.docker.io` with Basic auth)? Do private repositories and the higher pull limits need both?
- **Testing a credential on save**: which request proves a login works without naming a repository (e.g. `GET /v2/` with the token, a token request without scope), per registry kind?
- **Docker pull**: how does docker-java's `pullImageCmd(...).withAuthConfig(...)` send the credential (`X-Registry-Auth`), which `AuthConfig` fields and `serverAddress` form Docker Hub and other registries need, and does the socket proxy (`docker-proxy`, `server/compose.yaml`) pass that header through unchanged?
- **Registry names**: which host names denote Docker Hub (`docker.io`, `index.docker.io`, `registry-1.docker.io`, no host), so one credential covers them all?

Record the findings in `.scratch/registry-credentials/research/01-registry-authentication.md`, with sources.

## Answer

- Registry API: on a `Bearer` challenge, `GET <realm>?service=…&scope=…` with Basic `user:PAT`, then retry with `Bearer`. On a `Basic` challenge, send Basic on every request. A bad login is a `401` from the token endpoint (or a repeated `401` with Basic). Missing permission comes after a `200` token: `401 error="insufficient_scope"`, `403 DENIED` or `404`, depending on the registry. ghcr.io accepts only classic PATs with `read:packages`.
- Docker Hub has two separate auth systems. The registry uses `auth.docker.io` with Basic `user:PAT`. The Hub API uses `POST hub.docker.com/v2/auth/token` `{identifier, secret}` → `access_token` (10 min); `/v2/users/login` is deprecated. Private repositories need both, plus a PAT with "Repo Read-only" (the default is public-only). Higher pull limits (200 or unlimited) depend only on the registry side and are counted on manifest GET.
- Credential test: do what `docker login` does. `GET /v2/` → token request without `scope` → `GET /v2/` with Bearer = `200`. For the Hub API, `POST /v2/auth/token`. This proves the login, not per-repository access.
- Docker pull: docker-java sends `X-Registry-Auth` (base64url JSON). Set `username`, `password`=PAT and `serveraddress`=the image's registry host. docker-java defaults `serveraddress` to `https://index.docker.io/v1/`, and the containerd image store (default in Engine 29+) drops credentials whose host doesn't match. The daemon ignores an invalid header silently. socket-proxy 1.13.1 forwards headers unchanged and already allows `/images/create`.
- Docker Hub names: no host, `docker.io`, `index.docker.io`, `registry-1.docker.io`, `https://index.docker.io/v1/`. myai must normalize `registry-1.docker.io` itself.

Findings: [research/01-registry-authentication.md](../research/01-registry-authentication.md)
