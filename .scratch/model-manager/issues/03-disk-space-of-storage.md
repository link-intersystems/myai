# How can the app measure the free and total space of a service's model storage?

Type: research
Status: resolved
Blocked by:
Parent: [Model manager](../map.md)

## Question

The myai app runs in a container and reaches Docker only through `docker-proxy` (allow-list in `server/app/adapter/out/docker/README.md`). Model storage is either a host path or a named Docker volume.

- Can the app read the size of the partition directly (does it see the host path or the volume root), or does it need a short-lived container that mounts the storage and runs `df`/`statvfs`, or a Docker API call (`/system/df`, volume inspect)?
- Which Docker API calls would that need, and are they already on the allow-list?
- How fast is it, and how often can it reasonably run?
- Is there existing code that already does part of this (`adapter/out/sysfs`, `adapter/out/file`, the file browser of `.scratch/llm-service-file-browser`)?

## Answer

- The app can't measure it directly: the `myai` container mounts neither the services' host paths nor Docker's volume root (`compose.yaml`).
- The Docker API reports no free or total space (`/system/df` and volume `UsageData` give only used bytes, and are not on the allow-list anyway). So no Docker call helps.
- Run `df -P -k <storage path>` in a container that mounts the storage. That gives the partition of the host path, or of Docker's volume root for a named volume. Use exec in the running service container (~50 ms measured) or a short task container with the service's mounts while it is stopped (~0.1–0.2 s measured with busybox). Both use calls that are already allowed, so no proxy change is needed. Both images are Ubuntu with `df`.
- Measure when the section is shown, cache per storage for 30–60 s, refresh during installs and after an install or removal, and don't poll in the background.
- No existing disk code (`sysfs` and `file` have none). Reusable: `ContainerExec`, `TaskContainer`/`runTask` and the file browser's `find … stat` listing.

Findings: [research/03-disk-space-of-storage.md](../research/03-disk-space-of-storage.md)
