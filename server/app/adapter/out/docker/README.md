# myai-adapter-out-docker

`ContainerRuntimePort` on the Docker API (docker-java), at `myai.docker.host` (`unix:///var/run/docker.sock` or `tcp://docker-proxy:2375`). The core alone decides what plugins may not: container name `myai-<service id>`, network `myai.docker.network`, named volumes `myai-<service id>-<volume>`, and the labels `com.linkintersystems.myai.managed` / `.service` / `.fingerprint` / `.stop-timeout-seconds`. Only labelled containers are ever listed, stopped or removed. Missing images are pulled on create.

Docker API calls used (for a socket proxy allow-list): list containers, inspect image, pull image, create, start, stop, remove container, container logs.

`DockerContainerRuntimePortImplementorIntegrationTest` needs a reachable Docker daemon (`-Dmyai.test.docker-host`) and the image `myai-test/busybox:1` (`-Dmyai.test.image`); it is skipped otherwise. Build the image without a registry from a static busybox (Debian `busybox-static`):

```bash
mkdir /tmp/bb && cp /bin/busybox /tmp/bb/ && cd /tmp/bb
printf 'FROM scratch\nCOPY busybox /bin/busybox\nRUN ["/bin/busybox","--install","-s","/bin"]\n' > Dockerfile
docker build -t myai-test/busybox:1 .
```
