package com.smartstudy.support;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Base class for tests that need the full Spring application and a real PostgreSQL database.
 *
 * <p>By default a throw-away PostgreSQL 16 container is started once (Testcontainers, needs Docker) and
 * shared by all test classes. If Docker is not available, set {@code TEST_DB_URL}, {@code TEST_DB_USERNAME}
 * and {@code TEST_DB_PASSWORD} to point at a local, empty test database instead.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class IntegrationTestBase {

    private static final String TEST_DB_URL = System.getenv("TEST_DB_URL");
    private static final PostgreSQLContainer POSTGRES;

    static {
        if (TEST_DB_URL == null || TEST_DB_URL.isBlank()) {
            POSTGRES = new PostgreSQLContainer("postgres:16-alpine");
            POSTGRES.start();   // stopped automatically when the JVM exits
        } else {
            POSTGRES = null;
        }
    }

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        if (POSTGRES != null) {
            registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
            registry.add("spring.datasource.username", POSTGRES::getUsername);
            registry.add("spring.datasource.password", POSTGRES::getPassword);
        } else {
            registry.add("spring.datasource.url", () -> TEST_DB_URL);
            registry.add("spring.datasource.username", () -> System.getenv("TEST_DB_USERNAME"));
            registry.add("spring.datasource.password", () -> System.getenv("TEST_DB_PASSWORD"));
        }
        registry.add("app.storage-dir", () -> System.getProperty("java.io.tmpdir") + "/smartstudy-test-storage");
    }
}
