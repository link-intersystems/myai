# 15: Rename the dashboard application to the myai app

**What to build:** The application that today is called the dashboard carries the name myai app everywhere a name means the whole application: Gradle module and its directory, jar, base Java package and main class, compose service, container, image, the server directory with its Dockerfile and application config, and the configuration property prefix. Names that mean the dashboard part keep the word dashboard. Nothing behaves differently for a user: the dashboard still opens at `/dashboard/` through nginx and at `/` locally. See the "Myai app: names" table in the spec.

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

Spec: [spec.md](../spec.md)

- [ ] The module, its directory, the compose service and the container are named `myai-app`; the jar is `myai-app-1.0.0.jar`; the image is `local/myai-app`
- [ ] The base package is `com.linkintersystems.myai` with main class `MyaiApplication`; the existing dashboard classes live in a `dashboard` subpackage
- [ ] Configuration uses `myai.servers[]`, `myai.timeout-seconds` and `myai.dashboard.refresh-seconds`; no `dashboard.*` property remains
- [ ] The dashboard's controller, template, stylesheet, script and `/dashboard/servers` paths keep their names
- [ ] The full Gradle build and the existing tests pass, and the image builds
- [ ] The dashboard works unchanged at `/dashboard/` through nginx and at `/` with a local run
- [ ] `CLAUDE.md`, `server/README.md` and the app's README use the new names and commands
