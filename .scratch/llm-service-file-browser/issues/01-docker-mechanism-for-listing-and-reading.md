# How can the core list a directory and read a file of a container through the Docker API?

Type: research
Status: resolved
Blocked by:
Parent: [Container file browser](../map.md)

## Question

Which Docker Engine API calls (and their docker-java equivalents) let the core, for a running **and** a stopped container:

1. list the direct entries of one directory (name, type, size, modified time, symlink target) without transferring the directory's whole subtree (model directories can be tens of GB);
2. read the last N bytes of a file, the whole file, and stream a file for download without buffering it in memory;
3. stat a single path (`HEAD /containers/{id}/archive`, `X-Docker-Container-Path-Stat`)?

Compare at least: `GET /containers/{id}/archive` (tar, aborted early after the headers?), `exec` (`ls`/`stat`/`tail`; needs a running container and tools in the image, e.g. distroless images have no shell), and any other option. For each: what works on stopped containers, the cost on large directories and files, and the failure modes.

Also: which paths and methods the wollomatic socket-proxy (`server/compose.yaml`, service `docker-proxy`) must allow for the chosen calls, in its allow-list syntax.

## Comments

- 2026-11-14: Research findings and recommendation in [research/01-docker-mechanism.md](../research/01-docker-mechanism.md).

## Answer

Base mechanism: `GET /containers/{id}/archive?path=…` through docker-java's raw `DockerHttpClient` (the `ApacheDockerHttpClient` in `DockerClients`); the only option that works on stopped containers and images without tools. Verified on Docker 29.9.3; details and sources in [research/01-docker-mechanism.md](../research/01-docker-mechanism.md).

- Stat: `GET` returns `X-Docker-Container-Path-Stat` before the tar body; close the raw response right after (≈40 ms). docker-java 3.7.1 cannot send `HEAD`.
- Download/view: a file path yields a one-entry tar that streams in constant memory; a tail still streams the whole file (keep a ring buffer of the last N bytes).
- Directory listing is the weak point: the tar is recursive with file contents inline, so listing one directory costs its whole subtree (tens of GB for model directories). Must use the raw client: `copyArchiveFromContainerCmd`'s stream drains the rest on close (3.7 s measured), the raw response aborts at once.
- `exec` (`find`/`stat`/`tail`, no shell) only on running containers with those tools; 409 on stopped ones.
- socket-proxy: add `archive` to `-allowGET` (no HEAD change; `PUT …/archive` stays blocked). exec would need `POST containers/{id}/exec`, `POST exec/{id}/start`, `GET exec/{id}/json`, which lets the app run any command in any container. Update the API list in `server/app/adapter/out/docker/README.md` with the rule.
