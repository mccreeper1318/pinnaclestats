plugins {
    java
}

group = "io.github.mccreeper1318"
version = providers.gradleProperty("releaseVersion").orElse("1.1.2").get()

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

// Keep Paper API versions explicitly pinned. The property override is used by CI
// to compile against the oldest supported Paper version.
val paperApiVersion = providers.gradleProperty("paperApiVersion").orElse("26.4.1.build.90-beta")

dependencies {
    compileOnly("io.papermc.paper:paper-api:${paperApiVersion.get()}")
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(25)
}

tasks.processResources {
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
}

tasks.jar {
    archiveBaseName.set("PinnacleStats")
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

tasks.test {
    useJUnitPlatform()
}
