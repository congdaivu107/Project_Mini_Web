CREATE TABLE IF NOT EXISTS roles (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    description VARCHAR(255),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(100) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    first_name VARCHAR(100),
    last_name VARCHAR(100),
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS user_roles (
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role_id BIGINT NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    PRIMARY KEY (user_id, role_id)
);

CREATE INDEX IF NOT EXISTS idx_users_username_lower ON users (LOWER(username));
CREATE INDEX IF NOT EXISTS idx_users_email_lower ON users (LOWER(email));
CREATE INDEX IF NOT EXISTS idx_user_roles_user_id ON user_roles (user_id);
CREATE INDEX IF NOT EXISTS idx_user_roles_role_id ON user_roles (role_id);

INSERT INTO roles(name, description)
VALUES
    ('ROLE_ADMIN', 'System administrator'),
    ('ROLE_USER', 'Regular authenticated user')
ON CONFLICT (name) DO NOTHING;

-- Demo password for both users is: 123456
-- Generate a new one with keycloak-user-storage-provider/src/main/java/.../tools/PasswordHashCli.java before real production use.
INSERT INTO users(username, password_hash, email, first_name, last_name, enabled, email_verified)
VALUES
    ('admin', '$2a$10$rlDMe.gz3VxMbqi3HtWZr.CRh4oCijWVaop4wE9eHzHOee2eDD/FO', 'admin@example.com', 'Training', 'Admin', TRUE, TRUE),
    ('user', '$2a$10$rlDMe.gz3VxMbqi3HtWZr.CRh4oCijWVaop4wE9eHzHOee2eDD/FO', 'user@example.com', 'Training', 'User', TRUE, TRUE)
ON CONFLICT (username) DO UPDATE SET
    password_hash = EXCLUDED.password_hash,
    email = EXCLUDED.email,
    first_name = EXCLUDED.first_name,
    last_name = EXCLUDED.last_name,
    enabled = EXCLUDED.enabled,
    email_verified = EXCLUDED.email_verified,
    updated_at = NOW();

INSERT INTO user_roles(user_id, role_id)
SELECT u.id, r.id
FROM users u
JOIN roles r ON r.name IN ('ROLE_ADMIN', 'ROLE_USER')
WHERE u.username = 'admin'
ON CONFLICT DO NOTHING;

INSERT INTO user_roles(user_id, role_id)
SELECT u.id, r.id
FROM users u
JOIN roles r ON r.name = 'ROLE_USER'
WHERE u.username = 'user'
ON CONFLICT DO NOTHING;
