# 10 "Browse versions" dialog

Status: ready-for-agent
Blocked by: 08

Spec: [../spec.md](../spec.md), "Browse versions dialog"; [prototype](../prototype/prototype-browse-versions.html)

## What

A "Browse versions" button next to the image setting on `service.html` for those who may edit the service's settings, opening the modal dialog described in the spec. `GET /services/{id}/image-versions` fetches fresh, stores the result as the service's check result and returns the view. Use fills the image field client-side; the existing Save applies it via `ImageVersioning.withImage`.

## Acceptance criteria

- [ ] Sortable tag/published table, newest first by plugin order, "current" marker, floating/unknown labels, "—" for missing dates.
- [ ] "show all tags" off by default; the floating-tag and no-`ImageVersioning` cases list tags as the spec says.
- [ ] Clicking a row shows the detail view (image, date, digest, current tag) with Use; Use only fills the field and shows the unsaved note; Save leads to *restart required*.
- [ ] Spinner while loading with the stored result visible; error and rate-limit messages above the stored result.
- [ ] Hidden when the feature is off or the service is external.
