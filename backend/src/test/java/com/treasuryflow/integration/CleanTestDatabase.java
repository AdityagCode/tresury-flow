package com.treasuryflow.integration;

import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Rebuilds the test database from the migrations when the test context starts, so every run begins
 * from the seed data. Wiping is refused unless the database name ends in "_test".
 */
@TestConfiguration(proxyBeanMethods = false)
class CleanTestDatabase {

    private static final String TEST_DATABASE_SUFFIX = "_test";

    @Bean
    FlywayMigrationStrategy cleanThenMigrate() {
        return flyway -> {
            requireTestDatabase(flyway.getConfiguration().getDataSource());
            flyway.clean();
            flyway.migrate();
        };
    }

    private static void requireTestDatabase(javax.sql.DataSource dataSource) {
        try (Connection connection = dataSource.getConnection()) {
            String database = connection.getCatalog();
            if (database == null || !database.endsWith(TEST_DATABASE_SUFFIX)) {
                throw new IllegalStateException(
                        "Refusing to wipe database '" + database + "': integration tests only run against a *"
                                + TEST_DATABASE_SUFFIX + " database");
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot reach the test database", e);
        }
    }
}
