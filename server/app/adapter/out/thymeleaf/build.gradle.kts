plugins {
    id("myai.spring-adapter-conventions")
}

dependencies {
    implementation(project(":myai-port-out"))
    implementation("org.thymeleaf:thymeleaf")
}
