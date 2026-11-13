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
    "adapter/out/plugin-loader",
    "adapter/out/sysfs",
    "adapter/out/thymeleaf",
    "boot",
).forEach { path ->
    val name = "myai-" + path.replace('/', '-')
    include(name)
    project(":$name").projectDir = file(path)
}
