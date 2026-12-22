import org.springframework.boot.gradle.tasks.bundling.BootJar
import org.springframework.boot.gradle.tasks.run.BootRun

plugins {
    id("myai.spring-boot-conventions")
}

dependencies {
    implementation(project(":myai-application"))
    implementation(project(":myai-adapter-in-scheduler"))
    implementation(project(":myai-adapter-in-web"))
    implementation(project(":myai-adapter-out-docker"))
    implementation(project(":myai-adapter-out-file"))
    implementation(project(":myai-adapter-out-http"))
    implementation(project(":myai-adapter-out-json"))
    implementation(project(":myai-adapter-out-plugin-loader"))
    implementation(project(":myai-adapter-out-registry"))
    implementation(project(":myai-adapter-out-sysfs"))
    implementation(project(":myai-adapter-out-thymeleaf"))
    implementation(project(":myai-adapter-out-translation"))
    implementation("org.springframework.boot:spring-boot-starter")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation(project(":myai-port-out", configuration = "tests"))
}

val bundledPlugins by configurations.creating {
    isCanBeConsumed = false
    isTransitive = false
}

dependencies {
    bundledPlugins(project(":myai-plugins-agent-claude-code"))
    bundledPlugins(project(":myai-plugins-agent-codex"))
    bundledPlugins(project(":myai-plugins-agent-generic"))
    bundledPlugins(project(":myai-plugins-agent-opencode"))
    bundledPlugins(project(":myai-plugins-generic"))
    bundledPlugins(project(":myai-plugins-model-based"))
    bundledPlugins(project(":myai-plugins-ollama"))
    bundledPlugins(project(":myai-plugins-open-webui"))
    bundledPlugins(project(":myai-plugins-openai-compatible"))
    bundledPlugins(project(":myai-plugins-passthrough"))
    bundledPlugins(project(":myai-plugins-payload-based"))
    bundledPlugins(project(":myai-plugins-searxng"))
    bundledPlugins(project(":myai-plugins-searxng-mcp"))
    bundledPlugins(project(":myai-plugins-strata"))
}

springBoot {
    buildInfo()
}

tasks.named<BootJar>("bootJar") {
    archiveFileName.set("myai-boot.jar")
}

val collectBundledPlugins by tasks.registering(Sync::class) {
    from(bundledPlugins)
    into(layout.buildDirectory.dir("bundled-plugins"))
}

tasks.named<BootRun>("bootRun") {
    dependsOn(collectBundledPlugins)
    systemProperty("myai.plugins.bundled-directory", layout.buildDirectory.dir("bundled-plugins").get().asFile.path)
    systemProperty("myai.plugins.directory", layout.buildDirectory.dir("run/plugins").get().asFile.path)
    systemProperty("myai.data-dir", layout.buildDirectory.dir("run/data").get().asFile.path)
}

tasks.named<Test>("test") {
    dependsOn(collectBundledPlugins)
    systemProperty("myai.test.bundled-plugins", layout.buildDirectory.dir("bundled-plugins").get().asFile.path)
}
