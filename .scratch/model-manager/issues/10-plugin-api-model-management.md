# 10 Plugin API 1.16: ModelManagement and networked task containers

Status: ready-for-agent
Blocked by:

Spec: [../spec.md](../spec.md), "plugin-api 1.16" and "Where commands run"

## What

Add the optional interface `ModelManagement` (with `InstalledModel` and `ModelProgress`) to `plugin-api` for a `ManagedLlmServiceType`. It covers `storagePath()`, a list command with its parser, an install command with a per-line progress parser, a remove command, and `invalidModelName`. Bump `myaiPluginApiVersion` and `MyaiPlugin.API_VERSION` from 1.15 to 1.16. In `adapter/out/docker`, give task containers an option for network access (today they have network `none`).

## Acceptance criteria

- [ ] `ModelManagement`, `InstalledModel(name, sizeBytes, complete)` and `ModelProgress(fraction, text)` exist in `plugin-api`, JDK only, with Javadoc on the contract (argv commands, run in the service's image with its storage mounted, install commands safe to run twice).
- [ ] The API version is 1.16 in both places, and existing plugins still load.
- [ ] Task containers can be started with network access (on the service network) without devices or published ports. The default stays `none`.
- [ ] The `docker-proxy` allow-list needs no change; `adapter/out/docker/README.md` says so if anything changed.
- [ ] Tests for the new task container option.
