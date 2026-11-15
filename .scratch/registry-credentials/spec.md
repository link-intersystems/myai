# Spec: Registry credentials

Parent: [Registry credentials](map.md). Facts: [registry authentication research](research/01-registry-authentication.md).

## Goal

An admin registers one **registry credential** per registry on a new admin-only **Secrets** page. The myai app uses it for the update check (tags, digests) and for pulling images. Without a credential for a registry, access stays anonymous, as it is today. The feature has no on/off switch (decided while charting): it does nothing until an admin saves a credential.

## Domain (`domain/`, package `domain.registry`)

- `RegistryHost(String value)`: the host of a registry, optionally with a port, lower-cased, without a scheme or path. `RegistryHost.of(String)` normalizes the input. All Docker Hub names map to `docker.io`: no host, `docker.io`, `index.docker.io`, `registry-1.docker.io`, `hub.docker.com` and `https://index.docker.io/v1/`. Anything else that is not a host (blank, or containing spaces, `@` or `/` after removing the scheme) is rejected. `RegistryHost.of(ImageRepository)` returns the repository's registry, normalized the same way. `isDockerHub()`.
- `RegistryCredential(RegistryHost registry, String userName, Secret secret)`: the user name must not be blank, the secret must not be empty. `Secret` is a new domain value (not the plugin-API one): its `toString()` is `"****"`, and `reveal()` returns the value. Only the store, the login test, the registry adapter and the Docker adapter call `reveal()`.
- `RegistryCredentials`: the set of saved credentials, at most one per `RegistryHost`. `forRegistry(ImageRepository)` returns an `Optional<RegistryCredential>`. `with(credential)` adds or replaces one, and `without(host)` removes one.
- `RegistryCredentialSummary(RegistryHost registry, String userName, Instant savedAt)`: what the page shows. It holds no secret.
- `RegistryLoginResult`: `Accepted`, `Rejected(String reason)` (the registry refused the user name or secret) or `Unreachable(String reason)` (timeout, no connection, rate limit or an unexpected answer).

## Ports

Out (`port/out/registry/`):
- `RegistryCredentialStorePort`: `RegistryCredentials load()`, `void save(RegistryCredentials)`. Its `RegistryCredentialStorePortMock` lives in the test-jar.
- `RegistryLoginPort`: `RegistryLoginResult login(RegistryCredential)`. Its mock answers with a configurable result per host.
- `ImageRegistryPort`: `tags` and `digest` get a parameter `Optional<RegistryCredential> credential`.
- `RegistryLoginRejectedException extends RegistryRejectedException`: the registry rejected the credential that was sent. It carries the `RegistryHost`.

Out (`port/out/container/`):
- `ContainerRuntimePort.create(...)` gets a parameter `Optional<RegistryCredential> pullCredential`, used only if the image has to be pulled. A pull that the registry rejects throws `ImagePullRejectedException(RegistryHost, String reason)`.

In (`port/in/registry/`):
- `ManageRegistryCredentialsPort`:
  - `List<RegistryCredentialSummary> credentials()`, sorted by host.
  - `SaveResult save(String registry, String userName, String secret)`, which adds or replaces. `SaveResult` is `Saved(summary)`, `Invalid(field, message)`, `LoginFailed(reason)` or `RegistryUnreachable(reason)`.
  - `void remove(RegistryHost)`.

The application gives the credential to the adapters. The adapters never read the store (ADR 0002: the core holds credentials, and plugins never see them).

## Application (`application/`)

- `ManageRegistryCredentialsPortImplementor(store, login, clock)`: `save` validates the fields (registry through `RegistryHost.of`, user name not blank, secret not empty), calls `login.login(credential)` and saves only on `Accepted`. `Rejected` gives `LoginFailed` and `Unreachable` gives `RegistryUnreachable`; neither saves anything, and the previous credential for that host is kept. To replace a credential, the admin enters the user name and secret again; nothing is merged.
- `ImageUpdateCheckPortImplementor` and `BrowseImageVersionsPortImplementor` look up `store.load().forRegistry(repository)` and pass the result to `ImageRegistryPort`. A `RegistryLoginRejectedException` becomes an update failure with the reason "The registry `<host>` rejected the registry credential". The failure gets a flag `credentialRejected`, which the web layer uses for its link. There is no retry without the credential.
- `LlmServiceLifecyclePortImplementor` (the start path that calls `create`) passes `forRegistry(ImageReference.parse(spec.image()).repository())`. An `ImagePullRejectedException` becomes the start failure "Pulling `<image>` failed: the registry `<host>` rejected the registry credential" when a credential was sent, and "Pulling `<image>` failed: the registry `<host>` needs a login" when none was sent. A failed pull is shown wherever start failures are shown today.

## Store (`adapter/out/file/`)

- `JsonRegistryCredentialStorePortImplementor(dataDirectory)` keeps `<data>/secrets/registry-credentials.json` as `[{registry, userName, secret, savedAt}]`. Like `JsonSecretStorePortImplementor`, the file is owner-only (`rw-------`) and the directory too (`rwx------`). The two classes share that directory and permission code, which moves into one class (`OwnerOnlyJsonFile`) so it isn't duplicated.

## Registry adapter (`adapter/out/registry/`)

The adapter authenticates its requests as follows:
- **Bearer challenge:** the token request (`GET <realm>?service=…&scope=…`) carries `Authorization: Basic base64(user:secret)` when a credential is present. A `401` from the token endpoint throws `RegistryLoginRejectedException`.
- **Basic challenge** (a `401` with `WWW-Authenticate: Basic`): with a credential, the request is retried with Basic. If the retry gets a `401` again, the adapter throws `RegistryLoginRejectedException`. Without a credential, the `401` stays a `RegistryRejectedException`, as it is today.
- **Docker Hub API:** with a credential, the adapter first sends `POST https://hub.docker.com/v2/auth/token` `{identifier, secret}` and uses the `access_token` as Bearer for the tag pages of that call. A `401` throws `RegistryLoginRejectedException`. Without a credential, nothing changes.
- A `401 insufficient_scope`, `403` or `404` after a successful login stays a `RegistryRejectedException` ("no access to `<repository>`"). It is a missing permission, not a rejected login.
- Tokens are kept for the requests of one call only, as they are today. Nothing is cached across calls.
- `HttpRegistryLoginPortImplementor` follows what `docker login` does. It sends `GET <registry>/v2/`. On `200` it returns `Accepted`, because the registry is open; the credential is still saved. On a Bearer challenge it requests a token **without** `scope`, with Basic, then sends `GET /v2/` with that token: `200` gives `Accepted`, and a token `401` gives `Rejected`. On a Basic challenge it retries with Basic: `200` gives `Accepted`, and `401` gives `Rejected`. For Docker Hub it also calls the Hub API token endpoint, and both must accept. Timeouts, connection errors, `429` and anything else give `Unreachable`.
- The secret never shows up in exception messages, logs or `toString()`.

## Docker adapter (`adapter/out/docker/`)

- When the image has to be pulled and a credential is present, the adapter calls `pullImageCmd(image).withAuthConfig(new AuthConfig().withUsername(…).withPassword(secret).withRegistryAddress(host))`. The address is `https://index.docker.io/v1/` for Docker Hub and the bare host otherwise. It must never be left at docker-java's default, which makes the containerd image store drop the credential for other registries.
- A pull that the daemon reports as `unauthorized`, `denied` or `pull access denied` (a `DockerClientException`/`NotFoundException`, or a status in the pull stream) becomes an `ImagePullRejectedException`.
- `docker-proxy` needs no change: it forwards `X-Registry-Auth` and already allows `/images/create`. The adapter README says so.

## Web (`adapter/in/web/`)

- **`/secrets`** (`SecretsController`) is for admins only. It is added to the `ADMIN_PREFIXES` in `AuthenticationFilter` and to the `MYAI_PATHS` in `WebInterfaceFallbackFilter`. The top bar shows "Secrets" after "Users", for admins only.
- The page has the heading "Secrets" and a section "Registry credentials":
  - A table with the columns Registry, User name, Secret and Saved, plus actions. The Secret column shows "set" and never the value. The actions are Replace, which opens the form with the registry and user name filled in and an empty secret field, and Remove (`form[data-confirm]`: "Remove the registry credential for `<host>`? Image versions and pulls from it become anonymous.").
  - An add form with the fields Registry (placeholder `ghcr.io`, help "Host, with a port if needed: docker.io, ghcr.io, registry.example.com:5000"), User name, and Password or access token (`type=password`, `autocomplete=new-password`). The hint beside the secret field reads "Docker Hub: a personal access token with Repo Read-only for private repositories. ghcr.io: a classic token with read:packages." Save posts to `/secrets/registry-credentials` and Remove posts to `/secrets/registry-credentials/remove`.
  - Results (post/redirect/get, the message beside the form): "Saved the registry credential for `<host>`." / "Login failed: `<reason>`. Nothing was saved." / "The registry could not be reached: `<reason>`. Nothing was saved." Validation errors are shown beside their field. After an error the form keeps the registry and user name but never the secret.
  - An empty state: "No registry credentials yet: image versions and pulls are anonymous."
- On `/services`, admins see the hint in the "Image versions" fieldset change to "Anonymously, or with the [registry credentials](/secrets)". In the list of update problems, an entry with `credentialRejected` gets a link "Check the registry credentials" to `/secrets`, for admins only.
- No secret value is ever put into a model attribute, a redirect, a flash attribute or a log line.

## Boot (`boot/`)

The boot module creates beans for the store, the login port, `ManageRegistryCredentialsPort` and the controller, and passes the store to the update check, the version browsing and the lifecycle implementors. `RunningMyai` uses `RegistryCredentialStorePortMock` and `RegistryLoginPortMock`.

## Tests (per `TESTING.md`)

- **Unit tests:** `RegistryHost` normalization (all five Docker Hub names, ports, rejecting a URL path, blank input or `@`), `RegistryCredentials.forRegistry`, and that `Secret.toString` never reveals the value.
- **Component tests:**
  - `ManageRegistryCredentialsPortImplementor`: a save that is accepted, rejected or unreachable, keeping the old credential on failure, replacing and removing.
  - The update check passes the credential for its registry and only that one.
  - A rejected login becomes a failure with `credentialRejected`.
  - The lifecycle passes the pull credential and maps `ImagePullRejectedException`.
- **Integration tests on the stub registry** (`HttpImageRegistryPortImplementorIntegrationTest` and a new `HttpRegistryLoginPortImplementorIntegrationTest`):
  - Bearer with Basic on the token request.
  - A token `401` gives `RegistryLoginRejectedException` or `Rejected`.
  - The Basic challenge.
  - The Docker Hub API token endpoint.
  - `insufficient_scope`/`403` stay `RegistryRejectedException`.
  - An unscoped token on `/v2/`.
  - An open registry gives `Accepted`.
  - Exception messages don't contain the secret.
- `JsonRegistryCredentialStorePortImplementor`: a round trip and the owner-only permissions.
- **Semi-integration** (`SecretsPageSemiIntegrationTest` with `RunningMyai`):
  - An admin sees the page and the nav link; a non-admin gets what `/users` gives them.
  - Save, Replace and Remove work.
  - The secret never appears in the HTML.
  - "Login failed" is shown and nothing is saved.
  - The `/services` link is shown for admins only.
- **Docker adapter:** a component test that the `AuthConfig` address is the bare host for ghcr.io and `https://index.docker.io/v1/` for Docker Hub. This needs a seam: the `AuthConfig` is built by a small class, `PullAuthentication`, which can be tested on its own.

## Docs

- `server/app/README.md`: the Secrets page, the file `<data>/secrets/registry-credentials.json`, and that access is anonymous without a credential.
- `adapter/out/registry/README.md`: anonymous or authenticated access, the login test, and `RegistryLoginRejectedException`.
- `adapter/out/docker/README.md`: the authenticated pull and the `serveraddress` rule. The `docker-proxy` allow-list is unchanged.
- `GLOSSARY.md`: no new terms. **Registry credential** and **Secret** are already defined.

## Implementation slices (in order)

1. **Registry credential domain and store**: `RegistryHost`, `Secret`, `RegistryCredential(s)`, `RegistryCredentialSummary`, `RegistryCredentialStorePort` with its mock, and `JsonRegistryCredentialStorePortImplementor` with the shared owner-only file code. Unit tests and store tests.
2. **Login test**: `RegistryLoginResult`, `RegistryLoginPort` with its mock, and `HttpRegistryLoginPortImplementor` with stub-registry tests.
3. **Secrets page**: `ManageRegistryCredentialsPort` with its implementor, `SecretsController`, the template, the nav link, the admin guard, the boot wiring, the semi-integration test and the README.
4. **Authenticated update check**: the credential parameter on `ImageRegistryPort`, the authenticated flows in the registry adapter, `RegistryLoginRejectedException`, the failure flag, and the `/services` hint and link. Integration and component tests, and the registry README.
5. **Authenticated pull**: the credential parameter on `ContainerRuntimePort.create`, `PullAuthentication`, `ImagePullRejectedException`, and the lifecycle failure messages. Tests and the Docker README.

Each slice builds green (`./gradlew build`) before the next one starts.

## To check live after implementation

- `docker info` on the myai server: which image store the daemon uses.
- Against ghcr.io and Docker Hub with a real token, check the status codes for a wrong token and for a private repository without access. The research didn't verify them; see its "Left open" section.
