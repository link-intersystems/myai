# LLM service image versions

Label: wayfinder:map

## Destination

A spec at `.scratch/llm-service-versions/spec.md`, ready to split into implementation tickets: the app regularly checks a managed LLM service's registry for newer image versions and marks the service **updateable**. The service page gets a "Browse versions" button that opens a dialog listing the available image versions.

## Notes

- Domain: myai app (`server/app/`), hexagonal; ADR 0002 (plugins decide, core acts), ADR 0003 (plugin pages). Terms: **Image version**, **Updateable** (`GLOSSARY.md`).
- Grilling tickets: call the skills "grilling" and "domain-modeling".
- Settled while charting:
  - An image version is the image tag; only managed LLM services have one.
  - Picking a version only sets the image setting, so the service shows *Restart required*. Nothing restarts automatically.
  - "Newer" counts only tags of the same variant. The LLM service type plugin decides which tags match and how they are ordered; the core fetches the tags.
  - Admins can switch the feature on and off; it is on by default. The switch and the check interval (default daily) sit on `/services`, for admins.
  - A fresh fetch also happens whenever the dialog opens.
  - The "Updateable" badge shows on the dashboard card and on `/services/{id}`.
  - Whoever may edit the service's settings may browse and pick versions.
  - Dialog: a sortable table with columns tag and published date. It sorts by the plugin's version order (newest first) by default, shows the same variant by default with a "show all tags" switch, and marks the current version.
  - Floating tags (e.g. `latest`): the service is updateable when the registry digest differs from the digest of the image it runs.
  - Only public registries with anonymous access (Docker Hub, ghcr.io) are supported.
  - Images the plugin cannot place in a variant: their tags are still listed, but the service is never marked updateable.

## Decisions so far

- [How do Docker Hub and ghcr.io expose an image's tags, publish dates and digests anonymously?](issues/01-registry-tag-apis.md): both list tags and digests through the OCI registry API (manifest HEAD, free on Hub); only Docker Hub gives per-tag push dates anonymously (`tag_last_pushed`); ghcr.io dates need a token, so the fallback is the build date or none; `RepoDigests` via the already-allowed image inspect.
- [What does an LLM service type tell the core about its image versions?](issues/02-plugin-api-image-versions.md): optional `ImageVersioning` interface (plugin-api 1.4) with `withImage` and a default `imageTag` classification (versioned/floating/unknown); current image from `ContainerSpec`; same repository only.
- [How should the "Browse versions" dialog look and behave?](issues/04-browse-versions-dialog-prototype.md): modal with a sortable tag/date table; a selected row opens a detail view (image, date, digest) with **Use**, which only fills the image field; Save applies it, then *restart required*; spinner while fetching, errors keep the last result.
- [Where does the result of an update check live, and how does "updateable" change over time?](issues/03-update-check-state.md): one persisted check result per service (tags, repository, last error); Updateable computed from the saved image setting, clears on save (floating: after restart); failures and `429` keep the last result; the dialog's fetch writes the same result; off keeps results.
- [Write the spec for LLM service image versions](issues/05-write-spec.md): [spec.md](spec.md) written; five slices: plugin-api 1.4, registry adapter, check storage and scheduler, Updateable badge, dialog.

## Not yet specified


## Out of scope

- Private registries and registry credentials.
- Automatically pulling or restarting a service on a new version.
- External LLM services (they have no image).
