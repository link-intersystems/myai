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
    "adapter/in/web",
    "adapter/out/docker",
    "adapter/out/file",
    "adapter/out/http",
    "adapter/out/json",
    "adapter/out/plugin-loader",
    "adapter/out/sysfs",
    "adapter/out/thymeleaf",
    "boot",
    "plugins/ollama",
    "plugins/openai-compatible",
    "plugins/strata",
).forEach { path ->
    val name = "myai-" + path.replace('/', '-')
    include(name)
    project(":$name").projectDir = file(path)
}
