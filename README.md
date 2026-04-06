# 💰 Finance Dashboard API — Java Spring Boot

A **scalable backend system** powering a financial dashboard with robust user management, transaction tracking, role-based access control, and real-time analytics.

Built with a production-ready architecture focusing on **performance, security, and maintainability**.

---

## 🚀 Tech Stack

- ⚡ Backend: Java 17, Spring Boot 3.2
- 🗄️ Database: MongoDB (Spring Data MongoDB)
- 🔐 Authentication: JSON Web Tokens (JWT) via jjwt
- 🛡️ Security: Spring Security with RBAC
- 🧩 Architecture: Layered (Controller → Service → Repository)

---

## 🌟 Key Features

### 👤 User & Role Management
- Role-Based Access Control (RBAC) via Spring Security
- Active / Inactive (Suspended) user states
- Secure authentication & authorization with BCrypt (strength 12)

### 💸 Financial Records
- Full CRUD operations (Income & Expenses)
- Filtering, pagination & sorting
- Audit logging on every mutation
- CSV import/export support

### 📊 Advanced Analytics
- Monthly financial trends (MongoDB Aggregation Pipelines)
- Category-based breakdowns
- Dashboard summaries (income, expenses, balance, growth)
- Recent activity tracking
- 📈 AI-based 3-month forecast (Linear Regression)

### ✅ Validation & Error Handling
- Jakarta Bean Validation on DTOs
- Centralized `@RestControllerAdvice` exception handler
- Consistent JSON API responses
- Handles duplicate keys, validation errors, cast errors

---

## 🔐 Access Control (RBAC)

| Role        | Access Level |
|-------------|-------------|
| 👁️ Viewer   | View dashboard summaries, trends, recent activity |
| 📊 Analyst  | View + filter records, access forecasts & insights |
| 🛠️ Admin    | Full control (users + records + audit logs) |

---

## ⚙️ Getting Started

### Prerequisites
- Java 17+
- Maven 3.8+
- MongoDB Atlas or local MongoDB instance

### 1️⃣ Clone & Navigate
```bash
cd Finance-Spring-Backend
```

### 2️⃣ Configure Environment
Edit `src/main/resources/application.properties`:

```properties
server.port=5000
spring.data.mongodb.uri=your_mongodb_connection_string
app.jwt.secret=your_secret_key
app.jwt.expiration-ms=604800000
```

### 3️⃣ Build & Run
```bash
mvn clean install
mvn spring-boot:run
```

📌 Note: The first registered user is automatically assigned as Admin.

---

## 📚 API Endpoints

### 🔑 Auth
- POST /api/auth/register → Register user
- POST /api/auth/login → Login & get JWT
- GET /api/auth/me → Get current user

---

### 📊 Dashboard
- GET /api/dashboard/summary → Income, expenses, balance (Analyst/Admin)
- GET /api/dashboard/by-category → Category breakdown (All roles)
- GET /api/dashboard/trends → Monthly trends (All roles)
- GET /api/dashboard/recent → Recent transactions (All roles)
- GET /api/dashboard/forecast → AI forecast (Analyst/Admin)

---

### 💸 Records
- POST /api/records → Create record (Admin)
- GET /api/records → List records (Authenticated)
- GET /api/records/:id → Record details (Authenticated)
- PUT /api/records/:id → Update record (Admin)
- DELETE /api/records/:id → Delete record (Admin)
- POST /api/records/import → CSV import (Admin)
- GET /api/records/export → Export CSV (Authenticated)

---

### 👥 Users (Admin Only)
- GET /api/users → List users
- GET /api/users/:id → User details
- PUT /api/users/:id → Update user
- PATCH /api/users/:id/role → Change role
- PATCH /api/users/:id/status → Toggle status
- DELETE /api/users/:id → Delete user

---

### 📝 Audit Logs (Admin)
- GET /api/audit → Track system activities

---

### ❤️ Health Check
- GET /api/health → API status

---

## 🧠 Architecture Highlights

- ⚡ MongoDB Aggregation Pipelines via `MongoTemplate` for high-performance analytics
- 🔒 Spring Security with `@PreAuthorize` annotations for clean RBAC separation
- 📦 Layered Architecture (Controller → Service → Repository) for scalability
- 📊 Linear Regression forecasting built natively in Java
- 🛡️ Global Exception Handler (`@RestControllerAdvice`) for consistent error responses
- ✅ Jakarta Bean Validation for strict input enforcement

---

## ⚖️ Design Decisions & Tradeoffs

- **Spring Security over manual middleware** → Industry-standard RBAC, more secure
- **First User = Admin** → Simplifies onboarding (same as original Node version)
- **Enum-based Categories** → Lightweight but less flexible
- **MongoTemplate Aggregation over in-memory processing** → Better performance
- **BCrypt strength 12** → Matching the original Node.js password hashing strength

---

## 🔮 Future Improvements

- Dynamic category management
- Multi-currency support
- Swagger/OpenAPI documentation
- Advanced ML forecasting models
- Docker + CI/CD integration

---

## 👨‍💻 Author

**Parisineti Venkata Nisyal**
🚀 Full Stack Developer

- 📧 Email: parisinetinisyal@gmail.com
- 🔗 GitHub: https://github.com/Nisyal