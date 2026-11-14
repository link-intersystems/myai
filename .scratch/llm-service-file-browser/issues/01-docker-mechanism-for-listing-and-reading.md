# How can the core list a directory and read a file of a container through the Docker API?

Type: research
Status: open
Blocked by:
Parent: [Container file browser](../map.md)

## Question

Which Docker Engine API calls (and their docker-java equivalents) let the core, for a running **and** a stopped container:

1. list the direct entries of one directory (name, type, size, modified time, symlink target) without transferring the directory's whole subtree (model directories can be tens of GB);
2. read the last N bytes of a file, the whole file, and stream a file for download without buffering it in memory;
3. stat a single path (`HEAD /containers/{id}/archive`, `X-Docker-Container-Path-Stat`)?

Compare at least: `GET /containers/{id}/archive` (tar, aborted early after the headers?), `exec` (`ls`/`stat`/`tail`; needs a running container and tools in the image, e.g. distroless images have no shell), and any other option. For each: what works on stopped containers, the cost on large directories and files, and the failure modes.

Also: which paths and methods the wollomatic socket-proxy (`server/compose.yaml`, service `docker-proxy`) must allow for the chosen calls, in its allow-list syntax.
