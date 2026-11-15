plugins {
    id("myai.plugin-conventions")
}

val imageBuildContext by tasks.registering(Tar::class) {
    from(rootProject.layout.projectDirectory.dir("../mcp")) {
        exclude("**/__pycache__/**")
    }
    archiveFileName.set("searxng-mcp.tar")
    destinationDirectory.set(layout.buildDirectory.dir("image"))
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

tasks.named<ProcessResources>("processResources") {
    from(imageBuildContext) {
        into("image")
    }
}
