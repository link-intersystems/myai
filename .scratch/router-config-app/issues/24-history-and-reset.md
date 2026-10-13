# 24: History files and reset to the packaged default

**What to build:** The operator has a way back after a bad save and a one-click recovery from a broken file. Every time the stored router configuration is replaced, the old one is kept as a file next to it. When the stored file cannot be used, the page offers to reset it to the packaged default without destroying what was there. See "Myai app: storage" in the spec.

**Blocked by:** 22 (Edit and save classification and existing routes)

**Status:** ready-for-agent

Spec: [spec.md](../spec.md)

- [ ] Before a save replaces the stored file, that file is copied to `history/router-configuration-<revision>.json` in the data directory
- [ ] Only the 20 most recent history files are kept
- [ ] A history file with the same revision number is overwritten
- [ ] Copying a history file over the stored file by hand is served on the next request
- [ ] The unreadable-file page has a "Reset to packaged default" action
- [ ] Reset renames an unreadable file aside and writes the packaged default; a readable but rule-breaking file is filed into `history/` first
- [ ] After a reset the page shows the packaged default and `current.json` returns it
- [ ] The reset action is covered by the cross-site check
- [ ] Tests cover history, the limit of 20 and reset through the app's HTTP endpoints
- [ ] The app's README explains how to restore an earlier router configuration by hand
