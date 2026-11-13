plugins {
    id("myai.java-conventions")
}

dependencies {
    api(project(":myai-domain"))
    api(project(":myai-port-in"))
    api(project(":myai-port-out"))
    testImplementation(project(":myai-port-out", configuration = "tests"))
}
