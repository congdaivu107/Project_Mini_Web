package com.training.keycloak.provider.repository;

import com.training.keycloak.provider.config.DatabaseConfig;
import com.training.keycloak.provider.entity.UserEntity;
import com.training.keycloak.provider.exception.UserStorageException;
import org.jboss.logging.Logger;

import javax.sql.DataSource;
import java.sql.Array;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

public class UserRepository {

    private static final Logger LOG = Logger.getLogger(UserRepository.class);

    private static final String BASE_SELECT = """
            SELECT
                u.id,
                u.username,
                u.password_hash,
                u.email,
                u.first_name,
                u.last_name,
                u.enabled,
                u.email_verified,
                COALESCE(
                    ARRAY_AGG(r.name ORDER BY r.name) FILTER (WHERE r.name IS NOT NULL),
                    ARRAY[]::VARCHAR[]
                ) AS roles
            FROM users u
            LEFT JOIN user_roles ur ON ur.user_id = u.id
            LEFT JOIN roles r ON r.id = ur.role_id
            """;

    private final DataSource dataSource;

    public UserRepository() {
        this(DatabaseConfig.getDataSource());
    }

    UserRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public Optional<UserEntity> findById(Long id) {
        return findOne(BASE_SELECT + " WHERE u.id = ? GROUP BY u.id", statement -> statement.setLong(1, id));
    }

    public Optional<UserEntity> findByUsername(String username) {
        return findOne(
                BASE_SELECT + " WHERE LOWER(u.username) = LOWER(?) GROUP BY u.id",
                statement -> statement.setString(1, username)
        );
    }

    public Optional<UserEntity> findByEmail(String email) {
        return findOne(
                BASE_SELECT + " WHERE LOWER(u.email) = LOWER(?) GROUP BY u.id",
                statement -> statement.setString(1, email)
        );
    }

    private Optional<UserEntity> findOne(String sql, StatementBinder binder) {
        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            binder.bind(statement);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(mapRow(resultSet));
            }
        } catch (SQLException ex) {
            LOG.error("Error querying custom user storage", ex);
            throw new UserStorageException("Cannot query custom user storage", ex);
        }
    }

    private UserEntity mapRow(ResultSet resultSet) throws SQLException {
        UserEntity user = new UserEntity();
        user.setId(resultSet.getLong("id"));
        user.setUsername(resultSet.getString("username"));
        user.setPasswordHash(resultSet.getString("password_hash"));
        user.setEmail(resultSet.getString("email"));
        user.setFirstName(resultSet.getString("first_name"));
        user.setLastName(resultSet.getString("last_name"));
        user.setEnabled(resultSet.getBoolean("enabled"));
        user.setEmailVerified(resultSet.getBoolean("email_verified"));
        user.setRoles(readRoles(resultSet.getArray("roles")));
        return user;
    }

    private Set<String> readRoles(Array array) throws SQLException {
        if (array == null) {
            return Set.of();
        }
        Object rawArray = array.getArray();
        if (rawArray instanceof String[] roles) {
            return new LinkedHashSet<>(Arrays.asList(roles));
        }
        return Set.of();
    }

    @FunctionalInterface
    private interface StatementBinder {
        void bind(PreparedStatement statement) throws SQLException;
    }
}

