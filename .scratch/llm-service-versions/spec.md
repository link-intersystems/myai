# Spec: LLM service image versions

Map: [LLM service image versions](map.md). Terms: **Image version**, **Variant**, **Floating image version**, **Updateable**, **Update check**, **Restart required** (`GLOSSARY.md`).

## Goal

The app regularly runs an update check for every managed LLM service and marks a service **updateable** when its registry has a newer image version of the same variant. The service page gets a "Browse versions" button that opens a dialog listing the image versions; picking one only sets the image setting, so the service shows *restart required*. Nothing is pulled or restarted automatically.

## Behaviour

### Feature switch and interval

- Admins switch the feature on and off on `/services`; it is **on by default**. The check interval sits next to the switch, default **daily**.
- Off: no scheduled checks, no badges, no "Browse versions" button. Stored check results are kept. Switching it on runs a check right away.

### Update check

- Covers every managed LLM service, stopped ones too. External LLM services have no image and are never checked.
- Services whose images share a repository share one registry request per run; each service still gets its own stored result.
- On app start, a check runs only if the last one is older than the interval.
- A result counts only for the repository it was fetched from. If the image setting moves to another repository, the service shows no badge until the next check or dialog fetch.
- Only public registries with anonymous access: Docker Hub and ghcr.io.

### Updateable

Computed when a page renders, never stored. It uses the saved image setting and the stored tags:

- **Versioned tag**: updateable when a tag of the same variant has a higher version in the plugin's order. Saving a newer version clears it at once; *restart required* then takes over until the restart.
- **Floating tag** (e.g. `latest`): updateable when the registry digest of the tag differs from the digest of the image the service runs (image inspect `RepoDigests`). It clears only after a restart that pulled the new image.
- **Unknown tag**, or a service type without `ImageVersioning`: never updateable.

The "Updateable" badge shows on the dashboard card and on `/services/{id}`.

### Failures

- 10 s timeout per registry request.
- A failed check (unreachable, timeout, `429`) keeps the last successful tags and records the error and its time. A failure never sets or clears Updateable.
- The error is shown to admins on `/services` and in the dialog.
- After a `429`, the next scheduled check waits at least until `Retry-After` has passed. The dialog still fetches.

### "Browse versions" dialog

Decided with the prototype in [the dialog ticket](issues/04-browse-versions-dialog-prototype.md) ([prototype](prototype/prototype-browse-versions.html)).

- Shown for managed LLM services to whoever may edit the service's settings, next to the image setting. Opening it starts a fresh fetch, and the fetched result is stored as the service's check result (so the badge updates too).
- A modal (`<dialog>`) with a header showing:
  - the repository
  - the current variant, or "floating tag, pick a version to pin it"
  - the "show all tags" switch, off by default; without `ImageVersioning` it is replaced by a note that all tags are shown and the service is never updateable
  - the time of the last fetch, a Refresh button and a "Newest first" button
- A table with the columns **tag** and **published date**, sortable by the column headers. The default order is the plugin's version order, newest first.
  - The current version is marked "current"; floating and unknown tags are labelled.
  - A missing date (ghcr.io) shows "—".
- What the table lists:
  - with "show all tags" off: the tags of the current variant
  - for a service on a floating tag: all versioned tags plus the floating ones
  - unknown tags only with "show all tags" on
- Clicking a row other than the current one highlights it and shows a **detail view** below the table: full image reference, published date, digest, current tag, and a **Use** button.
- **Use** closes the dialog and only fills the image field. The page shows "Unsaved: image <current> → <picked>. Save to apply; the service then needs a restart." **Save** stores it as usual, and the state shows *restart required*.
- Loading: a spinner with "Fetching tags from Docker Hub/ghcr.io…"; the stored result stays visible while it loads.
- Errors: "The registry could not be reached." / "Docker Hub is rate-limiting anonymous requests; try again in about <Retry-After>.", both above the stored result, if any.

## Design

### plugin-api 1.4 (`myaiPluginApiVersion` and `MyaiPlugin.API_VERSION` 1.3 → 1.4, backward compatible)

The optional interface `ImageVersioning`, which a `ManagedLlmServiceType` may also implement ([plugin-api ticket](issues/02-plugin-api-image-versions.md)):

- `Settings withImage(Settings settings, String image)`: applies a pick using the plugin's own settings key.
- `Optional<ImageTag> imageTag(String tag)` returns a versioned tag (variant, possibly empty, plus an orderable version), a floating tag, or empty for an unknown tag. The **default implementation** reads the leading dotted numbers as the version and the rest after `-` as the variant, and treats `latest` and `main` as floating.
- The current image is `containerSpec(config).image()`; no new method.
- Candidates come only from the repository of the current image.
- Ollama, Strata, Open WebUI and SearXNG implement only `withImage`.

### Registry access ([registry research](research/01-registry-tag-apis.md))

- OCI registry API, anonymous token from the `WWW-Authenticate` realm, `tags/list` paginated by `Link`/`n`+`last`, digest from a manifest `HEAD` (`Docker-Content-Digest`, index digest; HEAD does not count against Docker Hub's 100 GETs per 6 h).
- Docker Hub dates from the Hub API `tags` (`tag_last_pushed`). ghcr.io gets no dates anonymously, so the date stays empty.
- Running digest: image inspect `RepoDigests`, already allowed by `docker-proxy`. The registries are called by the app directly over HTTPS, not through `docker-proxy`.

### Core (hexagonal)

- `domain`: the check result per service (time, repository, tags with date and digest, last error with time and `Retry-After`) and the Updateable rule.
- `port/out`:
  - an image registry port (list tags with dates and digests of a repository)
  - a check-result repository port
  - a feature-settings port (switch and interval)
  - an image digest lookup on the container runtime (`RepoDigests` of the service's image)
  - each with a `*PortMock`
- `port/in`: browse a service's image versions (fetch, store, return the view), run the update check, read and change the feature settings. Updateable reaches `LlmServiceStatus`/`ServiceCard`.
- `application`: the update check service (one request per repository, failure handling, `Retry-After`), the browse use case, Updateable computation, and the call to `ImageVersioning.withImage` when the edited image is saved. Without the interface: all tags listed, never updateable.
- `adapter/out`:
  - the registry adapter on the JDK `HttpClient` (new module `adapter/out/registry`, or part of `adapter/out/http`)
  - check results and feature settings as JSON files in `myai.data-dir` (`adapter/out/file`, e.g. `image-update-checks.json`, `image-update-settings.json`)
  - the digest lookup in `adapter/out/docker`
- `adapter/in/scheduler`: triggers the check on the configured interval (checks every minute whether one is due, so interval changes need no restart).
- `adapter/in/web`:
  - the switch, interval and last errors on `/services`
  - the badge on the dashboard card and on `/services/{id}`
  - the dialog on `service.html`, with a JSON endpoint `GET /services/{id}/image-versions` for the fetch; Use is client-side, Save is the existing form post
- `boot`: wiring, `RunningMyai` semi-integration tests with the port mocks.
- Docs: module READMEs, `server/app/README.md` (properties, pages), `server/app/adapter/out/docker/README.md` if Docker API calls change.

## Implementation slices

1. plugin-api 1.4: `ImageVersioning`, `ImageTag`, default classification; `withImage` in Ollama, Strata, Open WebUI and SearXNG.
2. Registry adapter (Docker Hub and ghcr.io: tags, dates, digests, pagination, `429`/`Retry-After`, timeout).
3. Check result storage, feature settings, the update check service and scheduler, with the switch and interval on `/services`.
4. Updateable and the running digest: the badge on the dashboard card and on `/services/{id}`, errors on `/services`.
5. The "Browse versions" dialog with the fetch endpoint and Use → image field.

Slice 3 depends on 1 and 2; 4 on 3; 5 on 3.

## Out of scope

- Private registries and registry credentials.
- Automatically pulling or restarting a service on a new version.
- External LLM services.
