plugins {
    id("myai.plugin-conventions")
}

dependencies {
    implementation(project(":myai-plugins-routing-support"))
    implementation("com.fasterxml.jackson.core:jackson-databind")
    testImplementation(project(":myai-plugins-routing-support", configuration = "tests"))
}
