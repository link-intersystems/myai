# Registry authentication: user name + token for the registry API, the Docker Hub API and Docker pulls

Research for [issue 01](../issues/01-registry-authentication.md), 2026-11-15.

Method: primary sources read from their source repositories (shallow clones from github.com, commits under Sources). **Not tested live**: the sandbox firewall blocks `hub.docker.com`, `registry-1.docker.io`, `auth.docker.io`, `ghcr.io` and `docs.docker.com`, so no request was sent to a real registry. Facts marked **[unverified]** come from general knowledge, not from the sources cited here. Check each with one curl before implementation.

## 1. OCI registry API (ghcr.io, Harbor, GitLab, `registry:2`)

**Bearer challenge** (Docker `auth.md`; distribution `registry/auth/token`):

1. A request without a token gets `401` with `WWW-Authenticate: Bearer realm="…",service="…",scope="repository:<name>:pull"`. Read realm and service from the challenge; don't hard-code them.
2. The client sends `GET <realm>?service=<service>&scope=<scope>` **with `Authorization: Basic base64(user:token)`**. The scope parameter is repeated once per scope. Docker's own client adds `client_id` and `offline_token=true` (distribution `internal/client/auth/session.go`, `fetchTokenWithBasicAuth`, `req.SetBasicAuth`). Since Docker 1.11 the engine also speaks the OAuth2 form (`POST` to the realm with a refresh token). It uses that only when it already holds a refresh/identity token, so plain user + PAT means `GET` with Basic.
3. The answer is JSON `token` (or `access_token`), optional `expires_in` (default 60 s) and `issued_at`, and `refresh_token` only with `offline_token=true`. The client retries with `Authorization: Bearer <token>`.
4. The token server grants the **intersection** of the requested scope and what the user may do. "If the client only has a subset of the requested access **it must not be considered an error**" (`auth.md`). So a token request with valid credentials but no permission still returns `200`, with a token that has empty access.

**Basic challenge** (distribution `registry/auth/htpasswd`): `401` with `WWW-Authenticate: Basic realm="…"`. The client sends `Authorization: Basic …` on every registry request; there is no token step. In `registry:2`'s htpasswd mode a user is either authenticated or not, with no per-repository permissions.

**Telling a rejected login apart from a missing permission:**

| Answer | Meaning | Source |
|---|---|---|
| Token endpoint `401` | credentials invalid ("the token server should return a `401 Unauthorized` response indicating that the provided credentials are invalid") | Docker `auth.md` |
| Basic registry: `401` again after sending Basic | credentials invalid | distribution htpasswd `access.go` |
| Token `200`, then registry `401` with `WWW-Authenticate: Bearer …,error="insufficient_scope"` | authenticated, but no permission for this repository | distribution `token/accesscontroller.go` (`ErrInsufficientScope`) |
| Token `200`, then registry `401` with `error="invalid_token"` | token bad or expired (re-fetch) | same |
| Registry `403` with error code `DENIED` | "requested access to the resource is denied" | OCI spec code-12; distribution `api.md` "Access Denied" |
| Registry `404` `NAME_UNKNOWN` | repository unknown, or hidden from this user | OCI spec code-9 |
| `401` `UNAUTHORIZED` | "authentication required" | OCI spec code-11 |

So the reliable signal for a bad login is **the token endpoint's `401`** (or a repeated `401` on a Basic registry). After a successful token request, `401 insufficient_scope`, `403 DENIED` or `404` all mean "no access to this repository". Which one a registry sends is up to its implementation. That Docker Hub and ghcr.io answer a private repository you can't access with `401 UNAUTHORIZED` (Docker CLI: "repository does not exist or may require 'docker login'") or with `404`, rather than `403`, is **[unverified]**.

**ghcr.io specifics** (GitHub docs `packages-classic-pat-only.md`, `authenticate-to-container-registry-steps.md`): "only supports authentication using a personal access token (classic)", so **fine-grained PATs don't work**. Pulling needs the `read:packages` scope. Login is `docker login ghcr.io -u USERNAME` with the PAT as password. Realm `https://ghcr.io/token` and service `ghcr.io` are **[unverified]** (read them from the challenge anyway). Harbor (`/service/token`) and GitLab (`/jwt/auth`, PAT with `read_registry`) realms are **[unverified]**; the generic flow covers them.

## 2. Docker Hub: two separate auth systems

**Registry (`registry-1.docker.io`, digests, pulls):** the generic Bearer flow. The realm is `https://auth.docker.io/token`, service `registry.docker.io`. Credentials are Basic `user:PAT` (Docker `pulls.md`: `curl --user 'username:password' "https://auth.docker.io/token?service=registry.docker.io&scope=repository:…:pull"`; a PAT goes wherever the password goes, `personal-access-tokens.md`: "When the CLI asks for a password, paste the PAT").

**Hub API (`hub.docker.com/v2/...`, tag list with dates):** its own JWT. `POST https://hub.docker.com/v2/auth/token` with JSON `{"identifier":"<username>","secret":"<PAT or password>"}` returns `{"access_token":"…"}`, which "expires in 10 minutes". Send it as `Authorization: Bearer …`; a wrong secret gets `401` (Hub OpenAPI `AuthCreateAccessToken`). `POST /v2/users/login` (`{username,password}` → `{token}`) is marked **`deprecated: true`**, so use `/v2/auth/token`. `ListRepositoryTags` is `bearerAuth` and answers `403` (`"permission denied"`) or `404`. No source says that an `auth.docker.io` registry token is accepted by the Hub API, or the other way round, so treat them as separate. **[unverified]** that they are incompatible.

**PAT permissions** (`access-tokens/reference.md`, `personal-access-tokens.md`): the default is **"Repo Public Read-only"** (public repositories only). Private repositories need **"Repo Read-only"** ("pull images from public repositories and from private repositories you have access to").

**Do private repositories and the higher limits need both?**
- **Private repository:** yes, both. The Hub API token lists the tags, and the `auth.docker.io` token reads the digests and pulls.
- **Pull limit:** only the registry side counts. Limits are per 6 h: unauthenticated 100 per IPv4 address or IPv6 /64, Personal (authenticated) 200, Pro/Team/Business unlimited (`docker-hub/usage/_index.md`, `pulls.md`). A pull counts on manifest `GET`, not on `HEAD`. So the update check (HEAD) costs nothing; the authenticated **docker pull** is what raises the limit. The Hub API has its own per-minute limit, whose figure is unpublished. The docs don't say whether authentication raises it.

## 3. Testing a credential on save, without naming a repository

Docker's own `docker login` (moby `daemon/pkg/registry/auth.go`, `loginV2`) does exactly this: `GET <registry>/v2/`. On the `401` challenge it runs the token handler with **no scopes** (`Scopes: nil`, `OfflineAccess: true`) or Basic, and retries `/v2/`. **`200` = login OK**; anything else is "login attempt … failed with status". The distribution spec says the base route is meant "to validate registry authentication" (`api.md` "Base"). The OCI spec allows it ("MAY be used for authentication/authorization purposes"). The token spec explicitly allows an empty scope ("The scope field may be empty").

| Registry kind | Request | OK | Rejected |
|---|---|---|---|
| Bearer registry (ghcr.io, Harbor, GitLab, Docker Hub registry) | `GET /v2/` → challenge → `GET <realm>?service=<service>` with Basic, no `scope` → `GET /v2/` with Bearer | token `200` and `/v2/` `200` | token endpoint `401` |
| Basic registry (`registry:2` htpasswd) | `GET /v2/` with Basic | `200` | `401` |
| Docker Hub API | `POST hub.docker.com/v2/auth/token` `{identifier, secret}` | `200` + `access_token` | `401` |

Limits of the test: it proves the login, **not** the permission on a particular (private) repository. For Docker Hub, it doesn't show whether the PAT has "Repo Read-only" rather than the default public-only scope. That only shows up as `401/403/404` on the actual repository (sections 1 and 2). Testing a Docker Hub credential fully means both the `auth.docker.io` token and the Hub API token.

## 4. Docker pull through docker-java and the socket proxy

**Engine API** (moby `api/openapi.yaml`, section Authentication; `POST /images/create`): the credential goes in the header **`X-Registry-Auth`**, base64url-encoded JSON `{"username","password","serveraddress"}` ("`serveraddress` is a domain/IP without a protocol"), or `{"identitytoken"}`. The daemon decodes it and **silently ignores an undecodable header**: "For a pull it is not an error if no auth was given. Ignore invalid AuthConfig", so it pulls anonymously (`daemon/server/router/image/image_routes.go`). A broken header therefore only shows up as a `401`/not-found from the registry.

**docker-java 3.7.1** (the version in `adapter/out/docker/build.gradle.kts`):
- `PullImageCmdExec` → `resourceWithOptionalAuthConfig` → `request.header("X-Registry-Auth", registryAuth(authConfig))`. `registryAuth` is `BaseEncoding.base64Url()` of the Jackson JSON of `AuthConfig` (`AbstrDockerCmdExec`). No header is sent when the config is `null`.
- `AuthConfig` JSON fields: `username`, `password` (the PAT), `email`, `serveraddress` (Java: `withRegistryAddress`, **default `"https://index.docker.io/v1/"`**), `auth`, `registrytoken`, `identitytoken`, `stackOrchestrator`. Nulls are serialized as `null`, which Go treats as empty.
- `docker.pullImageCmd(image)` already sets `dockerClientConfig.effectiveAuthConfig(image)`: the config's `AuthConfig`, otherwise the entry from `~/.docker/config.json`. `.withAuthConfig(...)` replaces it.

**Which `serveraddress`?** It depends on the daemon's image store:
- **containerd image store** (default for fresh installs of Docker Engine 29.0+, Docker `engine/storage/containerd.md`): `authorizerFromAuthConfig` (moby `daemon/containerd/resolver.go`) strips the scheme and path from `serveraddress`. It maps `index.docker.io`/`docker.io` to `registry-1.docker.io` and, if that host differs from the registry being contacted, **drops the credentials** (log "Host doesn't match"). An empty `serveraddress` falls back to the image reference's domain. So for ghcr.io the docker-java default `https://index.docker.io/v1/` would silently send **no credential**. Set `serveraddress` to the registry host (`ghcr.io`, `harbor.example.com:5000`). For Docker Hub, `docker.io`, `index.docker.io` and `https://index.docker.io/v1/` all work.
- **Legacy graph-driver store** (`daemon/internal/distribution`): `NewStaticCredentialStore` returns the username/password for any host; `serveraddress` isn't used.
- Rule that works for both: `username` + `password` = PAT, `serveraddress` = the registry host of the image (Docker Hub: `docker.io` or `https://index.docker.io/v1/`).

**Socket proxy** (`wollomatic/socket-proxy` tag `1.13.1`, the image in `server/compose.yaml`): `handleHTTPRequest` checks only the client IP, the method, `r.URL.Path` against the allow regex and (if configured) bind mounts, then calls `httputil.NewSingleHostReverseProxy(...).ServeHTTP`. There's no header rewriting anywhere. Go's ReverseProxy strips only hop-by-hop headers, so **`X-Registry-Auth` is passed through unchanged**. `POST /images/create` is already on the allow-list; the query string (`fromImage`, `tag`) isn't matched. That ReverseProxy forwards non-hop-by-hop headers is standard Go `net/http/httputil` behaviour, not re-read here.

## 5. Registry names for Docker Hub

- `distribution/reference` `normalize.go`: no host (`ubuntu`, `ollama/ollama`) → `docker.io` (with `library/` for single-element names). `index.docker.io/x` → `docker.io/x` ("canonicalize the Docker Hub and legacy 'Docker Index' domains"). `registry-1.docker.io` is **not** normalized there: `registry-1.docker.io/ollama/ollama` stays a separate domain.
- moby `daemon/pkg/registry/config.go`: `IndexName = "docker.io"`, `IndexHostname = "index.docker.io"`, `DefaultRegistryHost = "registry-1.docker.io"` (used for pulls), `IndexServer = "https://index.docker.io/v1/"` (the key Docker stores Hub credentials under, `getAuthConfigKey`). `normalizeIndexName` maps only `index.docker.io` → `docker.io`, with a TODO for `registry-1.docker.io` and `https://index.docker.io/v1/`.
- So one Docker Hub credential should be matched for **no host, `docker.io`, `index.docker.io`, `registry-1.docker.io` and `https://index.docker.io/v1/`**. myai should normalize all five itself (as `PublicRegistryAddresses` already does for the addresses) and not rely on the daemon to do it for `registry-1.docker.io`. The Hub API host `hub.docker.com` uses the same credential, through the separate token from section 2.

## Left open / to check live

- What Docker Hub and ghcr.io return for an existing private repository without access (`401` vs `404`), and for a wrong PAT on `auth.docker.io` and `ghcr.io/token` (expected `401`).
- Whether `GET /v2/` with an unscoped token returns `200` on `registry-1.docker.io` and `ghcr.io` (Docker login relies on it, so very likely).
- Whether an authenticated Hub API call gets a higher per-minute limit.
- Which image store the myai server's Docker daemon uses (`docker info` → `Storage Driver` / `driver-type`); it decides whether a wrong `serveraddress` drops the credential.

## Sources

- Docker docs @ `553482ce632f00c6e7faabab863422b4916e7c18` (https://github.com/docker/docs): `content/reference/api/registry/auth.md` (https://docs.docker.com/reference/api/registry/auth/); `content/reference/api/hub/latest.yaml` (tags `authentication`, `access-tokens`; operations `AuthCreateAccessToken`, `PostUsersLogin`, `ListRepositoryTags`; schema `AuthCreateTokenResponse`) (https://docs.docker.com/reference/api/hub/latest/); `content/manuals/docker-hub/usage/_index.md`, `pulls.md`; `content/manuals/security/access-tokens/personal-access-tokens.md`, `reference.md`; `content/manuals/engine/storage/containerd.md`.
- OCI Distribution Spec @ `97274622c11112caa21efb8c52acca3c6b8fa7f1`, `spec.md` ("Determining Support", end-1, error codes code-9/11/12): https://github.com/opencontainers/distribution-spec/blob/97274622c11112caa21efb8c52acca3c6b8fa7f1/spec.md
- distribution/distribution @ `12fc724bc9168e563786efdd38727325a7c17b36`: `docs/content/spec/api.md` ("API Version Check", "Base", error codes, "Access Denied"), `docs/content/spec/auth/token.md`, `registry/auth/token/accesscontroller.go`, `registry/auth/htpasswd/access.go`, `registry/handlers/app.go`, `internal/client/auth/session.go`.
- distribution/reference @ `0965666a6ade2e06035fe352e38344be1e68951a`, `normalize.go`.
- moby/moby @ `06db1734267bf7770914b417bff6556d835bf8cc`: `api/openapi.yaml` (Authentication, `/images/create`), `api/types/registry/authconfig.go`, `daemon/server/router/image/image_routes.go`, `daemon/containerd/resolver.go`, `daemon/pkg/registry/auth.go`, `daemon/pkg/registry/config.go`, `daemon/internal/distribution/registry.go`.
- docker-java tag `3.7.1` (`7b7fabd4567573e4957e549365dc0df8c2e54ab9`): `docker-java-api/.../model/AuthConfig.java`, `docker-java-core/.../exec/PullImageCmdExec.java`, `.../exec/AbstrDockerCmdExec.java`, `.../DockerClientImpl.java`, `.../DefaultDockerClientConfig.java`, `.../DockerConfigFile.java`.
- wollomatic/socket-proxy tag `1.13.1` (`bc6606ade30b0cc071cda0a1eeb5b4c518a3246b`): `cmd/socket-proxy/main.go`, `cmd/socket-proxy/handlehttprequest.go`.
- GitHub docs @ `d59b2631959db46d71ca5f7748ec04311c6d0870`: `data/reusables/package_registry/packages-classic-pat-only.md`, `authenticate-to-container-registry-steps.md`, `authenticate-packages.md`.
- myai: `server/compose.yaml` (`docker-proxy`), `server/app/adapter/out/docker/build.gradle.kts`, `server/app/adapter/out/registry/README.md`.
