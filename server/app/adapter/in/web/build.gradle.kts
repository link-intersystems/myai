plugins {
    id("myai.spring-adapter-conventions")
}

dependencies {
    implementation(project(":myai-port-in"))
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-thymeleaf")
}
