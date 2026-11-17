# Spec: LLM profiles

Map: [LLM profiles](map.md). Terms: **LLM profile**, **Active LLM profile**, **No active LLM profile**, **Active LLM service**, **Device conflict**, **Restart required**, **Routing strategy** (`GLOSSARY.md`).

## Goal

A user switches the myai server between named LLM profiles. Switching makes exactly the profile's LLM services active and its routing strategy (or none) the active routing strategy; every other LLM service is stopped or deactivated. With no active LLM profile, users start and stop LLM services and activate routing strategies by hand, as today.

## Behaviour

### Feature switch

- Admins switch the feature on and off on `/profiles`; it is **on by default**.
- Off: no header dropdown, `/profiles` shows only the switch (the nav entry is shown to admins only), and the active LLM profile is cleared without stopping anything. The stored profiles are kept.

### LLM profile

- An LLM profile has a name (unique, max 64 characters), any set of LLM services (managed and external), and at most one routing strategy. It may be empty.
- Having no routing strategy means switching to the profile deactivates the router, which then rejects every request.
- Removing an LLM service or routing strategy removes it from every profile that contains it, without asking. Removing a member of the active LLM profile does not end the active profile.
- Unknown-type LLM services and routing strategies stay in profiles. Switching stops an unknown-type service that is not in the profile, and reports that it cannot start one that is.

### Active LLM service (external services)

- An external LLM service gets an active/inactive state. Existing and new external services are **active**.
- Any logged-in user sets it with an Activate/Deactivate button beside its state on `/services` and on its service page, where managed services have Start/Stop.
- The router rejects a request routed to an inactive external service, the same way it rejects a request to a managed service that is not running ("<name> is deactivated").
- The dashboard shows the state.

### Switching

- Any logged-in user may switch, including to "No active profile". Only admins create, edit and remove profiles.
- Switching to "No active profile" changes nothing that is running and does not start a switch run.
- Switching to a profile runs these steps in order:
  1. Stop every running managed LLM service that is not in the profile, and deactivate every active external service that is not in the profile. This frees their devices first.
  2. Start every stopped managed LLM service in the profile, and activate every inactive external service in it. A device conflict between two of the profile's services is resolved as "start anyway" without asking.
  3. Activate the profile's routing strategy, or deactivate the router if the profile has none.
- A running service in the profile is left as it is, even if it shows *restart required*.
- The profile becomes the active LLM profile as soon as the switch starts. A step that fails (a start error, a missing device, an unknown type) is reported and the remaining steps still run. The profile stays active.
- Only one switch runs at a time, server-wide. While it runs:
  - other switches are rejected
  - manual start, stop, restart, activation and deactivation of LLM services and routing strategies are rejected with "A switch to the LLM profile <name> is in progress"
  - this is enforced by the application, not only by disabled buttons.

### Ending the active LLM profile

- When a user starts, stops or restarts an LLM service, activates or deactivates an external service, or activates or deactivates a routing strategy by hand, the active LLM profile ends and there is no active LLM profile. The page shows "<profile> is no longer the active LLM profile."
- Things that do not end it:
  - a service that stops by itself (a crash, the container exiting)
  - the app's own suspend and resume on shutdown and start
  - a plugin panel action
  - editing a member's settings

### Editing

- Saving the active LLM profile applies it right away, as a new switch to it. Its Save button reads "Save and apply".
- Warnings are shown live in the edit form and as ⚠ (with the warnings as tooltip) on the profile's row. They never prevent saving or switching:
  - **Device conflict inside the profile**: "<A> and <B> share <device>" for two managed services in the profile with a shared assigned LLM device.
  - **Routing strategy needs services outside the profile**: "<strategy> sends requests to <service>, which is not in this profile", for every LLM service the routing strategy refers to (routes and router model) that is not in the profile.

### Persistence, restart and backup

- Profiles, the active LLM profile, the feature switch and the inactive external services are stored in the data directory.
- An app restart keeps the active LLM profile. The existing resume of the services that were running restores the same set; the profile is not re-applied.
- A switch that is interrupted by a shutdown is not resumed. The profile stays active with whatever state the resume restores.
- The backup file contains the profiles and the external services' active state. Importing it adds or replaces profiles and sets no active LLM profile; it does not start or stop anything.

## UI

Decided with the prototype in [LLM profile UI](issues/01-profile-ui-prototype.md) ([prototype](prototype/profile-ui-prototype.html), variant A).

- **Header dropdown**, beside the user menu on every page, for every logged-in user. Its entries are "No active profile", then the profiles by name; the selected entry is the active one. Choosing an entry switches right away. The dropdown is disabled while a switch runs.
- **Nav entry "LLM profiles"** to `/profiles`, after Routing:
  - A short explanation, then a table in the style of `/routing` with the columns name, LLM services, routing strategy, state ("active"), and actions.
  - The actions are Switch (not on the active row) for everyone, and Edit and Remove (confirm) for admins.
  - Admins also get "Add an LLM profile".
- **Edit form**, inline in the row: the name, a checkbox per LLM service with its LLM devices or "external", a routing strategy select whose first option is "none (router rejects every request)", the live warnings, and Save / Cancel.
- **Switch banner**, under the header on every page:
  - **The user who switches**: one line per step with its state (pending, running, done, failed with the reason). It updates while the switch runs. When it is done, it becomes the report: green when every step succeeded, orange when one failed. It stays until dismissed and is kept in memory only.
  - **Every other user**: "Another user is switching to the LLM profile <name>. Starting and stopping is blocked until it finishes." Their start, stop, activate and switch controls are disabled.

## Design

Hexagonal as the rest of the app; packages by component (`profile`).

- **domain/profile**: `LlmProfileId`, `LlmProfileName`, `LlmProfile` (id, name, `Set<LlmServiceId>`, `Optional<RoutingStrategyId>`), and `LlmProfiles`.
  - `LlmProfiles` holds the profiles, the optional active profile id and the feature switch. Its invariants are unique ids and names, and that the active profile exists.
  - It has `with`/`without`/`withoutService`/`withoutStrategy`/`activated`/`ended`.
  - `LlmProfileWarnings` is a pure function: (profile, the members' device assignments, the strategy's referenced services) → list of warnings.
- **domain/service**: the set of inactive external services, as a value with `deactivated(id)`/`activated(id)`/`isActive(id)`.
- **port/in/profile**:
  - `LlmProfilesPort`: list with warnings, create, edit, remove, enable or disable; admin-only at the web layer.
  - `SwitchLlmProfilePort`: `switchTo(Optional<LlmProfileId>)`, which returns at once or rejects with `SwitchInProgressException`, plus `progress()`, the current or last run.
- **port/in/service**: `ExternalLlmServiceActivationPort` (activate, deactivate).
- **port/out/profile**: `LlmProfileRepositoryPort` (`LlmProfiles` load/save, with a `PortMock`). **port/out/service**: `ExternalServiceActivationRepositoryPort`. Both are implemented as JSON files in `adapter/out/file`.
- **application/profile** holds the deep module of this feature, `LlmProfileSwitcher`:
  - It owns the server-wide switch lock, the step plan (computed from the profile, the running set and the active routing strategy), running the plan on a background thread, and the per-step outcomes.
  - It drives the existing application operations for start, stop, activation and routing strategy activation directly, so a switch does not count as a manual change.
  - **Manual-change rule**: the existing in-port implementors for lifecycle, external activation and routing strategy activation and deactivation first ask the switcher whether a switch is in progress (if so, they reject), then end the active LLM profile after the change. This sits in one small collaborator, `ActiveLlmProfileGuard`, shared by those implementors, so the rule lives in one place.
- **Router**: `ServiceEndpoints` returns `Unreachable("<name> is deactivated")` for an inactive external service. This is the one place the router, the model lists and the web interfaces learn it.
- **Removal**: `RemoveLlmServicePortImplementor` and the routing strategy removal also remove the id from `LlmProfiles`.
- **plugin-api**: a new optional capability `ReferencedServices`, implemented by routing strategy types that refer to services (payload-based routing, model-based routing, passthrough). It has `Set<String> referencedServices(Settings settings)`, which returns the URL names the strategy's routes and router model refer to.
  - The core maps those URL names to LLM services for the warning.
  - A strategy type without it produces no "needs services outside the profile" warning.
  - Bump `myaiPluginApiVersion` (minor) and `MyaiPlugin.API_VERSION`.
- **adapter/in/web**:
  - a `ProfilesController` for `/profiles` (admin check for everything except switch) and `/profiles/switch` (POST, any logged-in user), following `CrossSiteRequestGuard`
  - the header dropdown and banner as fragments in `layout.html`
  - a small polling script for the banner while a switch runs
  - Activate/Deactivate for external services in `service-title.html`.
- **Backup**: `BackupPortImplementor` exports and imports `LlmProfiles` (without the active id) and the inactive external services.

## Testing

Per `.sandbox/config/claude/TESTING.md`.

- **Domain**: `LlmProfiles` invariants and removal; `LlmProfileWarnings` (device sharing, strategy references, a strategy without `ReferencedServices`).
- **Application component tests** with the port mocks, for `LlmProfileSwitcher`:
  - the step order
  - no-ops for services that are already right
  - a "restart required" service left running
  - a failed start leaving the profile active with a partial report
  - an empty profile (router deactivated)
  - "No active profile" changing nothing
  - a second switch and a manual start being rejected during a switch
  - a manual start, stop or routing strategy activation ending the profile, and a crash not ending it
  - saving the active profile re-applying it
- **Router**: a request routed to an inactive external service is rejected.
- **Boot semi-integration** (`RunningMyai`): an admin creates two profiles; a non-admin switches between them and cannot edit; the active profile survives an app restart; the backup round trip keeps the profiles and clears the active one.
