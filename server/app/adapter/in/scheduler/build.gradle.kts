plugins {
    id("myai.java-conventions")
}

dependencies {
    implementation(project(":myai-port-in"))
    testImplementation("org.awaitility:awaitility:4.3.0")
}
