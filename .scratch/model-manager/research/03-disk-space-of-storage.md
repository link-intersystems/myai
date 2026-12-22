# How the app can measure the free and total space of a service's model storage

Ticket: [03](../issues/03-disk-space-of-storage.md). Researched 2026-12-22.

**Sources.** The repo (`server/compose.yaml`, `server/app/adapter/out/{docker,sysfs,file}`, `plugins/{ollama,strata}`), `.scratch/llm-service-file-browser/research/01-docker-mechanism.md`, Docker Engine API spec (moby `api/swagger.yaml`, API 1.58, `master`, fetched 2026-12-22), Ollama `v0.40.16` `Dockerfile`, Strata `v0.2.2` `docker/Dockerfile` and `docker/build.sh`. Timings measured in this sandbox's Docker daemon, not on the myai server.

Legend: **[V]** verified by reading the source/spec, **[M]** measured here, **[A]** assumption or inference.

## 1. What the app can see directly

- **[V]** The `myai` container mounts only `myai-data:/data`, `${MYAI_PLUGINS_DIR:-/ai/myai-plugins}:/plugins` and `/usr/share:/host/usr/share:ro` (`server/compose.yaml`). It sees **neither** the services' host paths (e.g. `/ai/models/ollama-gpu`, set per service in `models-path` / Strata's data path) **nor** Docker's volume root (`/var/lib/docker/volumes`). So `java.nio.file.FileStore` (`getTotalSpace`/`getUsableSpace`) cannot be pointed at the storage.
- **[A]** `FileStore` of `/plugins` or `/data` gives the partition of those mounts, which is the right one only by chance (same host partition). Not usable.
- **[A]** Mounting the host's `/` (or `/var/lib/docker` plus every model folder) read-only into `myai` would make `FileStore` work, but it exposes the whole host filesystem to the app and host paths are free per service. Not recommended.

## 2. Docker API

- **[V]** The Engine API reports **no free or total space** anywhere: `GET /system/df` returns usage per image/container/volume/build cache (`VolumesDiskUsage`, `UsageData.Size` = bytes used by a `local` volume, `-1` otherwise); `GET /volumes/{name}` returns `Mountpoint` etc. but `UsageData` "is used by the `GET /system/df` endpoint, and omitted in other endpoints"; `GET /info` has `DockerRootDir` but no space figures (swagger `SystemDataUsage`, `Volume`, `SystemInfo`).
- **[V]** Neither `/system/df` nor `/volumes/...` nor `/info` is on the `docker-proxy` allow-list (`-allowGET=...(_ping|containers/json|containers/{id}/(json|logs|archive)|exec/{id}/json|images/{name}/json)`, `server/compose.yaml`).
- **[A]** `/system/df?type=volume` computes the size of every volume by walking it, slow with 100 GB model volumes, and still gives no free space. So: not useful.

## 3. A process that mounts the storage: exec or task container

The storage is mounted at a known path in the service container (`/root/.ollama/models`, `ModelsStorage.TARGET`; `/data` for Strata, `StrataServiceType`), as a host bind or the named volume `myai-<service id>-<volume>` (`adapter/out/docker/README.md`). `df` (or `statvfs`) on that path returns the partition holding it: the host path's filesystem, or for a named volume the filesystem of Docker's volume root.

- **[M]** Confirmed with a named volume: `df -P /data` inside a container shows the daemon's data disk (here `/dev/vdf`), total and available.
- **Service running → exec.** **[V]** `POST /containers/{id}/exec`, `POST /exec/{id}/start`, `GET /exec/{id}/json` are already allowed and already used by the file browser (`ContainerExec`, `adapter/out/docker/README.md`). **[V]** Both images are Ubuntu-based with coreutils `df`: Ollama `FROM ubuntu:24.04` (`v0.40.16:Dockerfile`), Strata `ubuntu:24.04` for ROCm/CUDA (`v0.2.2:docker/build.sh` `base=ubuntu:24.04`). **[M]** `docker exec <c> df -P /data`: 44–56 ms.
- **Service stopped → task container.** **[V]** `runTask` already mounts the service's volumes and host mounts, runs with network `none`, follows the logs, reads the exit code and removes the container, using only allowed calls (`TaskContainer`, README). **[M]** `docker run --rm --network none -v vol:/data busybox df -P /data`: 107–218 ms (create, start, wait, logs, remove; with a local image). **[A]** Through docker-java plus the proxy somewhat more; a few hundred ms. The image: the service's own image (already pulled, has `df`), or a tiny one such as busybox (must be pulled once; offline servers favour the service image). Exec cannot be used on a stopped container (409, file browser research).
- **[A]** Command: `df -P -k <path>` (POSIX output, 1024-byte blocks; GNU and busybox both accept it; `-B1` is not POSIX), parse the last line: total = blocks×1024, available = "Available"×1024 (what a non-root writer can use; the containers run as root, but "Available" is the safer figure), plus the filesystem and mount point for display. `stat -f -c '%S %b %a' <path>` is an alternative (GNU/busybox, not POSIX).
- **[A]** The same exec/task can return per-model sizes (`du -sk` of model folders, or for Ollama the manifest sizes, ticket 02). `du` over 100 GB of few large files is fast (stat per file, no reading).

## 4. Speed and how often

- **[A]** exec ~50 ms, task ~0.2–0.5 s; both are cheap but not free (a container create/remove each time shows in `docker events` and the daemon log). Free space changes slowly except during an install.
- **[A]** Suggested: measure when the service page's model manager section is rendered, cache per storage (host path or volume name: services sharing a host path share the figure) for about 30–60 s, refresh during a running install with the job's progress (e.g. every 10–15 s via exec in the task/service container that is installing), and once after an install or removal finishes. No background polling for services nobody looks at.
- **[A]** Before an install: one fresh measurement to warn when the free space is below the model's size (ticket 05); Strata's installer also checks itself (ticket 01), Ollama does not check free space before a pull: `server/download.go` truncates a sparse `-partial` file to the blob size and stops a pull only when a write fails with `ENOSPC` (verified in `v0.40.16` source; the partial stays behind).

## 5. Existing code that helps

- **[V]** `adapter/out/sysfs`: GPUs and CPU from sysfs/procfs only (VRAM, load, temperature, RAM); nothing about disks.
- **[V]** `adapter/out/file`: JSON stores in `myai.data-dir`; nothing about disk space. No `FileStore`/`getUsableSpace`/`df` anywhere in `server/app` (searched).
- **[V]** Reusable: `ContainerExec` (exec with argv, output and exit code, timeouts, fallback on 409, from the file browser), `TaskContainer`/`runTask` (one-off container with the service's mounts), and `ContainerFilesPort` listing via `find ... -exec stat` (sizes of files in the storage, running or stopped). The disk-space measurement is a new small port operation (e.g. "storage usage of service X at path P") implemented with these two mechanisms: exec when running, task when stopped.
- **[V]** Plugins locate their storage today only implicitly (`ModelsStorage.mountInto`, Strata's `/data` in `containerSpec`); a plugin API method naming the container path of the model storage would be needed (ticket 04).

## Answer in short

No direct way and no Docker API call gives free space. Run `df -P -k <storage path>` in a container that mounts the storage: exec in the running service container (~50 ms, calls already allowed), or a short task container with the service's mounts when it is stopped (~0.2 s here, calls already allowed). The proxy allow-list needs no change. Cache per storage for 30–60 s and refresh during installs.
