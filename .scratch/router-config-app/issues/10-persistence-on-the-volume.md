# Persistence on the mounted volume

Type: grilling
Status: resolved
Blocked by: 01

## Question

How does the myai app store the router configuration on its volume: file name and format (same JSON as the endpoint?), seeding from the packaged default when the volume is empty, safe writes, what happens when someone edits the file by hand or two browser tabs save at once, and what the app does when the stored file is unreadable?

## Answer

- **File and format.** One file, `router-configuration.json`, holding exactly the JSON document the endpoint serves.
- **Volume.** Compose gives `myai-app` a named Docker volume `myai-app-data` mounted at `/data`. The directory comes from the `myai.data-dir` property, default `./data` for local `bootRun`.
- **Committed default file.** `server/router/default-router-configuration.json`. The router image copies it; the Gradle build bundles it into the app's jar.
- **Seeding.** At startup the app writes a copy of the packaged default (revision `0`) when the file does not exist. It never touches an existing file at startup.
- **Safe writes.** Every save writes a temporary file in the same directory and renames it over the real one.
- **Hand edits.** The app reads the file from disk on every request and does not cache it, so a hand edit takes effect immediately. A hand-edited file is validated on read like any other.
- **Two tabs.** A save carries the `revision` the page was loaded with and is rejected with a "the configuration changed, reload" message when the stored revision differs.
- **Unreadable or invalid file.** The app keeps running and leaves the file untouched. `current.json` answers 503, so the router keeps its last configuration. The configuration page shows the error and offers "reset to packaged default", which renames the bad file aside before writing the default.

Known gap, not put to the user: a hand edit that leaves `revision` unchanged is not noticed by the two-tabs check, so a page loaded before the hand edit can overwrite it.
