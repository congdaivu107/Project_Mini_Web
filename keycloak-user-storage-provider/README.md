# Keycloak PostgreSQL User Storage Provider

Provider này cho Keycloak đọc user trực tiếp từ PostgreSQL:

- Không import/sync user vào Keycloak.
- Mật khẩu được verify bằng BCrypt.
- Role lấy từ bảng `roles` và `user_roles`, sau đó map thành realm role trong token.

## Build

```bash
cd keycloak-user-storage-provider
mvn clean package
cp target/keycloak-user-storage-provider.jar ../infrastructure/providers/
cd ../infrastructure
docker compose restart keycloak
```

Với realm import hiện tại, Keycloak tự có provider instance:

```text
postgres-users -> custom-postgres-user-storage
```

Tài khoản đăng nhập không được tạo trong Keycloak. Provider sẽ đọc bảng PostgreSQL `users`, kiểm tra BCrypt trong `password_hash`, rồi map role từ `roles` và `user_roles` vào realm roles.

## Environment

Keycloak container cần có các biến:

```properties
KC_SPI_DB_URL=jdbc:postgresql://postgres:5432/training_auth
KC_SPI_DB_USERNAME=training_owner
KC_SPI_DB_PASSWORD=training_password
```

## Provider ID

Nếu cần cấu hình thủ công trên một realm khác trong Keycloak Admin Console:

`User federation` -> `Add provider` -> `custom-postgres-user-storage`
