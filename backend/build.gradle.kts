// MediCore backend build (Gradle Kotlin DSL)
// Versions chosen November 2026 – see GRADLE_BUILD_GUIDE.md for the reasoning.

plugins {
    java
    id("org.springframework.boot") version "4.1.2"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "com.medicore"
version = "1.0.0"
description = "MediCore – Healthcare Management System (REST API)"

java {
    toolchain {
        // Java 21 LTS. Spring Boot 4.x supports Java 17–25, so 25 also works.
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

// Only versions NOT managed by the Spring Boot BOM are declared here.
val springdocVersion = "3.1.0"

dependencies {
    // --- Web, persistence, security ---
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-security")
    // Provides JwtEncoder / JwtDecoder (Nimbus) and the bearer-token filter
    implementation("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server")
    implementation("org.springframework.boot:spring-boot-starter-actuator")

    // --- Database ---
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")

    // --- API documentation (Swagger UI at /swagger-ui.html) ---
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:$springdocVersion")

    // --- Testing ---
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    testImplementation("org.springframework.boot:spring-boot-starter-security-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    // Keeps parameter names so @PathVariable / @RequestParam work without explicit names
    options.compilerArgs.add("-parameters")
}

tasks.withType<Test> {
    useJUnitPlatform()
    testLogging {
        events("passed", "skipped", "failed")
        showStandardStreams = false
    }
}

// Run only fast unit + MockMvc tests (no Docker needed): ./gradlew unitTest
tasks.register<Test>("unitTest") {
    description = "Runs tests that do not need Docker (excludes Testcontainers integration tests)."
    group = "verification"
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    useJUnitPlatform { excludeTags("integration") }
}

tasks.named<org.springframework.boot.gradle.tasks.bundling.BootJar>("bootJar") {
    archiveFileName = "medicore-backend.jar"
}

// The plain (non-executable) jar is not needed.
tasks.named<Jar>("jar") {
    enabled = false
}
