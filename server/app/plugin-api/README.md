# myai-plugin-api

The versioned plugin API that LLM service type and routing strategy type plugins implement (ADR 0002, 0003; sketch in `.scratch/myai-app-refactoring/plugin-api.md`). JDK only, no Spring.

A plugin is a JAR with:

- manifest attributes `Myai-Plugin-Id`, `Myai-Plugin-Version` and `Myai-Plugin-Api-Version` (`PluginManifest`); the app loads it if the API version has the same major and at most the minor of `MyaiPlugin.API_VERSION`;
- exactly one `MyaiPlugin` registered in `META-INF/services/com.linkintersystems.myai.plugin.api.MyaiPlugin`;
- Thymeleaf templates under `templates/` (rendered via `PageContext.render(name, variables)`) and assets under `static/` (served at `/plugins/{id}/…`).
