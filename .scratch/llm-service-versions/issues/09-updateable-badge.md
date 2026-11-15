# 09 Updateable badge

Status: ready-for-agent
Blocked by: 08

Spec: [../spec.md](../spec.md), "Updateable"

## What

Compute Updateable when a page renders, from the saved image setting and the stored result, and show the badge on the dashboard card and on `/services/{id}`. For floating tags, read the running image's digest (image inspect `RepoDigests`) through the container runtime port.

## Acceptance criteria

- [x] Versioned: updateable when a higher version of the same variant exists; saving a newer version clears it at once.
- [x] Floating: updateable when the registry digest differs from the running digest.
- [x] Unknown tag, no `ImageVersioning`, a result from another repository, or the feature off: no badge.
- [x] Docker API calls in `adapter/out/docker/README.md` still match the `docker-proxy` allow-list.

## Comments

Implemented: `LlmServiceStatus.updateable` (computed per page render by `ImageUpdates` from the saved image, the stored check of the same repository and the type's `ImageVersioning`); `ContainerRuntimePort.registryDigests(container)` (Docker: container inspect, then image inspect `RepoDigests`; the `docker-proxy` allow-list already covers both); badge `updateable` on the dashboard card and on `/services/{id}`. Tests: `ImageUpdatesComponentTest` (newer version, other variant/unknown tag, saving clears, other repository, switched off, floating tag with and without container), boot test for both badges, Docker integration test (skipped without daemon and test image). `./gradlew build` passes.
