import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
    id("myai.java-conventions")
}

dependencies {
    implementation(platform(SpringBootPlugin.BOM_COORDINATES))
    testImplementation(platform(SpringBootPlugin.BOM_COORDINATES))
}
