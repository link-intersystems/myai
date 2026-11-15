# 10 "Browse versions" dialog

Status: ready-for-agent
Blocked by: 08

Spec: [../spec.md](../spec.md), "Browse versions dialog"; [prototype](../prototype/prototype-browse-versions.html)

## What

A "Browse versions" button next to the image setting on `service.html` for those who may edit the service's settings, opening the modal dialog described in the spec. `GET /services/{id}/image-versions` fetches fresh, stores the result as the service's check result and returns the view. Use fills the image field client-side; the existing Save applies it via `ImageVersioning.withImage`.

## Acceptance criteria

- [x] Sortable tag/published table, newest first by plugin order, "current" marker, floating/unknown labels, "—" for missing dates.
- [x] "show all tags" off by default; the floating-tag and no-`ImageVersioning` cases list tags as the spec says.
- [x] Clicking a row shows the detail view (image, date, digest, current tag) with Use; Use only fills the field and shows the unsaved note; Save leads to *restart required*.
- [x] Spinner while loading with the stored result visible; error and rate-limit messages above the stored result.
- [x] Hidden when the feature is off or the service is external.

## Comments

Implemented: `BrowseImageVersionsPort` (`versions`: fresh fetch stored as the check, view with plugin rank, kind, current marker, shown-by-default; `digestOf` for the detail view); `LlmServiceEditor.imageVersions` (managed and check on); `LlmServiceChanges.pickedImage` applied through `ImageVersioning.withImage` on save; `ImageVersionsController` (JSON); dialog in `service.html` with `image-versions.js` (sort by column, Newest first, show all tags, Refresh, spinner, errors, detail view with digest, Use fills the hidden `service-image` field and the plugin's `image` field). Also fixed: a failed digest lookup of a floating tag no longer drops the fetched tags. Tests: browse component test, edit with picked image, boot tests for page, JSON, digest, save and switched-off. The dialog script has only had a syntax check (`node --check`); it was not run in a browser. `./gradlew build` passes.
