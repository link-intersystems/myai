# 09 Updateable badge

Status: ready-for-agent
Blocked by: 08

Spec: [../spec.md](../spec.md), "Updateable"

## What

Compute Updateable when a page renders, from the saved image setting and the stored result, and show the badge on the dashboard card and on `/services/{id}`. For floating tags, read the running image's digest (image inspect `RepoDigests`) through the container runtime port.

## Acceptance criteria

- [ ] Versioned: updateable when a higher version of the same variant exists; saving a newer version clears it at once.
- [ ] Floating: updateable when the registry digest differs from the running digest.
- [ ] Unknown tag, no `ImageVersioning`, a result from another repository, or the feature off: no badge.
- [ ] Docker API calls in `adapter/out/docker/README.md` still match the `docker-proxy` allow-list.
