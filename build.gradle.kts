plugins {
    kotlin("jvm") version "2.5.0"
    `java-library`
    id("org.jlleitschuh.gradle.ktlint") version "15.0.1"
}

group = "us.myong.openhealth"
version = "0.1.0-SNAPSHOT"

kotlin {
    jvmToolchain(25)
    explicitApi()
}

dependencies {
    testImplementation("io.kotest:kotest-runner-junit5:6.3.0")
    testImplementation("io.kotest:kotest-assertions-core:6.3.0")
}

tasks.test {
    useJUnitPlatform()
}

tasks.register<Exec>("installGitHooks") {
    description = "Points git at the versioned hooks in .githooks."
    commandLine("git", "config", "core.hooksPath", ".githooks")
}
