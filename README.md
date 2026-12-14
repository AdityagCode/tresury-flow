# TreasuryFlow

Payment approval and treasury workflow: employees raise vendor payments, risk rules check them,
a Finance Manager reviews, an Approver approves within their authority limit, and a simulated
bank processes the payment asynchronously. Every step is recorded in an audit trail.

## Tech stack

- Java 21, Spring Boot 3.5, Spring Security (JWT), Spring Data JPA
- MySQL 8.0.16+ with Flyway migrations
- React + Vite + TypeScript (frontend, coming in a later phase)

## Prerequisites

- JDK 21 or newer, with `JAVA_HOME` pointing at the JDK folder (not its `bin` folder)
- Maven 3.9+
- MySQL 8.0.16+ running locally

## Running the backend

Set the database credentials for your shell (PowerShell):

```powershell
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "<your MySQL password>"
```

Then start the app from the `backend` folder:

```powershell
mvn spring-boot:run
```

On first start, the `treasuryflow` database is created and Flyway applies
`V1__init_schema.sql` and `V2__seed_data.sql`.

| Variable      | Default                                       |
|---------------|-----------------------------------------------|
| `DB_HOST`     | `localhost`                                   |
| `DB_PORT`     | `3306`                                        |
| `DB_URL`      | built from `DB_HOST` and `DB_PORT`; set it to override the whole URL |
| `DB_USERNAME` | `root`                                        |
| `DB_PASSWORD` | empty                                         |
| `SERVER_PORT` | `8080`                                        |
| `JWT_SECRET`  | empty: a random key per start (dev only); use 32+ characters elsewhere |
| `COOKIE_SECURE` | `false`; set `true` behind HTTPS            |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173`              |

## Authentication

| Method | Path | Who | Notes |
|--------|------|-----|-------|
| POST | `/api/auth/login` | anyone | body `{email, password}`; returns a 15-minute access token, sets the refresh cookie |
| POST | `/api/auth/refresh` | refresh cookie | rotates the refresh token; reusing an old one ends all the user's sessions |
| POST | `/api/auth/logout` | refresh cookie | revokes the refresh token, clears the cookie |
| GET  | `/api/auth/me` | logged in | the current user |
| GET  | `/api/admin/users` | Admin | paged list, optional `?role=` filter |

Send the access token as `Authorization: Bearer <token>`. Five wrong passwords lock an
account for 15 minutes.

## Demo logins

Every demo user's password is `Password@123`.

| Role            | Email                          | Approval limit |
|-----------------|--------------------------------|----------------|
| Admin           | admin@treasuryflow.test        | –              |
| Employee        | ravi@treasuryflow.test         | –              |
| Employee        | neha@treasuryflow.test         | –              |
| Finance Manager | finance@treasuryflow.test      | –              |
| Approver        | approver1@treasuryflow.test    | ₹1,00,000      |
| Approver        | approver2@treasuryflow.test    | ₹5,00,000      |

Seeded data also includes three bank accounts (HDFC, ICICI, SBI), five vendors (one blocklisted)
and four risk rules (insufficient balance, daily limit, blocklist: BLOCK; duplicate: FLAG).

## Project structure

```
backend/src/main/java/com/treasuryflow/
├── config/  security/  controller/  service/ (+ impl/)
├── statemachine/  risk/  bank/
├── repository/  entity/  enums/  dto/ (request/, response/)  mapper/
└── event/  exception/  util/
backend/src/main/resources/db/migration/   Flyway scripts
```
