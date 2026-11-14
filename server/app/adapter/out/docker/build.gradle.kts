plugins {
    id("myai.java-conventions")
}

dependencies {
    implementation(project(":myai-port-out"))
    implementation("com.github.docker-java:docker-java-core:3.7.1")
    implementation("com.github.docker-java:docker-java-transport-httpclient5:3.7.1")
    implementation("org.apache.commons:commons-compress:1.28.0")
    implementation("com.fasterxml.jackson.core:jackson-databind:2.20.1")
}

tasks.named<Test>("test") {
    listOf("myai.test.docker-host", "myai.test.image").forEach { name ->
        providers.systemProperty(name).orNull?.let { systemProperty(name, it) }
    }
}
