pluginManagement {
    includeBuild("build-logic")
}

rootProject.name = "myai"

listOf(
    "domain",
    "port/in",
    "port/out",
    "application",
    "plugin-api",
    "adapter/in/scheduler",
    "adapter/in/web",
    "adapter/out/docker",
    "adapter/out/file",
    "adapter/out/http",
    "adapter/out/json",
    "adapter/out/plugin-loader",
    "adapter/out/registry",
    "adapter/out/sysfs",
    "adapter/out/thymeleaf",
    "adapter/out/translation",
    "boot",
    "plugins/agent-claude-code",
    "plugins/agent-codex",
    "plugins/agent-generic",
    "plugins/agent-opencode",
    "plugins/agent-support",
    "plugins/generic",
    "plugins/ollama",
    "plugins/model-based",
    "plugins/open-webui",
    "plugins/openai-compatible",
    "plugins/passthrough",
    "plugins/payload-based",
    "plugins/routing-support",
    "plugins/searxng",
    "plugins/searxng-mcp",
    "plugins/strata",
    "testing/http-stub",
).forEach { path ->
    val name = "myai-" + path.replace('/', '-')
    include(name)
    project(":$name").projectDir = file(path)
}
