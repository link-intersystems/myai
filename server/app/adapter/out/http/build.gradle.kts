plugins {
    id("myai.java-conventions")
}

dependencies {
    implementation(project(":myai-port-out"))
    testImplementation(project(":myai-testing-http-stub"))
}
