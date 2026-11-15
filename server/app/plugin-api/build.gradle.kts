plugins {
    id("myai.java-conventions")
}

tasks.named<Test>("test") {
    systemProperty("myai.pluginApiVersion", providers.gradleProperty("myaiPluginApiVersion").get())
}
