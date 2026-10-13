# Rename plan for the myai app

Type: grilling
Status: resolved

## Question

What are the new names: Gradle module, Java package, compose service and container, image, the `server/dashboard/` directory, the jar, and the `dashboard.*` configuration property prefix? Which of them keep the word dashboard because they name the dashboard part and not the whole app?

## Answer

| Thing | Today | New |
|---|---|---|
| Gradle module and directory | `dashboard` | `myai-app` |
| Jar | `dashboard-1.0.0.jar` | `myai-app-1.0.0.jar` |
| Base Java package | `com.linkintersystems.dashboard` | `com.linkintersystems.myai` |
| Main class | `DashboardApplication` | `MyaiApplication` |
| Compose service and container | `dashboard` | `myai-app` |
| Image | implicit | `local/myai-app` |
| Server directory | `server/dashboard/` | `server/myai-app/` |
| Property prefix | `dashboard.*` | `myai.*` |
| Properties record | `DashboardProperties` | `MyaiProperties` |

- **Subpackages.** Existing dashboard classes move to `com.linkintersystems.myai.dashboard`; new router configuration code goes in `com.linkintersystems.myai.router`.
- **Properties.** `myai.servers[]` and `myai.timeout-seconds` are shared; the dashboard-only setting becomes `myai.dashboard.refresh-seconds`. This replaces the `dashboard.servers[]` name used in the answer of [Model choices in the UI](04-model-choices-in-the-ui.md); the `role` property is unchanged.
- **Keeps the word dashboard.** `DashboardController`, `dashboard.html`, `dashboard.css`, `dashboard.js` and the `/dashboard/servers` paths, because they name the dashboard part.
- **Router fetch host.** With the service name settled, the router reaches the app at `http://myai-app:8080`.
- **Not decided here.** Which subpackage `OllamaService` lands in, given both the dashboard and the router configuration page use it; left to implementation.
