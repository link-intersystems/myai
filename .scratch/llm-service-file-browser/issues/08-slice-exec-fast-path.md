# Build: list and tail through exec on running containers

Type: task
Status: resolved
Blocked by: 06
Parent: [Container file browser](../map.md)

## Question

In the Docker adapter: on running containers list with `find DIR -mindepth 1 -maxdepth 1 -exec stat -c FORMAT -- {} +` and tail with `tail -c N -- FILE` (argv, no shell), falling back to the archive on 409, a missing command or a non-zero exit; the "listed completely while the service runs" note only where exec applies; docker-proxy `-allowPOST` `containers/{id}/exec`, `exec/{id}/start` and `-allowGET` `exec/{id}/json`, API list in `adapter/out/docker/README.md`. Done when `./gradlew build` passes, with the exec parsing covered by tests and one manual check against a real container noted in the answer.

## Answer

Built test-first, 2026-11-14; `./gradlew build` passes. Seams agreed with the user: Docker integration on a running container, parser unit test, boot semi-integration.

- Docker adapter: `ContainerExec` (exec with argv, stdout only, exit code via inspect, timeout = the budget's time, at most 64 MB of output; any failure → empty) and `StatListing` (parses `find DIR/. -mindepth 1 -maxdepth 1 -exec stat -c '%F\t%s\t%Y\t%n\t%N' -- {} +`, GNU and busybox: name from `%n`, link target from `%N` unquoted, "regular empty file" is a file). `DockerContainerFilesPortImplementor` lists and tails (`tail -c N -- FILE`, only when the file is larger than N) through exec when the container runs, else or on failure through the archive. `DIR/.` makes `find` follow a symlinked directory.
- Page: "It is listed completely while the service runs." after "Listing incomplete" only when the service is stopped.
- docker-proxy: `-allowPOST` gains `containers/{id}/exec` and `exec/{id}/start`, `-allowGET` `exec/{id}/json`; READMEs updated. The docker module's tests now forward `-Dmyai.test.docker-host`/`-Dmyai.test.image` to the test JVM (checked: an unknown image skips them).
- Manual check against a real container: Docker Hub is blocked in the sandbox, so instead of `debian:trixie-slim` a local image `myai-test/gnu:1` with the host's GNU findutils 4.10.0 / coreutils 9.7 (`find`, `stat`, `tail`, `sleep`, `true` plus their libraries, `docker import`) ran `DockerContainerFilesPortImplementorExecIntegrationTest`: 4/4 passed (complete listing beyond the budget, symlinked directory, tail beyond the budget, fallback without tools). Not checked against a real Ollama/Strata/vLLM container.
