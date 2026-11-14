import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
    id("myai.java-conventions")
}

val pluginApiVersion = providers.gradleProperty("myaiPluginApiVersion")
val pluginId = project.name.removePrefix("myai-plugins-")

dependencies {
    compileOnly(project(":myai-plugin-api"))
    testImplementation(project(":myai-plugin-api"))
    implementation(platform(SpringBootPlugin.BOM_COORDINATES))
}

tasks.named<Jar>("jar") {
    archiveBaseName.set(pluginId)
    manifest {
        attributes(
            "Myai-Plugin-Id" to pluginId,
            "Myai-Plugin-Version" to project.version,
            "Myai-Plugin-Api-Version" to pluginApiVersion.get(),
        )
    }
    val runtimeClasspath = configurations.named("runtimeClasspath")
    dependsOn(runtimeClasspath)
    from(runtimeClasspath.map { classpath -> classpath.filter { it.name.endsWith(".jar") }.map { zipTree(it) } }) {
        exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "META-INF/MANIFEST.MF", "module-info.class",
            "META-INF/versions/*/module-info.class")
    }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}
