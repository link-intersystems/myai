# Write the spec for registry credentials

Type: task
Status: resolved
Blocked by: 01
Parent: [Registry credentials](../map.md)

## Question

Write `.scratch/registry-credentials/spec.md` from the decisions in the map's Notes and the findings of [How do registries accept a user name and token, and how does a Docker pull get them?](01-registry-authentication.md): domain and ports (registry credential, its store, the login test), the Secrets page, the registry adapter's authenticated flows, the authenticated pull, failure reporting, docs (`server/app/README.md`, adapter READMEs, `docker-proxy` allow-list if affected), and the implementation slices in order.

## Answer

Written: [spec.md](../spec.md). The application looks up the credential and passes it to `ImageRegistryPort` and `ContainerRuntimePort.create` (adapters never read the store). The login test follows `docker login` (plus the Hub API token for Docker Hub). The pull sets `serveraddress` to the bare host, or `https://index.docker.io/v1/` for Docker Hub. Five implementation slices, in order.
