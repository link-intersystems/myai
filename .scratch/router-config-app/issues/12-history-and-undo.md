# History and undo for configuration changes

Type: grilling
Status: resolved

## Question

Does the myai app keep earlier saved configurations so a bad save can be undone? Already decided: edits can be discarded before saving, a save is refused when it breaks a rule or meets a changed revision, and an unreadable file can be reset to the packaged default. Still open: after a valid but wrong save there is no way back. Options are none, one previous revision kept on the volume, or a full history with a restore action.

## Answer

The user answered the last three questions with a single "yes", taken as agreement to all three.

- **History as files, no restore in the page.** The app keeps earlier saved configurations as plain files on the volume. Going back means copying an old file over `router-configuration.json` by hand; the app reads the file on every request, so the copy takes effect at once.
- **Which files.** Every save first copies the file it is about to replace to `history/router-configuration-<revision>.json` on the volume. The 20 most recent are kept; older ones are deleted.
- **Reset.** "Reset to packaged default" also files the replaced configuration into `history/` when it is readable. An unreadable file is kept aside as already decided in [Persistence on the mounted volume](10-persistence-on-the-volume.md).
- **Hand edits.** They leave no history entry.
- **Revision after a manual restore.** A restored file carries its old, lower `revision`, so a later save can reuse a number already in `history/`. The app overwrites the history file with that number; revisions are not kept unique.
