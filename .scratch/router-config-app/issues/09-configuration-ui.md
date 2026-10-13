# Configuration UI look and flow

Type: prototype
Status: resolved
Blocked by: 01, 03, 04

## Question

What does the router configuration page look like and how does editing flow: one form with a single save, or per-route edits; how routes are added, removed and marked default; how validation errors and missing models show up; how it sits next to the dashboard page?

## Answer

Verdict: **variant B, list and detail with one save.** The user chose it after flipping through three variants (A: one form with routes as table rows; B: list and detail; C: read-first cards saved one by one) and gave no change requests.

Prototype (primary source, never merged): branch `prototype/router-configuration-ui`, file `dashboard/src/main/resources/static/prototype-router-configuration.html`. Open it from disk with `?variant=B`. Local branch only, not pushed.

What variant B shows, which the spec takes over:

- **Layout.** A list on the left, the selected item's fields on the right. The first list item is "Classification" (router model and classifier instruction); below it one item per route showing name, model and a marker on the default route; "Add route" at the end of the list.
- **Route detail.** Name, model dropdown, criteria with a character counter, and the actions "Make default", "Move up", "Move down" and "Delete". Delete is disabled on the default route, with a hint to make another route the default first.
- **One save.** Edits collect in the page. A sticky bar shows "Unsaved changes" and the revision being edited, with "Discard" and "Save". Nothing is stored until Save.
- **Errors.** A refused save lists every problem in one block at the top; a successful save confirms the new revision.
- **Models.** A configured model that is not installed stays selected, marked "(not installed)" with a hint. When a server's model list cannot be loaded, its model fields are disabled with an explanation.
- **Save conflict.** A save against a changed stored revision is refused with a "reload" message, and the edits are not saved.
- **Unreadable stored file.** The page shows the error in place of the form, with "Reset to packaged default".
- **Next to the dashboard.** Both pages share the header style and carry two links, "Models" (the dashboard) and "Router" (this page), with the current one highlighted.

Not judged by the prototype: it was tested by script and chosen by the user in their browser, but never checked on a narrow screen, and it holds no real data.
