# 21: Router configuration page, read-only

**What to build:** The operator can see the router configuration in the browser at `/myai/router/`. The page uses the list-and-detail layout chosen from the prototype (variant B on branch `prototype/router-configuration-ui`): "Classification" first, then one item per route with its name, its model and a marker on the default route; selecting an item shows its fields on the right. Nothing can be changed yet. The dashboard and this page link to each other. To know which Ollama server serves route models and which runs the router model, each configured server can carry a role.

**Blocked by:** 19 (Myai app stores and serves the router configuration)

**Status:** ready-for-agent

Spec: [spec.md](../spec.md)

- [ ] `/router/` renders the stored router configuration: router model, classifier instruction, and every route's name, model and criteria, with the default route marked and the revision shown
- [ ] Selecting a list item shows that item's fields; the fields are not editable in this ticket
- [ ] Both pages share the header style and carry the links "Models" and "Router", with the current page highlighted; the links work under `/myai/` and locally
- [ ] Servers accept an optional `role` of `main` or `router`; the packaged and the server's application config mark "AI Main" as `main` and "AI Router" as `router`
- [ ] Startup fails with a clear message unless exactly one server has each role; servers without a role still appear on the dashboard
- [ ] When the stored file is unreadable or breaks a rule, the page shows the error in place of the configuration
- [ ] The page's assets are served under `/router/`
- [ ] Tests cover the page content, the role rules and the unreadable-file case through the app's HTTP endpoints
