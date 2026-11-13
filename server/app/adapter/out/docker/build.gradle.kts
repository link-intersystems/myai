plugins {
    id("myai.java-conventions")
}

dependencies {
    implementation(project(":myai-port-out"))
    implementation("com.github.docker-java:docker-java-core:3.7.1")
    implementation("com.github.docker-java:docker-java-transport-httpclient5:3.7.1")
}
