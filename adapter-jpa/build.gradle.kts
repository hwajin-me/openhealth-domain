plugins {
    kotlin("jvm")
    `java-library`
    jacoco
    id("org.jlleitschuh.gradle.ktlint")
}

group = rootProject.group
version = rootProject.version

kotlin {
    jvmToolchain(25)
    explicitApi()
}

dependencies {
    api(project(":"))
    api("org.springframework.data:spring-data-jpa:4.1.4")
    api("jakarta.persistence:jakarta.persistence-api:3.2.0")
    api("org.springframework:spring-tx:7.0.12")

    testImplementation("org.springframework:spring-orm:7.0.12")
    testImplementation("org.hibernate.orm:hibernate-core:7.4.18.Final")
    testRuntimeOnly("com.h2database:h2:2.4.240")
    testImplementation("io.kotest:kotest-runner-junit5:6.3.0")
    testImplementation("io.kotest:kotest-assertions-core:6.3.0")
}

tasks.test {
    useJUnitPlatform()
}

jacoco {
    toolVersion = "0.8.16"
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        xml.required.set(true)
    }
}
