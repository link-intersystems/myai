# Who may install and remove models?

Type: grilling
Status: resolved
Blocked by:
Parent: [Model manager](../map.md)

## Question

Can every user who may see a service install and remove its models? Or only those who may edit its settings, or only admins? Can a user cancel someone else's install?

## Answer

- **Install and remove:** every logged-in user may install and remove models. This is the same rule as editing a service's settings and starting or stopping it (`AuthenticationFilter`: only `/services/<id>/files` is admin-only for services). An admin who wants to stop it switches the model manager off.
- **Cancel:** any user may cancel any operation, running or queued, including other users' operations.
- **Who started it:** each operation shows who started it ("by alice") while it is running, queued or failed. Nothing is stored after it finishes, and there are no audit log entries (the audit log is about agent conversations).
- **On/off switch:** shown and changeable only for admins on the settings page, read-only for others.
