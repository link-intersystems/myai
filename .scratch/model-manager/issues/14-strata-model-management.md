# 14 Strata ModelManagement

Status: ready-for-agent
Blocked by: 11

Spec: [../spec.md](../spec.md), "Plugins: Strata"; [research](../research/01-strata-model-storage.md)

## What

Implement `ModelManagement` in the Strata plugin:
- **List:** read `/data/install/strata-<tag>.json` and check that the files it names exist (`.part*` means incomplete). Size = model folder plus pack, with shared files excluded.
- **Install:** `setup.py --yes --no-start` for the tag, parsing progress from `=== Step N ===` and `<file>: x / y GB (p%)`.
- **Remove:** delete the tag's model folder, pack and run config.
- **Name check:** the tag format `family/size`.
- **Marks:** mark installed models in the model suggestions of the settings page.

## Acceptance criteria

- [ ] First verify that `setup.py --no-start` runs on its own in a task container, and that removing a non-selected tag's files while Strata serves another is safe. If removing while serving isn't safe, the plugin refuses it while running and the spec is updated.
- [ ] The selected model is never removed (the core already refuses; the plugin's remove command must not touch shared files).
- [ ] Plugin tests for the commands, the listing parser on a sample `/data` tree, and the progress parser.
