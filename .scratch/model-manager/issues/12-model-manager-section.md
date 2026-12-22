# 12 Model manager section on the service page

Status: ready-for-agent
Blocked by: 11

Spec: [../spec.md](../spec.md), "The section"; [prototype](../prototype/prototype-model-manager.html) (`?variant=C`)

## What

The "Models" section on `/services/{id}` for service types with `ModelManagement`, as in variant C of the prototype. It has free and total space beside the heading, the disk bar of model segments plus free space (with other data as text), the legend, the detail card with Resume and Remove, the dropdown install field marking installed models, and the operations list. It polls a status endpoint while operations exist. The on/off switch is on the settings page and only admins can change it (the check is in the controller). The `installedModels` template variable is passed to plugin templates.

## Acceptance criteria

- [ ] Endpoints for install, remove (with the route confirmation), cancel, dismiss and status; non-GET requests pass `CrossSiteRequestGuard`.
- [ ] The bar scales segments to the measured storage, with a minimum segment width, and shows a warning colour below 10 % free.
- [ ] Marks: *incomplete*, *selected*, *loaded*. Remove for Strata's selected model is disabled with the hint "selected; choose another model first".
- [ ] The section is hidden when switched off. The switch is read-only for non-admins and refused by the server for them.
- [ ] While stopped: the task-container note, and "listing…" while listing.
- [ ] Boot semi-integration tests with `RunningMyai` for listing, install with progress, cancel, the switch, and the admin check.
- [ ] `server/app/README.md` mentions the section.
