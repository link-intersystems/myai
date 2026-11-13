plugins {
    id("myai.spring-adapter-conventions")
}

dependencies {
    implementation(project(":myai-port-out"))
    implementation("com.fasterxml.jackson.core:jackson-databind")
}
