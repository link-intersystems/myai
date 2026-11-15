# myai-domain

Domain model of the myai app: LLM services, LLM devices, routing strategies, image references (`ImageReference`: registry, repository and tag, with Docker Hub's defaults `docker.io`, `library/` and `latest`), registry credentials (`RegistryCredential`, one per `RegistryHost`, which maps every Docker Hub name to `docker.io`; the `Secret` prints as `****`) and their rules. JDK only.
