# syntax=docker/dockerfile:1
# ---------------------------------------------------------------------
# MediCore backend – multi-stage build
#   Stage 1: build the executable jar with the Gradle WRAPPER (no local Gradle needed)
#   Stage 2: copy only the jar into a small JRE image and run as a non-root user
# ---------------------------------------------------------------------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# Copy build files first so the dependency download layer is cached between builds
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle gradle
RUN chmod +x gradlew && ./gradlew dependencies --no-daemon > /dev/null

COPY src src
# Tests run in CI (they need Docker for Testcontainers), so they are skipped inside the image build
RUN ./gradlew bootJar -x test --no-daemon

FROM eclipse-temurin:21-jre
RUN groupadd --system medicore && useradd --system --gid medicore --home /app medicore
WORKDIR /app
COPY --from=build /workspace/build/libs/medicore-backend.jar app.jar
USER medicore

EXPOSE 8080
# Port check without needing curl/wget in the image
HEALTHCHECK --interval=15s --timeout=3s --start-period=60s --retries=5 \
  CMD bash -c 'exec 3<>/dev/tcp/127.0.0.1/8080' || exit 1

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
