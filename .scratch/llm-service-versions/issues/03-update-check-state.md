# Where does the result of an update check live, and how does "updateable" change over time?

Type: grilling
Status: resolved
Blocked by: 02
Parent: [LLM service image versions](../map.md)

## Question

- Is the last check result per service persisted or kept in memory, and how does it survive a restart of the app?
- When does "updateable" clear: on picking a version, or on restarting with it?
- What is shown when a check fails, or when the registry is slow, unreachable or rate-limiting (`429`, `Retry-After`)?
- Are registry results cached between the scheduled check and opening the dialog?
- What happens when the feature is switched off?

## Answer

- **One stored result per managed LLM service**, persisted in a JSON file in the data directory (e.g. `image-update-checks.json`): time of the check, the repository it was fetched from, the tags (with dates and digests), and the last error with its time. On app start, a check runs only if the last one is older than the interval.
- **Updateable is computed, not stored**: from the saved image setting and the stored tags, when a page renders. Picking and saving a newer version clears it at once; *restart required* takes over until the restart. For a floating tag it compares the registry digest with the digest of the image the service runs, so it clears only after a restart that pulled the new image.
- **Failures** (unreachable registry, 10 s timeout per request, `429`): the last successful tags are kept, the error and its time are recorded and shown to admins on `/services` and in the dialog. A failure never sets or clears Updateable. After a `429`, the next scheduled check waits at least until `Retry-After`; the dialog still fetches and shows the rate-limit message with the last result.
- **No separate cache**: the dialog always fetches fresh and writes the result as the service's new check result (so the badge updates too); the stored result is shown while the fetch runs.
- **Scope of a check**: every managed LLM service, stopped ones too; services sharing an image repository share one registry request per run.
- **Repository change**: a result counts only for the repository it was fetched from; after the image setting moves to another repository there is no badge until the next check or dialog fetch.
- **Feature off**: no scheduled checks, no badges, no "Browse versions" button; stored results are kept. Switching it on runs a check right away. Removing a service removes its result.
