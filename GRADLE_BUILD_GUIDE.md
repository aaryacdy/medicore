# MediCore – Gradle Build Guide

The backend uses **Gradle 9.9 with the Kotlin DSL** through the **Gradle Wrapper**, so nobody needs to install Gradle.

## 1. Files

| File | Purpose |
|---|---|
| `backend/settings.gradle.kts` | Project name (`medicore-backend`) |
| `backend/build.gradle.kts` | Plugins, Java toolchain, dependencies, test configuration, custom `unitTest` task |
| `backend/gradle.properties` | JVM memory, parallel builds, build cache |
| `backend/gradlew`, `gradlew.bat` | Wrapper scripts (Linux/macOS, Windows) |
| `backend/gradle/wrapper/gradle-wrapper.properties` | **Which Gradle version** to download (`9.9.0`) |
| `backend/gradle/wrapper/gradle-wrapper.jar` | Small bootstrapper that downloads that version once into `~/.gradle` |

> Commit all wrapper files. That way every developer, CI and Docker use exactly the same Gradle version.

## 2. Commands

| Command | What it does |
|---|---|
| `./gradlew clean build` | Compile, run **all** tests, build the jar |
| `./gradlew bootRun` | Start the API (profile `dev` by default) |
| `./gradlew test` | Run all tests (needs Docker for Testcontainers) |
| `./gradlew unitTest` | Tests without Docker (excludes `@Tag("integration")`) |
| `./gradlew test --tests "*AppointmentServiceTest"` | Run one test class |
| `./gradlew clean build -x test` | Build without tests |
| `./gradlew bootJar` | Executable jar → `build/libs/medicore-backend.jar` |
| `java -jar build/libs/medicore-backend.jar` | Run the jar |
| `./gradlew dependencies --configuration runtimeClasspath` | Dependency tree |
| `./gradlew dependencyInsight --dependency jackson` | Why is this version on the classpath? |
| `./gradlew tasks` | All available tasks |
| `./gradlew --version` | Gradle + JVM versions in use |

Windows: use `gradlew.bat` instead of `./gradlew`.

Run with a different profile:
```bash
SPRING_PROFILES_ACTIVE=demo DB_URL=… DB_USERNAME=… DB_PASSWORD=… JWT_SECRET=… ./gradlew bootRun
./gradlew bootRun --args='--spring.profiles.active=dev --server.port=9090'
```

## 3. `build.gradle.kts` explained

```kotlin
plugins {
    java
    id("org.springframework.boot") version "4.1.2"          // bootRun, bootJar
    id("io.spring.dependency-management") version "1.1.7"   // imports the Spring Boot BOM
}
```
- **Spring Boot plugin** adds `bootRun` and `bootJar` (a "fat jar" with every dependency inside).
- **Dependency management plugin** imports Spring Boot's BOM (Bill of Materials). That is why most dependencies have **no version number**: Spring Boot chooses tested, compatible versions (Hibernate, Jackson, Flyway, Testcontainers, JUnit…).

```kotlin
java { toolchain { languageVersion = JavaLanguageVersion.of(21) } }
```
The **toolchain** compiles with Java 21 even if your default `java` is different. Gradle finds or provisions a JDK 21.

Dependencies grouped by configuration:

| Configuration | Meaning | Examples |
|---|---|---|
| `implementation` | Needed to compile and run | `spring-boot-starter-webmvc`, `-data-jpa`, `-security`, `-security-oauth2-resource-server`, `-validation`, `-flyway`, `-actuator`, springdoc |
| `runtimeOnly` | Only at runtime | `org.postgresql:postgresql` (JDBC driver) |
| `testImplementation` | Tests only | `spring-boot-starter-test`, `-webmvc-test`, `-data-jpa-test`, `-security-test`, `spring-boot-testcontainers`, `testcontainers-postgresql` |
| `testRuntimeOnly` | Test runtime | `junit-platform-launcher` |

### Spring Boot 4 notes (useful in interviews)
- Boot 4 is **modular**: `spring-boot-starter-web` became `spring-boot-starter-webmvc`, Flyway has its own `spring-boot-starter-flyway`, and test support is split into `*-test` starters (`spring-boot-starter-webmvc-test` provides `@WebMvcTest`).
- Test annotations moved packages, for example `org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest`.
- `@MockBean` was removed. Use Spring Framework's `@MockitoBean`.
- Jackson 3 is the default JSON library (package `tools.jackson`). MediCore avoids depending on Jackson classes directly.
- Testcontainers 2 renamed its modules to `testcontainers-postgresql` / `testcontainers-junit-jupiter`, and the class is `org.testcontainers.postgresql.PostgreSQLContainer`.
- The Boot 4 BOM brings **JUnit Jupiter 6**. The API (`@Test`, `@ParameterizedTest`, `@Nested`…) is the same as JUnit 5, so the tests read as "JUnit 5-style".

### Custom task
```kotlin
tasks.register<Test>("unitTest") {
    useJUnitPlatform { excludeTags("integration") }
}
```
Integration tests carry `@Tag("integration")` (on `AbstractIntegrationTest`), so `unitTest` runs everything else without Docker.

## 4. Version selection (checked November 2026)

| Component | Chosen | Reason |
|---|---|---|
| Java | 21 LTS | Required minimum for this project; Boot 4 supports 17–25 |
| Spring Boot | 4.1.2 | Current release line. 4.0 OSS support ends 31 Dec 2026; 3.5 OSS support ended 30 Jun 2026. |
| Gradle | 9.9.0 | Latest release (6 Nov 2026); Boot 4 needs Gradle 8.14+ or 9.x |
| springdoc-openapi | 3.1.0 | 3.x line is the one for Spring Boot 4; 3.1.0 targets Boot 4.1 |
| Testcontainers, JUnit, Mockito, Flyway, PostgreSQL driver | from the Boot BOM | Guaranteed compatible |

To upgrade later: change the Boot plugin version, run `./gradlew build`, and read the Spring Boot release notes for anything deprecated.

Update the wrapper:
```bash
./gradlew wrapper --gradle-version 9.9.0 && ./gradlew wrapper   # second run updates the jar/scripts too
```

## 5. Troubleshooting

| Problem | Fix |
|---|---|
| `Permission denied: ./gradlew` | `chmod +x gradlew` |
| `Unsupported class file major version` | Gradle is running on an old JDK. Install JDK 21 and set `JAVA_HOME`. |
| `Could not resolve org.springframework.boot:…` | No internet access to Maven Central (corporate proxy?) → configure `~/.gradle/gradle.properties` proxy settings. |
| Gradle daemon slow or stuck | `./gradlew --stop` |
| Stale build output | `./gradlew clean build` |
| Tests fail only in IntelliJ | Settings → Build Tools → Gradle → "Build and run using: Gradle" |
