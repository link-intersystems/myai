# 22: Edit and save classification and existing routes

**What to build:** The operator can change the router model, the classifier instruction, and each existing route's name, model and criteria on the page, and save all edits with one action. Models are chosen from the installed models of the server with the matching role. A save either stores everything and raises the revision, or stores nothing and says exactly why. See "Rules for a valid router configuration", "Myai app: router configuration page" and "Myai app: cross-site requests" in the spec.

**Blocked by:** 21 (Router configuration page, read-only)

**Status:** ready-for-agent

Spec: [spec.md](../spec.md)

- [ ] Route model dropdowns list the main server's installed models and the router model dropdown the router server's; there is no free-text entry
- [ ] A configured model that is not installed stays selected, is marked "(not installed)" with a hint, and does not prevent saving
- [ ] When a server's model list cannot be loaded, the model fields that depend on it are disabled and show the current value, and all other fields stay editable and saveable
- [ ] Edits collect on the page; a sticky bar shows whether there are unsaved changes and the revision being edited, with "Discard" and "Save"
- [ ] A valid save stores the document, increases the revision by one, and is confirmed on the page; `current.json` returns the new document
- [ ] A save that breaks any rule (name format, duplicate name, required fields, 300-character limits) stores nothing and lists every problem in one block
- [ ] Renaming the default route keeps it the default route
- [ ] A save whose loaded revision differs from the stored one is refused with a message to reload, and stores nothing
- [ ] The stored file is replaced by writing a temporary file and renaming it
- [ ] A state-changing request under `/router/` whose `Origin` or `Sec-Fetch-Site` header shows another site is rejected
- [ ] The behaviour for a state-changing request carrying neither header is confirmed with the operator before it is implemented
- [ ] Tests cover saving, each rule, the conflict and the cross-site rejection through the app's HTTP endpoints
