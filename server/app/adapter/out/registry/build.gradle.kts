plugins {
    id("myai.spring-adapter-conventions")
}

dependencies {
    implementation(project(":myai-port-out"))
    testImplementation(project(":myai-testing-http-stub"))
    implementation("com.fasterxml.jackson.core:jackson-databind")
}
