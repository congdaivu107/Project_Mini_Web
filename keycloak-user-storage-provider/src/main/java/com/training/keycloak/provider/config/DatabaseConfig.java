package com.training.keycloak.provider.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.jboss.logging.Logger;

import javax.sql.DataSource;

public final class DatabaseConfig {

    private static final Logger LOG = Logger.getLogger(DatabaseConfig.class);
    private static volatile HikariDataSource dataSource;

    private DatabaseConfig() {
    }

    public static DataSource getDataSource() {
        if (dataSource == null) {
            synchronized (DatabaseConfig.class) {
                if (dataSource == null) {
                    dataSource = createDataSource();
                }
            }
        }
        return dataSource;
    }

    public static void close() {
        HikariDataSource current = dataSource;
        if (current != null && !current.isClosed()) {
            current.close();
            LOG.info("Closed PostgreSQL pool for custom Keycloak provider");
        }
    }

    public static void validateRequiredEnvironment() {
        requiredEnv("KC_SPI_DB_URL");
        requiredEnv("KC_SPI_DB_USERNAME");
        requiredEnv("KC_SPI_DB_PASSWORD");
    }

    private static HikariDataSource createDataSource() {
        validateRequiredEnvironment();

        HikariConfig config = new HikariConfig();
        config.setPoolName("keycloak-postgres-user-provider-pool");
        config.setJdbcUrl(requiredEnv("KC_SPI_DB_URL"));
        config.setUsername(requiredEnv("KC_SPI_DB_USERNAME"));
        config.setPassword(requiredEnv("KC_SPI_DB_PASSWORD"));
        config.setDriverClassName("org.postgresql.Driver");
        config.setMaximumPoolSize(intEnv("KC_SPI_DB_POOL_MAX_SIZE", 10));
        config.setMinimumIdle(intEnv("KC_SPI_DB_POOL_MIN_IDLE", 2));
        config.setConnectionTimeout(longEnv("KC_SPI_DB_CONNECTION_TIMEOUT_MS", 20_000L));
        config.setIdleTimeout(longEnv("KC_SPI_DB_IDLE_TIMEOUT_MS", 30_000L));
        config.setMaxLifetime(longEnv("KC_SPI_DB_MAX_LIFETIME_MS", 1_800_000L));
        config.setValidationTimeout(longEnv("KC_SPI_DB_VALIDATION_TIMEOUT_MS", 5_000L));

        LOG.infof("Creating PostgreSQL pool for custom Keycloak provider: %s", config.getJdbcUrl());
        return new HikariDataSource(config);
    }

    private static String requiredEnv(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing required environment variable: " + name);
        }
        return value;
    }

    private static int intEnv(String name, int defaultValue) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? defaultValue : Integer.parseInt(value);
    }

    private static long longEnv(String name, long defaultValue) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? defaultValue : Long.parseLong(value);
    }
}

