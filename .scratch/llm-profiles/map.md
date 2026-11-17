# LLM profiles

Labels: wayfinder:map

## Destination

A ready-to-hand-off spec at `.scratch/llm-profiles/spec.md` for LLM profiles in the myai app: named selections of LLM services and an optional routing strategy that a user switches to as a whole.

## Notes

- Domain: the myai app (`server/app/`). Vocabulary in `GLOSSARY.md` (section "LLM profiles", plus "Active LLM service"); say "routing strategy", never "router instance".
- Skills: `domain-modeling` for every ticket; `prototype` for the UI ticket; `codebase-design` when the spec places modules.
- Conventions from `CLAUDE.md`: the feature is admin-toggleable (default on); controls sit beside what they act on.
- Settled in the charting session (2026-11-17), the spec builds on these:
  - A profile has a name, any managed or external LLM services, and an optional routing strategy; it may be empty. No routing strategy means the router is deactivated.
  - Switching: stop/deactivate the services outside the profile, then start/activate the profile's services, then activate its routing strategy (or none). A service that fails to start does not stop the profile becoming active; the user gets a per-service run report. Running "Restart required" services are left as they are. Only one switch runs at a time; other switches and manual starts/stops are rejected until it finishes.
  - External LLM services gain an active/inactive state that can also be set by hand; the router rejects requests routed to an inactive one. Existing external services start active.
  - No active LLM profile: switching to it changes nothing. Any manual activation change by a user ends the active profile; crashes do not.
  - Saving the active profile applies it right away. Removed services or routing strategies drop silently out of every profile.
  - The active profile survives an app restart (the existing resume restores the running set).
  - Warnings on save: a device conflict inside the profile, and a routing strategy whose routes or router model sit on services outside the profile.
  - Admins create and edit profiles; any logged-in user may switch. Profiles are part of the backup file.

## Decisions so far

- [LLM profile UI](issues/01-profile-ui-prototype.md): header dropdown switcher + "LLM profiles" table page, progress/report banner under the header (prototype variant A)
- [Write the LLM profiles spec](issues/02-write-spec.md): [spec.md](spec.md) written; adds the optional plugin capability `ReferencedServices` for the strategy warning

## Not yet specified

## Out of scope
