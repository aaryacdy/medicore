package com.medicore.integration;

import org.junit.jupiter.api.Tag;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Base class for integration tests against a REAL PostgreSQL started by Testcontainers.
 *
 * <ul>
 *   <li>Requires Docker to be running.</li>
 *   <li>One container is shared by all integration test classes ("singleton container" pattern)
 *       and Spring caches the application context, so the suite stays fast.</li>
 *   <li>{@code @ServiceConnection} tells Spring Boot to point the datasource at this container –
 *       no hard-coded URL/username/password.</li>
 *   <li>The "dev" profile loads Flyway V1–V3, so the synthetic demo users exist.</li>
 * </ul>
 *
 * Run only these tests with: {@code ./gradlew test --tests "*IT"}
 */
@Tag("integration")
@ActiveProfiles("dev")
public abstract class AbstractIntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    static {
        POSTGRES.start();
    }

    /** Demo password from V3__insert_demo_data.sql (synthetic accounts only). */
    protected static final String DEMO_PASSWORD = "MediCore@2026";
}
