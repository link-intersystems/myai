# myai-adapter-out-docker

`ContainerRuntimePort` on the Docker API (docker-java), at `myai.docker.host` (`unix:///var/run/docker.sock` or `tcp://docker-proxy:2375`). The core alone decides what plugins may not: container name `myai-<service id>`, network `myai.docker.network`, named volumes `myai-<service id>-<volume>`, and the labels `com.linkintersystems.myai.managed` / `.service` / `.fingerprint` / `.stop-timeout-seconds`. Only labelled containers are ever listed, stopped or removed. Missing images are pulled on create.

Docker API calls used (for a socket proxy allow-list): list containers, inspect image, pull image, create, start, stop, remove container, container logs, and `GET /containers/{id}/archive` (read only; `PUT` stays blocked).

`ContainerFilesPort` (`DockerContainerFilesPortImplementor`) reads container files through `GET /containers/{id}/archive?path=…` with docker-java's raw `DockerHttpClient`, for running and stopped containers: the `X-Docker-Container-Path-Stat` header tells a directory, file or symlink (followed up to 8 times); a listing keeps a directory's direct entries from the tar and stops when the read budget (time or bytes) runs out, marking the listing incomplete; a preview reads the first N bytes, or streams the file keeping the last N bytes and falls back to the first N when the budget runs out; a download streams the file's tar entry to the sink without buffering and without a budget. Closing the raw response aborts the transfer instead of draining it (docker-java's own `copyArchiveFromContainerCmd` would read the rest). `DockerContainerFilesPortImplementorIntegrationTest` needs the same daemon and image as below.

`DockerContainerRuntimePortImplementorIntegrationTest` needs a reachable Docker daemon (`-Dmyai.test.docker-host`) and the image `myai-test/busybox:1` (`-Dmyai.test.image`); it is skipped otherwise. Build the image without a registry from a static busybox (Debian `busybox-static`):

```bash
mkdir /tmp/bb && cp /bin/busybox /tmp/bb/ && cd /tmp/bb
printf 'FROM scratch\nCOPY busybox /bin/busybox\nRUN ["/bin/busybox","--install","-s","/bin"]\n' > Dockerfile
docker build -t myai-test/busybox:1 .
```
