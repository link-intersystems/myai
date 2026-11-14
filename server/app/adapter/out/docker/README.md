# myai-adapter-out-docker

`ContainerRuntimePort` on the Docker API (docker-java), at `myai.docker.host` (`unix:///var/run/docker.sock` or `tcp://docker-proxy:2375`). The core alone decides what plugins may not: container name `myai-<service id>`, network `myai.docker.network`, named volumes `myai-<service id>-<volume>`, and the labels `com.linkintersystems.myai.managed` / `.service` / `.fingerprint` / `.stop-timeout-seconds`. Only labelled containers are ever listed, stopped or removed. Missing images are pulled on create.

Docker API calls used (for a socket proxy allow-list): list containers, inspect image, pull image, create, start, stop, remove container, container logs, `GET /containers/{id}/archive` (read only; `PUT` stays blocked), and for container files on running containers exec: `POST /containers/{id}/exec`, `POST /exec/{id}/start`, `GET /exec/{id}/json` (this lets the app run any command in an LLM service container).

`ContainerFilesPort` (`DockerContainerFilesPortImplementor`) reads container files through `GET /containers/{id}/archive?path=…` with docker-java's raw `DockerHttpClient`, for running and stopped containers: the `X-Docker-Container-Path-Stat` header tells a directory, file or symlink (followed up to 8 times); a listing keeps a directory's direct entries from the tar and stops when the read budget (time or bytes) runs out, marking the listing incomplete; a preview reads the first N bytes, or streams the file keeping the last N bytes and falls back to the first N when the budget runs out; a download streams the file's tar entry to the sink without buffering and without a budget. On a running container a listing runs `find DIR/. -mindepth 1 -maxdepth 1 -exec stat -c FORMAT -- {} +` and a tail `tail -c N -- FILE` through exec (argv, no shell; GNU and busybox output), so neither depends on the read budget; a stopped container, a missing tool, a non-zero exit, a timeout (the budget's time) or more than 64 MB of output fall back to the archive. `DockerContainerFilesPortImplementorExecIntegrationTest` runs them on busybox; `-Dmyai.test.image=<image>` (forwarded to the test JVM) runs all of them on another image, e.g. one with GNU coreutils. Closing the raw response aborts the transfer instead of draining it (docker-java's own `copyArchiveFromContainerCmd` would read the rest). `DockerContainerFilesPortImplementorIntegrationTest` needs the same daemon and image as below.

`DockerContainerRuntimePortImplementorIntegrationTest` needs a reachable Docker daemon (`-Dmyai.test.docker-host`) and the image `myai-test/busybox:1` (`-Dmyai.test.image`); it is skipped otherwise. Build the image without a registry from a static busybox (Debian `busybox-static`):

```bash
mkdir /tmp/bb && cp /bin/busybox /tmp/bb/ && cd /tmp/bb
printf 'FROM scratch\nCOPY busybox /bin/busybox\nRUN ["/bin/busybox","--install","-s","/bin"]\n' > Dockerfile
docker build -t myai-test/busybox:1 .
```
