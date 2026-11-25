plugins {
    id("myai.plugin-conventions")
}

dependencies {
    testImplementation(project(":myai-plugin-api"))
    implementation("com.fasterxml.jackson.core:jackson-databind")
    implementation(project(":myai-plugins-agent-support"))
}
