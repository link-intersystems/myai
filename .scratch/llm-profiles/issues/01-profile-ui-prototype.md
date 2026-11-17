# LLM profile UI

Type: prototype
Status: resolved

## Question

What do the LLM profile pages look like and how do they behave?
- Where is the profile switcher (dashboard header, nav bar, own page), and how does it show "no active LLM profile"?
- What does the admin's profile page look like (assigning services and a routing strategy; save-time warnings for device conflicts and services the routing strategy needs outside the profile)?
- How are a running switch's progress and its per-service run report shown, and how is "a switch is in progress" shown to other users?
- Where does an external LLM service's activate/deactivate control sit?

## Answer

Variant A of the prototype ([profile-ui-prototype.html](../prototype/profile-ui-prototype.html), `?variant=A`) wins:

- **Switcher**: a profile dropdown in the header on every page, beside the user menu, for every logged-in user. Its first entry is "No active profile"; choosing an entry switches right away. It is disabled while a switch runs.
- **Profile page**: a new nav entry "LLM profiles" with a table (name, LLM services, routing strategy, state, actions) in the style of the Routing page. Each row has a Switch button; admins also get Edit (inline form: name, a checkbox per LLM service with its devices or "external", a routing strategy select with "none (router rejects every request)") and "Add an LLM profile". A row with warnings shows ⚠ with them as a tooltip. The edit form shows the save-time warnings live (device conflict inside the profile; routing strategy needing services outside it); saving the active profile reads "Save and apply".
- **Switch progress and report**: a banner under the header listing each step (stop/deactivate, start/activate, activate routing strategy or deactivate the router) with its state. It turns into the report when done, partial when a start failed, and the user dismisses it. Other users see "Another user is switching to … ; starting and stopping is blocked until it finishes", and their start/stop/activate controls are disabled.
- **Manual change**: when a user starts, stops, activates or deactivates something by hand while a profile is active, a notice says that the profile is no longer active.
- **External LLM service**: an Activate/Deactivate button beside its active/inactive state on the LLM services page, where managed services have Start/Stop.
