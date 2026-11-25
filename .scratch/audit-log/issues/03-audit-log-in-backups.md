# 03 Include the audit log in backups

Status: needs-triage

Blocked by: 02

Spec: [../spec.md](../spec.md), "Administration"

## What

An admin turns on "include audit log" on the backup settings; then the backup export carries the audit sessions and their latest exchanges, and restore brings them back. Off by default. Today a backup is one JSON document of the configuration (`BackupDocument`), which the audit log (exact bodies, easily hundreds of MB) does not fit well: decide first whether it becomes part of that document, a separate archive download, or a directory copy.

## Acceptance criteria

- [ ] Off by default: a backup contains no audit data.
- [ ] Turned on, export and restore keep all audit sessions, threads and exact exchanges.
