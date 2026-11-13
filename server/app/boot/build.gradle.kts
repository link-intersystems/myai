plugins {
    id("myai.spring-boot-conventions")
}

dependencies {
    implementation(project(":myai-application"))
    implementation(project(":myai-adapter-in-web"))
    implementation("org.springframework.boot:spring-boot-starter")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
}
