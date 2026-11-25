plugins {
    id("myai.plugin-conventions")
}

dependencies {
    testImplementation(project(":myai-plugin-api"))
    implementation(project(":myai-plugins-agent-support"))
}
