# Build: list and tail through exec on running containers

Type: task
Status: open
Blocked by: 06
Parent: [Container file browser](../map.md)

## Question

In the Docker adapter: on running containers list with `find DIR -mindepth 1 -maxdepth 1 -exec stat -c FORMAT -- {} +` and tail with `tail -c N -- FILE` (argv, no shell), falling back to the archive on 409, a missing command or a non-zero exit; the "listed completely while the service runs" note only where exec applies; docker-proxy `-allowPOST` `containers/{id}/exec`, `exec/{id}/start` and `-allowGET` `exec/{id}/json`, API list in `adapter/out/docker/README.md`. Done when `./gradlew build` passes, with the exec parsing covered by tests and one manual check against a real container noted in the answer.
