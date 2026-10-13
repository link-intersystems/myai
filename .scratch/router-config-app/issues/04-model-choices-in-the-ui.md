# Model choices in the UI

Type: grilling
Status: resolved

## Question

Where do the selectable models come from? Proposed while charting but not confirmed: dropdowns of the models installed on the matching Ollama server (GPU server for routes, CPU server for the router model). To decide: how the app knows which of its configured servers plays which role (today `dashboard.servers[]` has only name and url), what the UI shows for a configured model that is no longer installed, and whether free text is ever allowed.

## Answer

- **Source of choices.** Every model field is a dropdown of installed models, taken from the `/api/tags` list the app already fetches per server. A route's model is chosen from the main server's list, the router model from the router server's list.
- **Server roles.** Each entry in `dashboard.servers[]` gets an optional `role` property with the values `main` and `router`. Startup fails unless exactly one server carries each role. Servers without a role are dashboard-only. The packaged and the compose `application.yml` mark "AI Main" as `main` and "AI Router" as `router`.
- **Configured model no longer installed.** The UI keeps it selected and flags it "not installed". Saving is still allowed, with a warning.
- **No free text, ever.** When a server's model list cannot be loaded, the model fields that depend on it are read-only and show the current values; all other fields stay editable. A model that is not installed is pulled from the dashboard page first.
- **No filtering of the router model list.** It shows every model on the router server; the app does not try to detect `/v1/systemone` support.
- **Glossary.** Added **Main server** and **Router server** to `GLOSSARY.md`.
