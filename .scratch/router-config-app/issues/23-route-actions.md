# 23: Add, delete, reorder routes and choose the default route

**What to build:** The operator can shape the route table itself: add a route, delete one, move a route up or down, and make any route the default route. These are edits like any other: they collect on the page and take effect with the one save.

**Blocked by:** 22 (Edit and save classification and existing routes)

**Status:** ready-for-agent

Spec: [spec.md](../spec.md)

- [ ] "Add route" adds an empty route to the list and selects it; it must be completed to pass the save
- [ ] "Delete" removes the selected route; it is disabled on the default route, with a hint to make another route the default first
- [ ] "Make default" moves the default-route marker to the selected route
- [ ] "Move up" and "Move down" change the order, and the saved document keeps that order
- [ ] A save with no routes or more than 24 routes is refused with that problem listed
- [ ] A save that would leave `defaultRoute` naming a missing route is refused on the server, whatever the page allowed
- [ ] A router configuration with a single route can be saved
- [ ] Tests cover these through the app's HTTP endpoints
