# Build: browse and view container files through the archive call

Type: task
Status: claimed
Blocked by: 05
Parent: [Container file browser](../map.md)

## Question

Tracer bullet, test-first (`tdd`), per the decisions of 01–05: domain `domain/containerfile`; `ContainerFilesPort` with its mock and the archive implementation (raw `DockerHttpClient`, read budget, incomplete listing, tail/head within the budget); `BrowseContainerFilesPort`; `ContainerFilesSettingsPort` + `container-files.json` and the "Container files" fieldset on `/users` (enabled, on by default, budget); the split-view page `/services/{id}/files` (03) with "Files" links on the service page and the dashboard card details; admin-only in `AuthenticationFilter`; `archive` in the docker-proxy `-allowGET` and the API list in `adapter/out/docker/README.md`; docs in `server/app/README.md`. Done when `./gradlew build` passes and the page works against the mocks in a boot semi-integration test.
