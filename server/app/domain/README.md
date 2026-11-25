# myai-domain

Domain model of the myai app: Services, devices, routing strategies, profiles (`profile`: `LlmProfiles` with the feature switch and the active profile, and `LlmProfileWarnings`, the device-conflict warnings of a profile), image references (`ImageReference`: registry, repository and tag, with Docker Hub's defaults `docker.io`, `library/` and `latest`), registry credentials (`RegistryCredential`, one per `RegistryHost`, which maps every Docker Hub name to `docker.io`; the `Secret` prints as `****`) and their rules. JDK only.
