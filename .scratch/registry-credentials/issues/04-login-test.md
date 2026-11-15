# Login test

Type: task
Status: resolved
Blocked by: 03
Parent: [Registry credentials](../map.md)

## Question

Implement slice "Login test" of [spec.md](../spec.md): RegistryLoginResult, RegistryLoginPort + mock, HttpRegistryLoginPortImplementor with stub-registry tests. Build green with `./gradlew build`.

## Answer

Done, `./gradlew build` green. `RegistryLoginResult` (domain), `RegistryLoginPort` + mock, `HttpRegistryLoginPortImplementor` (`OciRegistryLogin`, `DockerHubLogin`, `LoginRequests`, `LoginAnswers`, `BasicAuthorization`) with `StubLoginRegistry` integration tests. `RegistryAddresses` now takes a `RegistryHost` (the `ImageRepository` methods delegate as defaults).
