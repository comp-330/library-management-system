# Library Management System API

Node.js and Express backend for the Kisii University Library Management System. It provides member authentication, catalogue management, loans, reservations, fines, AI-assisted library features, and external integrations.

## Contents

- [Architecture](#architecture)
- [Requirements and local setup](#requirements-and-local-setup)
- [Configuration](#configuration)
- [Run and test](#run-and-test)
- [API conventions](#api-conventions)
- [Endpoints](#endpoints)
- [API examples](#api-examples)
- [Authentication, security, and operations](#authentication-security-and-operations)
- [Demo data](#demo-data-local-development-only)

## Architecture

The application separates HTTP handling, business rules, and persistence:

```text
HTTP request
  -> Express app and global middleware (src/app.js)
  -> route (src/routes/)
  -> authentication, authorization, and Joi validation (src/middlewares/, src/schemas/)
  -> controller (src/controllers/)
  -> service/business rules (src/services/)
  -> repository/SQL (src/repositories/)
  -> MySQL or MariaDB (mysql2 connection pool)
```

- **`src/server.js`** validates startup configuration, starts the HTTP server, runs the reservation-expiry sweep once per minute, and closes the server and database pool on `SIGINT` or `SIGTERM`.
- **`src/app.js`** configures Express, request logging, Helmet, CORS, JSON/form parsing, health endpoints, API routes, and the final 404/error handlers.
- **`src/routes/`** maps HTTP methods and paths to middleware and controllers. All API routes are mounted under `/v1`.
- **`src/controllers/`** translates HTTP requests into service calls and formats responses.
- **`src/services/`** implements domain rules, such as ownership checks, loan renewals, reservation eligibility, and payment workflows.
- **`src/repositories/`** contains database access. The shared `mysql2/promise` pool is configured in `src/config/database.js`.
- **`src/schemas/`** defines Joi request validation.
- **`src/middlewares/`** contains JWT authentication, role authorization, validation, rate limiting, request logging, and error handling.
- **`src/config/`** loads environment settings and configures CORS, Gemini, database readiness, and logging.
- **`src/utils/`** contains shared API errors/responses, JWT helpers, async handling, and transaction handling.
- **`database/`** contains the initial schema, seed data, migrations, and database setup instructions.
- **`tests/unit/`** tests isolated logic; **`tests/integration/`** tests HTTP routes and selected database behavior.

The notification controller, service, repository, and route files exist, but notifications are not currently mounted by `src/app.js` and therefore have no public API endpoints.

## Requirements and local setup

1. Install a supported Node.js runtime and MySQL 8.0.16+ or MariaDB 11.8.9.
2. From this directory, install dependencies:

   ```bash
   npm install
   ```

3. Create the `library_management` database, create a dedicated application user, and load the schema. Follow [Database setup](database/README.md). For an empty database, the schema import is:

   ```bash
   mysql -u YOUR_DB_USER -p -h localhost library_management < database/schema.sql
   ```

   The database and tables are **not** created automatically when the API starts. The schema file expects the database to exist. Do not re-import it into a database that already contains tables; use the documented migrations for existing databases.

4. Create a local `.env` from the example and replace the placeholders:

   ```bash
   cp .env.example .env
   ```

   Configure at minimum `DB_HOST`, `DB_PORT`, `DB_USER`, `DB_PASSWORD`, `DB_NAME`, and a secure `JWT_SECRET`. Keep `.env` private and out of version control.

5. Start the development server:

   ```bash
   npm run dev
   ```

   The API listens on `http://localhost:3000` by default. For a non-watching process, use `npm start`.

## Configuration

See [.env.example](.env.example) for the full list and comments.

| Variable | Default / requirement | Purpose |
|---|---|---|
| `NODE_ENV` | `development` | Runtime environment. |
| `PORT` | `3000` | HTTP listening port. |
| `DB_HOST` | `localhost` | MySQL/MariaDB host. |
| `DB_PORT` | `3306` | MySQL/MariaDB port. |
| `DB_USER`, `DB_PASSWORD`, `DB_NAME` | Set locally; user and database name are required | Application database credentials and database. Do not use the database root account for the API. |
| `JWT_SECRET` | Required; at least 32 bytes | Signs and verifies bearer tokens. Replace the example value with a cryptographically random secret. |
| `JWT_EXPIRES_IN` | `1h` | JWT lifetime. |
| `CORS_ORIGINS` | Empty | Comma-separated exact browser origins, including scheme and optional port; no paths or trailing slash. |
| `TRUSTED_PROXY_IPS` | Empty | Comma-separated exact IPv4/IPv6 addresses of trusted proxies directly in front of Node. |
| `GEMINI_API_KEY` | Optional | Enables Gemini-backed AI features. AI calls requiring Gemini fail if it is not configured. |
| `GEMINI_MODEL` | `gemini-3.5-flash-lite` | Gemini model name. |
| `GEMINI_TIMEOUT_MS` | `15000` | Gemini request timeout in milliseconds. |
| `LOAN_PERIOD_DAYS` | `14` | Default loan period. |
| `MAX_LOAN_RENEWALS` | `2` | Maximum renewals per loan. |
| `HTTP_TIMEOUT_MS` | `10000` | Timeout for external HTTP integrations. |
| `MPESA_BASE_URL`, `MPESA_CONSUMER_KEY`, `MPESA_CONSUMER_SECRET`, `MPESA_SHORTCODE`, `MPESA_PASSKEY` | Optional | Safaricom Daraja payment configuration. Payment endpoints require the applicable integration settings. |
| `MPESA_CALLBACK_TOKEN` | Optional; if set, 32–128 letters, digits, `_`, or `-` | Secret used to protect the callback URL. |
| `PUBLIC_BASE_URL` | Optional | Public HTTPS base URL reachable by Safaricom for callbacks. |

M-Pesa settings are optional for running the core API. Missing integration settings are reported as startup warnings. See [Database setup](database/README.md) for database creation, schema loading, and migration details.

## Run and test

```bash
npm start
npm run dev
npm test
npm run seed:demo2
```

`npm run seed:demo2` is only for local development; see [Demo data](#demo-data-local-development-only). The readiness endpoint reports whether the required database tables are available.

## API conventions

- Base URL for local development: `http://localhost:3000`.
- API routes use the `/v1` prefix and accept/return JSON unless an endpoint documents a provider-specific format.
- JSON property names use `snake_case`; URL parameter names are shown exactly as used by the routes.
- Send `Content-Type: application/json` with JSON request bodies.
- Protected routes require `Authorization: Bearer <JWT>`.
- Success responses use this envelope:

  ```json
  {
    "success": true,
    "message": "Books retrieved successfully",
    "data": []
  }
  ```

  Paginated responses also include a `meta` object, typically with `page`, `limit`, `total`, and `total_pages`.
- Errors use a consistent envelope. Validation failures may include field-level details:

  ```json
  {
    "success": false,
    "message": "Validation failed",
    "code": "VALIDATION_FAILED",
    "errors": [
      { "field": "email", "message": "must be a valid email" }
    ]
  }
  ```

Common status codes are `400` (bad request), `401` (missing/invalid authentication), `403` (not permitted), `404` (not found), `409` (conflict), `422` (validation/business rule failure), `429` (rate limited), and `500`/`503` (server or readiness failure).

## Endpoints

`Public` means no bearer token is required. `Member` means any active authenticated member. `Staff` means an active token with the `staff` role. Ownership is checked for member-specific records.

### Health and authentication

| Method | Path | Access | Purpose |
|---|---|---|---|
| `GET` | `/health` | Public | Liveness check; does not require the database. |
| `GET` | `/health/ready` | Public | Read-only readiness check for the database connection and required core tables; returns `503` if unavailable. |
| `POST` | `/v1/auth/login` | Public | Log in with `email` and `password`; returns a bearer token. |

### Members

| Method | Path | Access | Purpose |
|---|---|---|---|
| `POST` | `/v1/members` | Public | Register with `reg_no`, `full_name`, and `email`; `phone`, `member_type`, and `password` are optional. A password is required for login. Roles cannot be assigned through registration. |
| `GET` | `/v1/members?page=1&limit=10` | Staff | List members. |
| `GET` | `/v1/members/:member_id` | Member (self) or Staff | Retrieve a member profile. |
| `PATCH` | `/v1/members/:member_id` | Member (self) or Staff | Update `full_name`, `email`, and/or `phone`. |
| `POST` | `/v1/members/:member_id/deactivate` | Staff | Deactivate a member and cancel their active reservations. |

`member_type` describes the profile and is separate from the authorization role. New accounts receive the default `student` authorization role; staff role assignment requires a trusted administrative database operation.

### Books

| Method | Path | Access | Purpose |
|---|---|---|---|
| `GET` | `/v1/books?q=keyword&category_id=1&page=1&limit=20&sort=...` | Member | Search/list books. `q`, `category_id`, `page`, `limit`, and `sort` are supported; `limit` is at most 100. |
| `GET` | `/v1/books/:bookId` | Member | Retrieve a book. |
| `POST` | `/v1/books` | Staff | Create a book. `title` is required; supported fields include `isbn`, `description`, `publisher`, `published_year`, `category_id`, `author_ids`, and `total_copies`. |
| `PUT` | `/v1/books/:bookId` | Staff | Replace book details using the book input fields. |
| `PATCH` | `/v1/books/:bookId` | Staff | Partially update one or more book fields. |
| `DELETE` | `/v1/books/:bookId` | Staff | Delete a book if business and database constraints allow it. |

### Loans

| Method | Path | Access | Purpose |
|---|---|---|---|
| `GET` | `/v1/loans?status=active&page=1&limit=20` | Member or Staff | List loans; members are restricted to their own loans. Supports `member_id` (staff), `status` (`active`, `overdue`, or `returned`), `page`, and `limit`. |
| `POST` | `/v1/loans` | Member or Staff | Create a loan. Body requires `book_id`; staff must also provide `member_id`, while a member's identity comes from the token. |
| `GET` | `/v1/loans/:loanId` | Member (own) or Staff | Retrieve a loan. |
| `POST` | `/v1/loans/:loanId/return` | Member (own) or Staff | Return a loan. |
| `POST` | `/v1/loans/:loanId/renew` | Member (own) or Staff | Renew a loan, subject to the configured renewal limit. |

### Reservations

| Method | Path | Access | Purpose |
|---|---|---|---|
| `GET` | `/v1/reservations?status=waiting&page=1&limit=10` | Member or Staff | List reservations; members see their own, while staff can see all. Status values: `waiting`, `ready`, `fulfilled`, `cancelled`, `expired`. |
| `POST` | `/v1/reservations` | Member or Staff | Reserve a book with `{ "book_id": 1 }`. The reservation is made for the authenticated account. |
| `GET` | `/v1/reservations/:reservation_id` | Owner or Staff | Retrieve a reservation. |
| `DELETE` | `/v1/reservations/:reservation_id` | Owner or Staff | Cancel a reservation while it is still `waiting`. |

Members must be active and have no unpaid fines to reserve. A reservation is rejected if the book has an available copy or the member already has an active reservation for it. Ready holds expire after 48 hours; the server periodically expires holds and advances the queue.

### Fines

| Method | Path | Access | Purpose |
|---|---|---|---|
| `GET` | `/v1/fines?status=unpaid&reason=overdue&page=1&limit=20` | Member or Staff | List fines; members are scoped to their own records. Supports `member_id` (staff), `status` (`unpaid` or `paid`), and `reason` (`overdue` or `damage`). |
| `GET` | `/v1/fines/balance` | Member or Staff | Retrieve the current member's fine balance. |
| `GET` | `/v1/fines/:fineId` | Owner or Staff | Retrieve a fine. |

### AI features

All AI endpoints require a bearer token. `forecast/demand` and `categorize` are staff-only. A member can request recommendations only for their own member ID; staff can request recommendations for any member.

| Method | Path | Access | Purpose |
|---|---|---|---|
| `GET` | `/v1/ai/recommendations/:member_id?limit=10` | Member (self) or Staff | Get personalized book recommendations. |
| `GET` | `/v1/ai/search?query=...&category_id=1&page=1&limit=10` | Member | Search books using the AI-assisted search feature. |
| `GET` | `/v1/ai/forecast/demand?category_id=1&forecast_days=30` | Staff | Forecast demand for 7–90 days. |
| `POST` | `/v1/ai/categorize` | Staff | Suggest a category from `title` and `description`; optional fields are `isbn` and `author`. |
| `POST` | `/v1/ai/chat` | Member | Send `message`; optional `conversation_id` must be a UUID v4 or `null`. |

### External integrations and payments

| Method | Path | Access | Purpose |
|---|---|---|---|
| `GET` | `/v1/integrations/external/students/verify?reg_no=...` | Public; rate limited | Verify student enrollment. |
| `GET` | `/v1/integrations/external/isbn/:isbn` | Staff | Look up book details by ISBN. |
| `POST` | `/v1/integrations/payments/mpesa/initiate` | Member or Staff | Initiate payment for a `fine_id`; body also accepts `phone`. Optional `Idempotency-Key` header is supported. |
| `POST` | `/v1/integrations/payments/mpesa/callback/:callbackToken` | Provider callback token | Receive the Safaricom callback. No bearer token is used; the callback token must match the configured secret. |
| `GET` | `/v1/integrations/payments/mpesa/status/:checkout_request_id?refresh=false` | Member or Staff | Retrieve payment status; set `refresh=true` to request a provider refresh where supported. |

The student verification endpoint allows up to 20 requests per minute per IP. M-Pesa endpoints need the applicable credentials and callback configuration; configure a public HTTPS `PUBLIC_BASE_URL` for callbacks.

## API examples

Check that the server is running:

```bash
curl -i http://localhost:3000/health
curl -i http://localhost:3000/health/ready
```

Register a member. Do not send a `role` or `account_role`; those cannot be assigned through this endpoint.

```bash
curl -i -X POST http://localhost:3000/v1/members \
  -H 'Content-Type: application/json' \
  -d '{
    "reg_no": "ST-2026-001",
    "full_name": "Amina Njeri",
    "email": "amina@example.com",
    "phone": "+254712345678",
    "member_type": "student",
    "password": "choose-a-local-password"
  }'
```

Log in and copy the returned `data.token` for subsequent protected requests:

```bash
curl -i -X POST http://localhost:3000/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"amina@example.com","password":"choose-a-local-password"}'
```

List books and place a reservation using that token:

```bash
curl -i 'http://localhost:3000/v1/books?page=1&limit=20' \
  -H 'Authorization: Bearer <JWT>'

curl -i -X POST http://localhost:3000/v1/reservations \
  -H 'Authorization: Bearer <JWT>' \
  -H 'Content-Type: application/json' \
  -d '{"book_id":1}'
```

Staff-only operations require a staff account and a token issued for that account.

## Authentication, security, and operations

- Passwords are stored as bcrypt hashes. Login returns a signed JWT; protected requests verify the token and re-check that the account is active and its role has not changed.
- Logout is stateless: there is no logout endpoint or server-side token blacklist. The client should discard its token. Tokens expire according to `JWT_EXPIRES_IN`.
- Login attempts are limited in memory to 10 attempts per IP per 15-minute window. Student verification is limited to 20 requests per IP per minute. Limits are per process and are not shared across multiple API instances.
- Express proxy trust is disabled by default. Only configure exact trusted proxy IPs in `TRUSTED_PROXY_IPS` when the proxy directly in front of Node sanitizes `X-Forwarded-For`.
- CORS allows configured exact origins. In development, localhost origins on local ports are allowed; in production, an empty `CORS_ORIGINS` allows no browser origins. Requests without an `Origin` header are supported.
- `GET /health/ready` checks for the required core schema tables. It does not create tables or run migrations. Payment tables are optional for readiness.
- The reservation expiry sweep runs once per minute in the API process. On multi-instance deployments each instance starts its own sweep; use a single scheduler/worker or distributed coordination before scaling this process horizontally.

## Demo data (local development only)

From this backend directory, run:

```bash
npm run seed:demo2
```

The script independently adds DEMO2-prefixed catalogue, member, loan, reservation, and fine records. It never deletes records and is safe to rerun. It skips existing conflicting records, and resets the password only for an exact active DEMO2 member identity managed by this script. It refuses any environment other than development and any database other than `library_management`. It creates no notification rows because an external worker could consume pending records, and creates no M-Pesa payment records.

All 8 demo students and 3 demo staff accounts use the password `12345678`. These shared credentials are for local testing and presentation only; never run or use them in production.

| Role | Registration number | Login email |
|---|---|---|
| student | `DEMO2-ST-001` | `amina.wambui@example.com` |
| student | `DEMO2-ST-002` | `brian.ouma@example.com` |
| student | `DEMO2-ST-003` | `caroline.kiptoo@example.com` |
| student | `DEMO2-ST-004` | `dennis.kamau@example.com` |
| student | `DEMO2-ST-005` | `esther.odhiambo@example.com` |
| student | `DEMO2-ST-006` | `felix.ruto@example.com` |
| student | `DEMO2-ST-007` | `grace.njoroge@example.com` |
| student | `DEMO2-ST-008` | `hassan.mohamed@example.com` |
| staff | `DEMO2-SF-001` | `irene.mokaya@example.com` |
| staff | `DEMO2-SF-002` | `james.cheruiyot@example.com` |
| staff | `DEMO2-SF-003` | `lucy.nyaboke@example.com` |

The seed verifies that `member_credentials.account_role` supports `student` and `staff`. If an older database has retired role values, it stops without writing data; it does not apply migrations.
