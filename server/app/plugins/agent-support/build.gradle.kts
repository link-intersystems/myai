import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
    id("myai.test-jar-conventions")
}

dependencies {
    compileOnly(project(":myai-plugin-api"))
    testImplementation(project(":myai-plugin-api"))
    implementation(platform(SpringBootPlugin.BOM_COORDINATES))
    implementation("com.fasterxml.jackson.core:jackson-databind")
}
