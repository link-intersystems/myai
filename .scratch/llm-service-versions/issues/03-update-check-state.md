# Where does the result of an update check live, and how does "updateable" change over time?

Type: grilling
Status: open
Blocked by: 02
Parent: [LLM service image versions](../map.md)

## Question

- Is the last check result per service persisted or kept in memory, and how does it survive a restart of the app?
- When does "updateable" clear: on picking a version, or on restarting with it?
- What is shown when a check fails, or when the registry is slow, unreachable or rate-limiting (`429`, `Retry-After`)?
- Are registry results cached between the scheduled check and opening the dialog?
- What happens when the feature is switched off?
