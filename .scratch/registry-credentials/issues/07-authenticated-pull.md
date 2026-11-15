# Authenticated pull

Type: task
Status: resolved
Blocked by: 03
Parent: [Registry credentials](../map.md)

## Question

Implement slice "Authenticated pull" of [spec.md](../spec.md): credential parameter on ContainerRuntimePort.create, PullAuthentication, ImagePullRejectedException, lifecycle failure messages; tests and Docker README. Build green with `./gradlew build`.

## Answer

Done, `./gradlew build` green. `ContainerRuntimePort.create` takes `Optional<RegistryCredential> pullCredential`; the lifecycle looks it up (`PullCredentials`, by the image's registry) and maps `ImagePullRejectedException` (a `ContainerRuntimeException`) to `LlmServiceCannotStartException` ("Pulling … failed: the registry … rejected the registry credential" / "… needs a login …"). The Docker adapter pulls with `PullAuthentication` (bare host; `https://index.docker.io/v1/` for Docker Hub) and recognizes refusals with `PullRefusal` (by the daemon's message, since docker-java reports them as generic exceptions). Tests: `PullAuthenticationTest`, `PullRefusalTest`, 2 lifecycle component tests. Not tested against a real daemon and registry: see the map's Not yet specified.
