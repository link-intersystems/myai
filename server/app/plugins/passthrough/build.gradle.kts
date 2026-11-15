plugins {
    id("myai.plugin-conventions")
}

dependencies {
    implementation(project(":myai-plugins-routing-support"))
}

dependencies {
    testImplementation(project(":myai-plugins-routing-support", configuration = "tests"))
}
