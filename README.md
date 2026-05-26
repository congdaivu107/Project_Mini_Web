# Enterprise Keycloak Spring Boot Angular Auth Architecture Guide VI

Hệ thống này dựng một luồng đăng nhập tập trung production-style:

1. Angular hiển thị form đăng nhập riêng.
2. Angular gọi Keycloak Direct Grant để lấy token.
3. Keycloak dùng Custom User Storage Provider SPI đọc user từ PostgreSQL.
4. SPI verify mật khẩu BCrypt, trả role mapping cho Keycloak.
5. Keycloak phát JWT.
6. Angular gọi Spring Boot API với `Authorization: Bearer <access_token>`.
7. Spring Boot Resource Server verify JWT và phân quyền bằng role.

> Ghi chú kiến trúc: Direct Grant/Resource Owner Password flow được triển khai vì yêu cầu học tập của project. Với SPA public Internet, Authorization Code + PKCE thường là lựa chọn khuyến nghị hơn. Nếu vẫn dùng Direct Grant, bắt buộc dùng HTTPS, CSP nghiêm ngặt, tránh lưu token trong `localStorage`, và kiểm soát CORS chặt.

## 1. Folder Tree Enterprise

```text
.
├── infrastructure/
│   ├── docker-compose.yml
│   ├── .env.example
│   ├── providers/
│   │   └── keycloak-user-storage-provider.jar
│   ├── postgres/init/
│   │   └── 01-training-auth-schema.sql
│   └── keycloak/realm/
│       └── training-realm-realm.json
│
├── keycloak-user-storage-provider/
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/training/keycloak/provider/
│       │   ├── config/
│       │   ├── entity/
│       │   ├── exception/
│       │   ├── provider/
│       │   ├── repository/
│       │   ├── service/
│       │   ├── tools/
│       │   └── util/
│       └── resources/META-INF/services/
│           └── org.keycloak.storage.UserStorageProviderFactory
│
├── training-backend/
│   ├── pom.xml
│   ├── .env.example
│   └── src/main/
│       ├── java/com/training/backend/
│       │   ├── config/
│       │   ├── controller/
│       │   ├── domain/dto/
│       │   ├── domain/entity/
│       │   ├── exception/
│       │   ├── repository/
│       │   ├── service/
│       │   └── service/impl/
│       └── resources/
│           ├── application.yml
│           └── logback-spring.xml
│
├── training-frontend/
│   ├── angular.json
│   ├── package.json
│   └── src/app/
│       ├── core/
│       │   ├── guards/
│       │   ├── interceptors/
│       │   ├── models/
│       │   └── services/
│       ├── features/
│       │   ├── auth/login/
│       │   └── profile/
│       ├── app.config.ts
│       └── app.routes.ts
│
└── postman/
    └── training-auth.postman_collection.json
```

Vai trò chính:

- `infrastructure`: chạy PostgreSQL, Keycloak, seed schema demo, import realm/client/role.
- `keycloak-user-storage-provider`: SPI Java để Keycloak đọc user ngoài, không sync.
- `training-backend`: Spring Boot Resource Server, chỉ nhận JWT hợp lệ.
- `training-frontend`: Angular standalone app, custom login UI, interceptor, guard.
- `postman`: collection kiểm thử end-to-end.

## 2. Prerequisites trên Macbook M4

Cài các công cụ:

- Docker Desktop for Apple Silicon.
- Java 17 trở lên: `java -version`.
- Maven 3.9 trở lên: `mvn -version`.
- Node.js LTS: `node -v`.
- Angular CLI cùng major với app: `npm install -g @angular/cli@21`.
- VS Code.

Project đang pin Angular `^21.2.0`. Theo trang release chính thức của Angular, v21 đang là dòng được hỗ trợ tại thời điểm hiện tại và v22.0 dự kiến tuần `2026-06-01`.

## 3. Infrastructure Docker

### Bước 1: mở workspace bằng VS Code

```bash
cd /Users/mac/Project_web/Project_Mini_Web
code .
```

### Bước 2: tạo file env local

```bash
cd infrastructure
cp .env.example .env
```

Mở `infrastructure/.env` và đổi password nếu cần. Các biến quan trọng:

```properties
POSTGRES_DB=training_auth
POSTGRES_USER=training_owner
POSTGRES_PASSWORD=training_password
KEYCLOAK_ADMIN=admin
KEYCLOAK_ADMIN_PASSWORD=admin123
KC_SPI_DB_URL=jdbc:postgresql://postgres:5432/training_auth
KC_SPI_DB_USERNAME=training_owner
KC_SPI_DB_PASSWORD=training_password
```

### Bước 3: chạy PostgreSQL trước

```bash
docker compose up -d postgres
docker compose ps
```

PostgreSQL sẽ tự chạy file:

```text
infrastructure/postgres/init/01-training-auth-schema.sql
```

File này tạo:

- `users`
- `roles`
- `user_roles`
- user demo `admin / 123456`
- user demo `user / 123456`

Nếu bạn từng chạy volume cũ và muốn reset dữ liệu:

```bash
docker compose down -v
docker compose up -d postgres
```

## 4. Build Keycloak Custom User Storage SPI

### Bước 1: build jar

```bash
cd ../keycloak-user-storage-provider
mvn clean package
```

Kết quả:

```text
keycloak-user-storage-provider/target/keycloak-user-storage-provider.jar
```

### Bước 2: copy jar vào Keycloak providers

```bash
cp target/keycloak-user-storage-provider.jar ../infrastructure/providers/
```

### Bước 3: chạy Keycloak

```bash
cd ../infrastructure
docker compose up -d keycloak
docker logs -f training-keycloak
```

Keycloak sẽ import realm:

```text
training-realm
```

và client:

```text
angular-frontend
```

Client này là public client và đã bật `Direct Access Grants`.

Realm import cũng tạo sẵn User Federation provider instance:

```text
postgres-users -> custom-postgres-user-storage
```

Không tạo user đăng nhập trong Keycloak. User nguồn nằm ở bảng `users` của PostgreSQL, role nằm ở `roles` và `user_roles`. Khi Angular gửi username/password lên token endpoint, Keycloak gọi provider `custom-postgres-user-storage`, provider đọc PostgreSQL và verify BCrypt, rồi Keycloak mới phát JWT.

## 5. Test Keycloak Direct Grant bằng curl

```bash
curl -X POST "http://localhost:8080/realms/training-realm/protocol/openid-connect/token" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=password" \
  -d "client_id=angular-frontend" \
  -d "username=admin" \
  -d "password=123456"
```

Nếu đúng, response có:

```json
{
  "access_token": "...",
  "refresh_token": "...",
  "token_type": "Bearer"
}
```

Nếu lỗi `invalid_grant`:

- Kiểm tra realm `training-realm` có User Federation provider `postgres-users`.
- Kiểm tra user `admin` tồn tại trong bảng `users`.
- Kiểm tra roles `ROLE_ADMIN`, `ROLE_USER` tồn tại trong realm.
- Nếu từng chạy volume cũ có realm đã import trước đó, chạy lại từ đầu bằng `docker compose down -v`, sau đó start lại PostgreSQL và Keycloak khi jar provider đã nằm trong `infrastructure/providers`.
- Kiểm tra log: `docker logs -f training-keycloak`.

## 6. Chạy Spring Boot Backend

### Bước 1: tạo env backend

```bash
cd ../training-backend
cp .env.example .env
```

Mở `training-backend/.env`:

```properties
APP_DATASOURCE_URL=jdbc:postgresql://localhost:5432/training_auth
APP_DATASOURCE_USERNAME=training_owner
APP_DATASOURCE_PASSWORD=training_password
KEYCLOAK_ISSUER_URI=http://localhost:8080/realms/training-realm
KEYCLOAK_CLIENT_ID=angular-frontend
CORS_ALLOWED_ORIGINS=http://localhost:4200
SERVER_PORT=8081
```

### Bước 2: chạy app

```bash
mvn spring-boot:run
```

API public:

```bash
curl http://localhost:8081/api/public/health
```

API protected cần token:

```bash
curl http://localhost:8081/api/profile/me \
  -H "Authorization: Bearer <access_token>"
```

Rationale:

- Backend không xử lý username/password.
- Backend chỉ verify JWT qua `issuer-uri`.
- Role được bóc từ `realm_access.roles`.
- `@PreAuthorize("hasRole('USER')")` dùng authority `ROLE_USER`.

## 7. Chạy Angular Frontend

### Bước 1: cài dependency

```bash
cd ../training-frontend
npm install
```

### Bước 2: chạy dev server

```bash
npm start
```

Mở:

```text
http://localhost:4200
```

Đăng nhập:

```text
admin / 123456
```

hoặc:

```text
user / 123456
```

Rationale frontend:

- `auth.service.ts`: gọi Keycloak token endpoint, quản lý auth state bằng Angular Signal.
- `token-storage.service.ts`: lưu token trong `sessionStorage`, không dùng `localStorage`.
- `auth.interceptor.ts`: tự gắn Bearer token và refresh nếu access token hết hạn.
- `auth.guard.ts`: chặn route khi chưa đăng nhập.
- `login.component.*`: form reactive, validate username/password, UI standalone.

## 8. Kiểm thử bằng Postman

Import file:

```text
postman/training-auth.postman_collection.json
```

Chạy theo thứ tự:

1. `01 - Keycloak Login Direct Grant`
2. `02 - Spring Public Health`
3. `03 - Spring Protected Profile`
4. `04 - Spring Admin Only`

Request login có script Tests:

```javascript
const json = pm.response.json();
pm.collectionVariables.set('current_access_token', json.access_token);
pm.collectionVariables.set('current_refresh_token', json.refresh_token || '');
```

Vì vậy các request backend sẽ tự dùng:

```text
Authorization: Bearer {{current_access_token}}
```

Case nên test:

- `admin / 123456`: login thành công, gọi `/api/profile/admin` được `200`.
- `user / 123456`: login thành công, gọi `/api/profile/admin` được `403`.
- Sai password: Keycloak trả `400 invalid_grant`.
- Gọi `/api/profile/me` không token: backend trả JSON `401`.

## 9. Luồng dữ liệu chi tiết

```text
Angular Login Form
  |
  | POST /realms/training-realm/protocol/openid-connect/token
  | grant_type=password
  v
Keycloak
  |
  | calls Custom User Storage Provider SPI
  v
SPI UserRepository
  |
  | SELECT users + roles FROM PostgreSQL
  v
PostgreSQL
  |
  | returns password_hash + roles
  v
SPI UserValidationService
  |
  | BCrypt matches(rawPassword, passwordHash)
  v
Keycloak
  |
  | creates JWT with realm_access.roles
  v
Angular
  |
  | GET /api/profile/me
  | Authorization: Bearer access_token
  v
Spring Boot Resource Server
  |
  | verifies issuer + signature
  | maps ROLE_ADMIN / ROLE_USER
  v
Protected API
```

## 10. Debug nhanh

Keycloak log:

```bash
cd infrastructure
docker logs -f training-keycloak
```

Postgres log:

```bash
docker logs -f training-postgres
```

Backend log:

```bash
cd training-backend
mvn spring-boot:run
```

Kiểm tra container:

```bash
docker compose ps
```

Kiểm tra provider jar đã mount:

```bash
ls infrastructure/providers
```

## 11. File quan trọng cần mở trong VS Code

- Docker: `infrastructure/docker-compose.yml`
- Seed DB: `infrastructure/postgres/init/01-training-auth-schema.sql`
- SPI Factory: `keycloak-user-storage-provider/src/main/java/com/training/keycloak/provider/provider/CustomUserStorageProviderFactory.java`
- SPI Provider: `keycloak-user-storage-provider/src/main/java/com/training/keycloak/provider/provider/CustomUserStorageProvider.java`
- SPI Repository: `keycloak-user-storage-provider/src/main/java/com/training/keycloak/provider/repository/UserRepository.java`
- Backend Security: `training-backend/src/main/java/com/training/backend/config/SecurityConfig.java`
- Backend JWT Roles: `training-backend/src/main/java/com/training/backend/config/JwtAuthConverter.java`
- Backend Profile API: `training-backend/src/main/java/com/training/backend/controller/ProfileController.java`
- Angular Auth Service: `training-frontend/src/app/core/services/auth.service.ts`
- Angular Interceptor: `training-frontend/src/app/core/interceptors/auth.interceptor.ts`
- Angular Login UI: `training-frontend/src/app/features/auth/login/login.component.html`

## 12. Thứ tự chạy chuẩn từ A-Z

```bash
# 1. Infrastructure env
cd /Users/mac/Project_web/Project_Mini_Web/infrastructure
cp .env.example .env
docker compose up -d postgres

# 2. Build SPI
cd ../keycloak-user-storage-provider
mvn clean package
cp target/keycloak-user-storage-provider.jar ../infrastructure/providers/

# 3. Start Keycloak
cd ../infrastructure
docker compose up -d keycloak
docker logs -f training-keycloak

# 4. Backend
cd ../training-backend
cp .env.example .env
mvn spring-boot:run

# 5. Frontend, mở terminal mới
cd /Users/mac/Project_web/Project_Mini_Web/training-frontend
npm install
npm start
```

Sau bước 5, mở:

```text
http://localhost:4200
```

Tài khoản demo:

```text
admin / 123456
user / 123456
```

Hai tài khoản này là bản ghi trong PostgreSQL, không phải user được tạo trong Keycloak.
