# SOA Architecture System: Auth Service (TH1-TH2) & Product Service (TH3)

Dự án đã được đồng bộ hoàn toàn theo **Chuẩn kiến trúc SOA TH1–TH6** (Spring Boot `3.3.4`, Java `21 LTS`, chuẩn phản hồi thống nhất `ApiResponse<T>`), sẵn sàng ghép nối trực tiếp với `order-service` (`8083`) và `reporting-service` (`8084`).

---

## 1. Tổng quan Kiến trúc Dịch vụ (Service Topology)

```text
[ Client / Postman / Order / Reporting Service ]
       │
       ├─ (1) POST http://localhost:8081/api/auth/login  (alias: /auth/login)
       │      └──► [ auth-service (Port 8081) ]
       │           ├── CSDL riêng: ./data/auth_db (bảng users có cột token)
       │           └── Trả về ApiResponse<AuthResponse> (JWT Bearer Token)
       │
       └─ (2) GET / POST / PUT / DELETE http://localhost:8082/products
              Header: Authorization: Bearer <token>
              └──► [ product-service (Port 8082) ]
                   ├── CSDL riêng: ./data/product_db (có price, cost_price, quantity)
                   │
                   └── (3) [Inter-Service HTTP REST Call]
                           GET http://localhost:8081/api/auth/validate
                           Header: Bearer <token>
                           └──► [ auth-service ] xác thực token & trả về ApiResponse<TokenValidationResponse>
```

---

## 2. Thông tin Dịch vụ & Cổng mạng (Đồng bộ toàn hệ thống TH1–TH6)

| Dịch vụ | Port | Database | Endpoints chính | Swagger UI |
| :--- | :---: | :---: | :--- | :--- |
| **`auth-service`** | **`8081`** | `auth_db` | `POST /api/auth/login`, `POST /api/auth/register`, `GET/POST /api/auth/validate`, `GET /api/auth/me`, `GET /api/auth/health`, `GET /hello` *(alias `/auth/**`)* | `http://localhost:8081/swagger-ui.html` |
| **`product-service`** | **`8082`** | `product_db` | `GET/POST/PUT/DELETE /products`, `PUT /products/{id}/deduct-stock`, `PUT /products/{id}/restore-stock`, `GET /products/health` | `http://localhost:8082/swagger-ui.html` |

### Tài khoản mặc định (Đồng bộ):
- `admin` / `admin123` (`ROLE_ADMIN`, `ROLE_USER`)
- `john_doe` / `password123` (`ROLE_USER`)
- `customer1` / `customer123` (`ROLE_USER`)
- `hoang` / `123456` (`ROLE_ADMIN`, `ROLE_USER`)

*(Hỗ trợ gửi mật khẩu dạng thường, mã hóa Base64 hoặc băm MD5 từ client theo đề TH2).*

---

## 3. Hướng dẫn Khởi chạy & Kiểm thử

### Khởi chạy đồng thời 2 dịch vụ
```bash
./run-all.sh
```

### Chạy Unit & Integration Test
```bash
mvn clean test
```

### Kiểm thử luồng liên dịch vụ
```bash
./test-soa.sh
```
