# Docker mechanism for listing and reading container files

Research for [issue 01](../issues/01-docker-mechanism-for-listing-and-reading.md), 2026-11-14.

Inputs: myai uses docker-java **3.7.1** (`docker-java-core`, `docker-java-transport-httpclient5`, `server/app/adapter/out/docker/build.gradle.kts`) through `wollomatic/socket-proxy:1.13.1` (`server/compose.yaml`). Facts marked **[tested]** were checked against Docker Engine 29.9.3 (API 1.56) in the sandbox, with docker-java 3.7.1 from the Gradle cache, on a container that was created but never started (`State.Status=created`) and contained a 300 MB file, 2000 small files and a symlink. The socket-proxy was not run (its image could not be pulled); its facts come from its source.

## Sources

- Docker Engine API spec (moby `api/swagger.yaml`, API 1.57): https://github.com/moby/moby/blob/master/api/swagger.yaml, operations `ContainerArchiveInfo` (`HEAD /containers/{id}/archive`), `ContainerArchive` (`GET`), `ContainerExec`, `ExecStart`, `ContainerExport`. Rendered docs: https://docs.docker.com/reference/api/engine/version/v1.47/#tag/Container/operation/ContainerArchive
- docker-java 3.7.1: https://repo1.maven.org/maven2/com/github/docker-java/ and https://github.com/docker-java/docker-java (classes read with `javap` from the 3.7.1 JARs: `DockerClient`, `CopyArchiveFromContainerCmd`, `CopyFileFromContainerCmd`, `core.exec.CopyArchiveFromContainerCmdExec`, `core.DefaultInvocationBuilder`, `core.InvocationBuilder`, `transport.DockerHttpClient`, `httpclient5.ApacheDockerHttpClientImpl$ApacheResponse`)
- wollomatic/socket-proxy 1.13.1 README: https://github.com/wollomatic/socket-proxy/blob/1.13.1/README.md
- socket-proxy request matching: https://github.com/wollomatic/socket-proxy/blob/1.13.1/cmd/socket-proxy/handlehttprequest.go, server setup: https://github.com/wollomatic/socket-proxy/blob/1.13.1/cmd/socket-proxy/main.go
- Go `httputil.ReverseProxy` (used by socket-proxy): https://github.com/golang/go/blob/master/src/net/http/httputil/reverseproxy.go

## Engine API facts

- `HEAD /containers/{id}/archive?path=P` returns header `X-Docker-Container-Path-Stat`, "a base64-encoded JSON object with some filesystem header information about the path"; 404 if container or path does not exist (swagger). **[tested]** Works on a never-started container. JSON: `{"name","size","mode","mtime","linkTarget"}`; `mode` is a Go `os.FileMode` (directory bit `1<<31`, symlink bit `1<<27`, low 9 bits permissions); `linkTarget` is resolved to an absolute path (`/logs/app.log` for a link `../logs/app.log`); `mtime` is RFC 3339.
- `GET /containers/{id}/archive?path=P` returns a tar archive of P; the only parameter is `path`, there is **no depth or range parameter** (swagger). **[tested]** The `GET` response carries the same `X-Docker-Container-Path-Stat` header, and the headers arrive before the tar body (~40 ms here), so a `GET` aborted right after the headers is a stat. Works on stopped containers. 404 `Could not find the file /nope in container ...` for missing paths.
- **[tested]** The tar is written depth-first in lexical order (`models/`, `models/big/`, `models/big/blob.bin`, `models/big/sub/...`, then `models/link`). A direct entry that sorts after a large subdirectory only arrives after the whole subtree, including file contents, has been streamed. Listing one directory therefore costs the size of its whole subtree; it cannot be aborted early without missing entries. Measured: 302 MB streamed for `/models`, ~0.9 s with curl, ~5 s parsed with commons-compress in the JVM.
- **[tested]** A symlink path is archived as the link itself (tar entry `link -> ../logs/app.log`, size 0), not followed.
- **[tested]** A file path yields a one-entry tar whose entry size is the file size; the content can be streamed straight out of the tar. Reading the last N bytes still means streaming the whole file (no range support).
- `POST /containers/{id}/exec`: "Run a command inside a running container"; 409 "container is not running" (swagger). **[tested]** docker-java `execCreateCmd` on the stopped container: `ConflictException: Status 409 ... is not running`. Exec also needs the command (`ls`, `find`, `stat`, `tail`) in the image: distroless/scratch images have none, which makes `exec` fail on start.
- `GET /containers/{id}/export` exports the whole filesystem as a tarball (swagger): strictly worse than `archive` for this purpose.
- The legacy `POST /containers/{id}/copy` (used by docker-java's `copyFileFromContainerCmd`) is gone: **[tested]** `404 page not found` on API 1.47.

## docker-java 3.7.1 facts

- `DockerClient.copyArchiveFromContainerCmd(containerId, resource)` -> `GET /containers/{id}/archive?path=...`, returns `InputStream` (tar body only; the response headers, i.e. the path stat, are **not** exposed).
- No command for `HEAD /containers/{id}/archive`, and the low-level transport cannot send it either: `DockerHttpClient.Request.Method` has only `GET, POST, PUT, DELETE, OPTIONS, PATCH`. **HEAD is impossible through docker-java 3.7.1.**
- `DockerHttpClient.execute(Request)` (the `ApacheDockerHttpClient` the adapter already builds in `DockerClients`) returns a `Response` with `getStatusCode()`, `getHeaders()`, `getHeader(name)`, `getBody()`, `close()`. `ApacheResponse.close()` calls `HttpUriRequestBase.abort()`.
- **Abort vs drain [tested]:** closing the stream from `copyArchiveFromContainerCmd` first closes the body stream (`FilterInputStream.close`, which drains the HTTP entity) and only then the response (`DefaultInvocationBuilder$2.close`). After reading one tar header of `/models`, `close()` took **3.7 s**, i.e. it read the remaining 300 MB. With `DockerHttpClient.execute` and `Response.close()` without closing the body first, close took **0 ms** (request aborted). So reads that stop early (stat, tail of a listing budget, cancelled download) must use the raw `DockerHttpClient` and close the `Response`, not the body.
- `execCreateCmd`/`execStartCmd`/`inspectExecCmd` map to `POST /containers/{id}/exec`, `POST /exec/{id}/start` (output as `Frame`s via a `ResultCallback`), `GET /exec/{id}/json` (exit code). Without stdin, docker-java sends exec start as a normal streamed POST (no `hijackedInput`).

## socket-proxy facts

- One regex per method (`-allowGET`, `-allowHEAD`, `-allowPOST`, ...), Go regexp syntax, "`^` and `$` are added automatically", unset method = disallowed (README).
- The regex is matched against `r.URL.Path` only (`handlehttprequest.go`), so the `?path=` query is not part of the match.
- Proxying is `httputil.NewSingleHostReverseProxy` (`main.go`), which handles `101 Switching Protocols` upgrades (`handleUpgradeResponse`) and flushes streaming responses with `ContentLength == -1` immediately (`reverseproxy.go`). The proxy's `http.Server` has no timeouts ("intentionally do not time out the client", `main.go`), so long downloads are not cut off.

## Comparison

| Need | `GET archive` (via raw `DockerHttpClient`) | `HEAD archive` | `exec` (`find`/`stat`/`tail`) | `export` |
|---|---|---|---|---|
| Stopped container | yes **[tested]** | yes **[tested]** | no, 409 **[tested]** | yes |
| Image without tools (distroless) | yes | yes | no | yes |
| Stat one path | header of a `GET`, then abort: ~ms **[tested]** | ideal, but **not sendable with docker-java 3.7.1** | `stat` | no |
| List direct entries | cost = whole subtree incl. file contents (tens of GB for model dirs); no early stop | no | cheap, cost ~ number of entries | whole filesystem |
| Read whole file / download | stream tar entry body, constant memory, cost = file size | - | `cat`, same cost, running only | - |
| Last N bytes | streams the whole file, keep last N | - | `tail -c N`: cheap | - |
| Failure modes | 404 path/container; huge transfers; must abort via `Response.close()` | - | 409 not running; command not found; output parsing differs GNU vs busybox; runs a process in the service (as root by default) | - |
| Proxy entries | `GET containers/{id}/archive` | `HEAD containers/{id}/archive` | `POST containers/{id}/exec`, `POST exec/{id}/start`, `GET exec/{id}/json` | `GET containers/{id}/export` |

## Recommendation

Use **`GET /containers/{id}/archive` as the one mechanism that always works**, sent through docker-java's low-level `DockerHttpClient` (the `ApacheDockerHttpClient` from `DockerClients`) so the adapter sees the `X-Docker-Container-Path-Stat` header and can abort with `Response.close()`:

- **stat:** `GET`, decode the stat header, `Response.close()` without reading the body.
- **download / whole file:** stat first (size, type for `Content-Length` and "is a file"), then `GET` the file and stream the single tar entry's bytes to the HTTP response; abort on client disconnect.
- **tail:** stream the file, keep a ring buffer of the last N bytes; cost is the file size, so cap it (e.g. refuse or warn above a size limit) — a limit decision for a later ticket.
- **directory listing:** parse tar headers, keep the depth-1 entries (name, type, size, mtime, link target), skip contents, under a **byte/time budget**; when the budget is exhausted, abort and show the entries found so far as "incomplete".

Add **`exec` as an optional fast path for listing (and tail) on running containers**: `find DIR -mindepth 1 -maxdepth 1 -exec stat -c FORMAT -- {} +` and `tail -c N -- FILE`, with argv (no shell, path as an argument), falling back to `archive` on 409, a missing command or a non-zero exit. It is what makes listing Ollama's model directory cheap while the service runs; the images in use (Ollama, llama.cpp, vLLM, Open WebUI) are Debian/Ubuntu based with coreutils. Whether to build it in the first slice or later, and the budget size, belong to the limits ticket. If the fast path is rejected, the archive-only design still meets every requirement except cheap listing of huge directories.

Do not use `HEAD` (not available in docker-java 3.7.1), `copyArchiveFromContainerCmd` for anything read partially (its close drains), `copyFileFromContainerCmd` (removed endpoint) or `export`.

### socket-proxy allow-list

Changes to `docker-proxy` in `server/compose.yaml` (the adapter README's list of API calls must be updated too):

Archive only:

```yaml
- -allowGET=(/v1\.[0-9]+)?/(_ping|containers/json|containers/[a-zA-Z0-9_.-]+/(json|logs|archive)|images/[^?]+/json)
```

With the exec fast path additionally:

```yaml
- -allowGET=(/v1\.[0-9]+)?/(_ping|containers/json|containers/[a-zA-Z0-9_.-]+/(json|logs|archive)|exec/[a-zA-Z0-9]+/json|images/[^?]+/json)
- -allowPOST=(/v1\.[0-9]+)?/(containers/create|containers/[a-zA-Z0-9_.-]+/(start|stop|restart|exec)|exec/[a-zA-Z0-9]+/start|images/create)
```

No `-allowHEAD` change is needed (docker-java cannot send HEAD); if a raw HEAD were ever used it would be `-allowHEAD=(/v1\.[0-9]+)?/(_ping|containers/[a-zA-Z0-9_.-]+/archive)`. `PUT .../archive` (write) stays disallowed, which also enforces the read-only rule at the proxy. Note that allowing `exec` lets the app run arbitrary commands in any container; the app can already create containers with arbitrary configuration, so this does not raise its privilege, but it widens what a compromised app can do without leaving traces in container configs.
