plugins {
    id("myai.java-conventions")
}

val testJar by tasks.registering(Jar::class) {
    archiveClassifier.set("tests")
    from(sourceSets.test.get().output)
}

configurations.create("tests") {
    isCanBeConsumed = true
    isCanBeResolved = false
}

artifacts {
    add("tests", testJar)
}

tasks.named<Test>("test") {
    failOnNoDiscoveredTests = false
}
