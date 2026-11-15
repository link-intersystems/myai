# How should the "Browse versions" dialog look and behave?

Type: prototype
Status: resolved
Blocked by: 01
Parent: [LLM service image versions](../map.md)

## Question

Prototype the dialog on the service page:

- a sortable table with columns tag and published date, defaulting to the plugin's order with the newest first;
- a "show all tags" switch, off by default, and a marker on the current version;
- how a version is picked, and how the page shows that a pick leads to *Restart required*;
- loading and error states while the registry is fetched.

## Answer

Prototype: [prototype/prototype-browse-versions.html](../prototype/prototype-browse-versions.html) (three variants; open it by double-click). The user chose variant A's dialog combined with variant C's detail view:

- **Modal dialog** (native `<dialog>`, as elsewhere in the app), opened by "Browse versions" next to the image setting; opening it starts a fresh fetch.
- **Header**: the image repository, the current variant (or "floating tag, pick a version to pin it"), the "show all tags" switch (hidden when the plugin has no `ImageVersioning`; then a note says all tags are shown and the service is never updateable), the time of the last fetch, a Refresh button and a "Newest first" button that restores the plugin's version order.
- **Table**: columns tag and published date, sortable by clicking the column header; the current version carries a "current" marker; floating and unknown tags are labelled; a missing date (ghcr.io) shows "—".
- **Selecting a version**: clicking a row (not the current one) highlights it and shows a **detail view** below the table: full image reference, published date, digest and the current tag, with a **Use** button.
- **Picking**: Use closes the dialog and only fills the image field; the page shows "Unsaved: image <current> → <picked>. Save to apply; the service then needs a restart." **Save** stores it, and the state shows *restart required*. Nothing is saved or restarted from inside the dialog.
- **Loading**: a spinner with "Fetching tags from Docker Hub/ghcr.io…"; while it loads, the last result stays visible if there is one.
- **Errors**: unreachable registry → "The registry could not be reached."; `429` → "Docker Hub is rate-limiting anonymous requests; try again in about <Retry-After>." Both keep showing the tags from the last check, if any.
- Rejected: saving straight from the dialog (B), and a side panel (C's layout).
