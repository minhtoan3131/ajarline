package vn.io.ajarline.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
public class PostgreSqlTestConfiguration {
    // The same image as in compose.yaml. It has the vector extension.
    private static final DockerImageName POSTGRES_IMAGE = DockerImageName
            .parse("pgvector/pgvector:0.8.6-pg18-trixie")
            .asCompatibleSubstituteFor("postgres");

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgreSQLContainer() {
        return newContainer();
    }

    /**
     * Returns a new container that is not started. A test that controls the migrations
     * itself uses it without a Spring context.
     */
    public static PostgreSQLContainer newContainer() {
        return new PostgreSQLContainer(POSTGRES_IMAGE)
                .withDatabaseName("ajarline")
                .withUsername("ajarline")
                .withPassword("ajarline-test");
    }

    /**
     * Supplies external Admin configuration to application tests without
     * reading operator secrets or committing a test password.
     */
    @Bean
    DynamicPropertyRegistrar adminTestProperties() {
        return registry -> {
            registry.add("ajarline.security.admin.username",
                    AdminAuthenticationTestData::username);
            registry.add("ajarline.security.admin.password-hash",
                    AdminAuthenticationTestData::passwordHash);
        };
    }


}
