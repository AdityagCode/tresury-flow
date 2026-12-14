# TreasuryFlow

Payment approval and treasury workflow: employees raise vendor payments, risk rules check them,
a Finance Manager reviews, an Approver approves within their authority limit, and a simulated
bank processes the payment asynchronously. Every step is recorded in an audit trail.

## Tech stack

- Java 21, Spring Boot 3.5, Spring Security (JWT), Spring Data JPA
- MySQL 8.0.16+ with Flyway migrations
- React 19 + Vite + TypeScript, TanStack Query, React Hook Form + Zod, Tailwind CSS

## Prerequisites

- JDK 21 or newer, with `JAVA_HOME` pointing at the JDK folder (not its `bin` folder)
- Maven 3.9+
- MySQL 8.0.16+ running locally
- Node.js 20+ (for the frontend)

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
the migrations in `db/migration` (schema, demo data, and a fix-up for funds reserved before Phase 6).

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
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5180`              |
| `BUSINESS_TIME_ZONE` | `Asia/Kolkata`; daily limits reset at midnight here |
| `BANK_FAILURE_RATE` | `0.1`; share of payments the simulated bank rejects (0 to 1) |

## Running the frontend

Start the backend first, then:

```powershell
cd frontend
npm install
npm run dev
```

Open http://localhost:5180 and sign in with one of the demo logins below. The dev server
forwards `/api` to the backend on port 8080, so the browser sees a single origin.

- The access token is kept in memory only; the refresh token is an httpOnly cookie, so a
  page reload restores the session without signing in again.
- Each role gets its own pages: Employees raise and track payments, the Finance Manager
  works the review queue, Approvers the approval queue, and the Admin manages risk rules.
- Buttons appear only for actions the user may take, but the backend checks every request.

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

## Payments

| Method | Path | Who | Notes |
|--------|------|-----|-------|
| POST | `/api/payments` | Employee | header `Idempotency-Key` (8–64 chars, a UUID works); 201 new, 200 replay, 422 key reused with different details |
| GET  | `/api/payments` | all, scoped | `?status=&vendorId=&from=&to=&page=&size=&sort=` |
| GET  | `/api/payments/{id}` | all, scoped | includes the risk check results, the bank result and the status timeline |
| POST | `/api/payments/{id}/cancel` | Employee (owner) | only while `PENDING_REVIEW` |
| POST | `/api/payments/{id}/review` | Finance Manager | `{decision: FORWARD \| REJECT, remarks}`; remarks required to reject |
| POST | `/api/payments/{id}/approve` | Approver | not own or reviewed request; amount within approval limit; reserves the funds (422 if the balance no longer covers it) |
| POST | `/api/payments/{id}/reject` | Approver | `{reason}` required |
| GET  | `/api/vendors` | all | |
| GET  | `/api/accounts` | all | balances only for Admin and Finance Manager |

Visibility: employees see their own requests; approvers see requests awaiting approval and
any they acted on; Admin and Finance Manager see all. Anything else answers 404.

## Risk checks

Every new payment runs the enabled rules before it is saved:

| Code | Checks | Default |
|------|--------|---------|
| `INSUFFICIENT_BALANCE` | the amount fits the account's available balance (balance minus reserved funds) | BLOCK |
| `DAILY_LIMIT` | today's active payments from the account plus this one stay within its daily limit | BLOCK |
| `BLOCKLIST` | the vendor is not blocklisted | BLOCK |
| `DUPLICATE` | no other active payment to the vendor for the same amount within `windowHours` (24) | FLAG |

A failed BLOCK rule refuses the payment with 422 and lists the failures in `details`; the
attempt is audited but nothing is saved. A failed FLAG rule lets the payment through; the
result is stored with it, shown on the detail, and the list marks it `flagged`.

| Method | Path | Who | Notes |
|--------|------|-----|-------|
| GET   | `/api/admin/risk-rules` | Admin | |
| PATCH | `/api/admin/risk-rules/{id}` | Admin | any of `{enabled, action, params}`; params are checked by the rule |

## Payment processing

Approving a payment reserves its amount on the source account, so the available balance
(balance minus reserved funds) drops at once and no other payment can spend it. Once the
approval commits, a background thread sends the payment to the bank:

```
APPROVED -> PROCESSING -> COMPLETED   balance debited, reservation cleared
                       -> FAILED      reservation released, balance unchanged
```

The bank is a simulator behind the `BankGateway` interface: it takes 1–3 seconds and rejects
about 10% of payments with a realistic reason. Each result is stored in `transactions` with
the bank reference. Every 30 seconds a recovery job retries payments left in `APPROVED` or
`PROCESSING` for more than 2 minutes (for example after a restart); processing is idempotent,
so a retry never pays twice.

## Audit log, transactions and dashboard

| Method | Path | Who | Notes |
|--------|------|-----|-------|
| GET | `/api/audit-logs` | Admin, Finance Manager | `?userId=&action=&entityType=&entityId=&from=&to=`; newest first |
| GET | `/api/transactions` | Admin, Finance Manager | `?accountId=&status=&from=&to=`; includes the balance after each debit |
| GET | `/api/dashboard/summary` | Admin, Finance Manager, Approver | payments by status, flagged payments awaiting a decision, today's activity; account positions for Admin and Finance Manager only |

Every `from`/`to` filter takes inclusive dates (`yyyy-MM-dd`) in the business time zone,
and "today" on the dashboard is the business day there too.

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

## Tests

From the `backend` folder:

```powershell
mvn test     # unit tests only; no database needed
mvn verify   # unit tests, then the integration tests against MySQL
```

- **Unit tests** (`*Test`, about 210) cover the state machine, every risk rule, the approval rules,
  fund reservation, the bank processor and the recovery job, with the database mocked.
- **Integration tests** (`*IT`) drive the real application over HTTP with MockMvc against a
  separate MySQL database, `treasuryflow_test`, using the same `DB_*` settings (override the
  whole URL with `TEST_DB_URL`). They cover sign-in, token refresh and lockout, the full payment
  flow through to the bank, risk blocks and flags, and the 403 cases: an employee or finance
  manager approving, approving above the limit, and approving a request you raised.
- The test database is **wiped and rebuilt** from the migrations at the start of every run. The
  tests refuse to start if the database name does not end in `_test`, so they cannot touch real data.

## Project structure

```
backend/src/main/java/com/treasuryflow/
├── config/  security/  controller/  service/ (+ impl/)
├── statemachine/  risk/  bank/
├── repository/  entity/  enums/  dto/ (request/, response/)  mapper/
└── event/  exception/  util/
backend/src/main/resources/db/migration/   Flyway scripts
```

```
frontend/src/
├── api/         axios client (token refresh), endpoints, types
├── auth/        AuthContext, ProtectedRoute, role settings
├── components/  StatusBadge, RiskCheckList, StatusTimeline, ReasonDialog, ui
├── layouts/     AppLayout with the role-based sidebar
├── pages/       Login, Dashboard, Transactions, AuditLog, payments/, admin/
└── utils/       money and date formatting, error messages
```
