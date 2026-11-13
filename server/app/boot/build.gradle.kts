plugins {
    id("myai.spring-boot-conventions")
}

dependencies {
    implementation(project(":myai-application"))
    implementation(project(":myai-adapter-in-web"))
    implementation(project(":myai-adapter-out-docker"))
    implementation(project(":myai-adapter-out-file"))
    implementation(project(":myai-adapter-out-plugin-loader"))
    implementation(project(":myai-adapter-out-sysfs"))
    implementation(project(":myai-adapter-out-thymeleaf"))
    implementation("org.springframework.boot:spring-boot-starter")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation(project(":myai-port-out", configuration = "tests"))
}
