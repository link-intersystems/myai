# Authenticated update check

Type: task
Status: resolved
Blocked by: 03
Parent: [Registry credentials](../map.md)

## Question

Implement slice "Authenticated update check" of [spec.md](../spec.md): credential parameter on ImageRegistryPort, authenticated registry flows, RegistryLoginRejectedException, failure flag, /services hint and link; tests and registry README. Build green with `./gradlew build`.

## Answer

Done, `./gradlew build` green. `ImageRegistryPort.tags/digest` take `Optional<RegistryCredential>`; the application looks it up through `CredentialedRegistry` (update check and version browsing). `RegistryRequests` authenticates Bearer token requests with Basic, answers Basic challenges, and gets a Hub API token for Docker Hub. `RegistryLoginRejectedException` is its own `ImageRegistryException` subclass (not a subclass of the final `RegistryRejectedException`); `ImageUpdateFailure`/`ImageUpdateProblem` carry `credentialRejected` (persisted in `image-update-checks.json`); `/services` links such a problem and the fieldset hint to `/secrets`. Tests: 5 new stub-registry integration tests, 2 component tests, 1 semi-integration test.
