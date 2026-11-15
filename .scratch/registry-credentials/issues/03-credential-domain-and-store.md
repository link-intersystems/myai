# Registry credential domain and store

Type: task
Status: resolved
Blocked by: 
Parent: [Registry credentials](../map.md)

## Question

Implement slice "Registry credential domain and store" of [spec.md](../spec.md): RegistryHost, Secret, RegistryCredential(s), RegistryCredentialSummary, RegistryCredentialStorePort + mock, JsonRegistryCredentialStorePortImplementor with shared owner-only file code; unit and store tests. Build green with `./gradlew build`.

## Answer

Done, `./gradlew build` green. `domain.registry` (`RegistryHost`, `RegistryHostName`, `RegistryCredential`, `RegistryCredentials`, `RegistryCredentialSummary`), `domain.secret.Secret`, `RegistryCredentialStorePort` + mock, `JsonRegistryCredentialStorePortImplementor` (`<data>/secrets/registry-credentials.json`); `JsonSecretStorePortImplementor` now uses the existing `OwnerOnlyDirectory`. Deviations from the spec: no static `RegistryHost.of(...)` (no static methods without approval): the constructors normalize, `new RegistryHost(String)` and `new RegistryHost(ImageRepository)`; `RegistryCredential` carries `savedAt` (the store needs it, `summary()` derives the summary).
