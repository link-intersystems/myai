# Registry credentials

Label: wayfinder:map

## Destination

Registry credentials work end to end: a spec at `.scratch/registry-credentials/spec.md`, then its implementation. An admin registers a **registry credential** per registry on a new admin-only **Secrets** page, and the myai app uses it both for the update check (tags, digests) and for pulling images.

## Notes

- Execution is part of this map: once the spec is written, its implementation slices become tickets here and are implemented (per `CLAUDE.md` and `.sandbox/config/claude/CODING_CONVENTIONS.md`).
- Domain: myai app (`server/app/`), hexagonal; ADR 0002 (plugins decide, core acts: plugins never see registry credentials). Terms: **Registry credential**, **Secret**, **Update check** (`GLOSSARY.md`).
- Grilling tickets: call the skills "grilling" and "domain-modeling".
- Settled while charting:
  - A credential serves both the update check (`adapter/out/registry`) and image pulls (`adapter/out/docker`, `pullImageCmd`).
  - One credential per registry host (`ghcr.io`, `docker.io`, `registry.example.com:5000`), applied to every image there, like `docker login`. Not per repository or per LLM service.
  - Fields: registry, user name, and one field for password or access token. No token-only type.
  - Stored in `<data>/secrets/` like the other secrets (owner-only file, plain JSON). The secret is never shown again: the list says it is set and offers Replace and Remove.
  - Saving tests the credential against the registry first and does not save it when the registry rejects it ("Login failed: …").
  - No admin on/off switch: without a credential, access stays anonymous as today.
  - A rejected stored credential is reported (failed update check, failed pull), with a hint to the credential; no silent fallback to anonymous access.
  - A new **Secrets** page at `/secrets`, admins only (others get what `/users` gives them), in the top bar after "Users". It starts with the registry credentials and is the place for later app-wide secrets; an LLM service's own secrets stay on its page.
  - The "Image versions" fieldset on `/services` and a failed update check link to `/secrets` ("Registry credentials"), for admins only.

## Decisions so far

- [How do registries accept a user name and token, and how does a Docker pull get them?](issues/01-registry-authentication.md): test a login like `docker login` does (`/v2/` → token without scope → `/v2/`) plus the Docker Hub API token endpoint for Docker Hub; pull with docker-java's `X-Registry-Auth`, setting `serveraddress` to the normalized registry host (Docker Hub aliases mapped by myai); `docker-proxy` needs no change.
- [Write the spec for registry credentials](issues/02-write-spec.md): [spec.md](spec.md) written; the application passes the credential to the registry and Docker adapters, five implementation slices graduated into tickets.
- [Registry credential domain and store](issues/03-credential-domain-and-store.md): domain types, port and owner-only JSON store done; `RegistryHost` normalizes in its constructors instead of a static `of`.
- [Login test](issues/04-login-test.md): `HttpRegistryLoginPortImplementor` tests a login like `docker login` (+ Docker Hub API token); `RegistryAddresses` is host-based.
- [Secrets page](issues/05-secrets-page.md): `/secrets` for admins adds, replaces and removes registry credentials after a login test; the secret is never shown.
- [Authenticated update check](issues/06-authenticated-update-check.md): tags and digests use the registry's credential (Bearer with Basic, Basic, Hub API token); a rejected credential is a flagged update problem linked to `/secrets`.
- [Authenticated pull](issues/07-authenticated-pull.md): pulls send the registry's credential with the bare host as server address; a refused pull stops the start and names the registry.

## Not yet specified

- Live check after implementation: the image store of the server's Docker daemon, and the real status codes of Docker Hub and ghcr.io (spec, last section).


## Out of scope

- Credentials per repository or per LLM service: one per registry, as decided while charting.
- Importing `~/.docker/config.json` or using Docker credential helpers.
- Encrypting secrets at rest: the key would sit on the same server.
- Registries that need client certificates (mTLS) or interactive logins (OAuth device flow).
