plugins {
    id("myai.test-jar-conventions")
}

dependencies {
    api(project(":myai-domain"))
    api(project(":myai-plugin-api"))
}
