# Secrets page

Type: task
Status: resolved
Blocked by: 03, 04
Parent: [Registry credentials](../map.md)

## Question

Implement slice "Secrets page" of [spec.md](../spec.md): ManageRegistryCredentialsPort + implementor, SecretsController, template, nav link, admin guard, boot wiring, semi-integration test, README. Build green with `./gradlew build`.

## Answer

Done, `./gradlew build` green. `ManageRegistryCredentialsPort` + `SaveRegistryCredentialResult` (port/in), `ManageRegistryCredentialsPortImplementor` + `RegistryCredentialForm` (application), `SecretsController` + `secrets.html`, nav link "Secrets" after "Users", `/secrets` in `ADMIN_PREFIXES` and `MYAI_PATHS`, `RegistryCredentialConfiguration` (boot), `RegistryLoginPortMock` in `RunningMyai`. Tests: `ManageRegistryCredentialsComponentTest`, `SecretsPageSemiIntegrationTest`. Replace = `/secrets?replace=<host>` (registry and user name prefilled, secret empty).
