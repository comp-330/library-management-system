# Kisii University Library Management System — Backend API

A REST API backend for a university library: catalogue search, member registration, borrowing, renewing and returning books, reservations, fines with M-Pesa payment, notifications, and advisory AI features. Built contract-first against `library-openapi-spec.yaml` (OpenAPI 3.0.3, 32 paths, 44 operations).

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 3.5.7 |
| Security | Spring Security 6 (JWT, stateless, BCrypt) |
| ORM | Hibernate / Spring Data JPA |
| Database | PostgreSQL 16 |
| Migrations | Flyway |
| Boilerplate reduction | Lombok |
| Containerisation | Docker (database; optional API image) |
| Build Tool | Maven |
| Server | Apache Tomcat (embedded) |
| Frontend | Next.js — separate repository |

## Architecture

```
HTTP Request
    ↓
Controller   → Accepts/returns DTOs only. Enforces role and ownership via @PreAuthorize.
    ↓
Service      → All business rules and transactions (interface + impl per module).
    ↓
Repository   → Spring Data JPA.
    ↓
Entity       → JPA-mapped tables.
```

Mappers convert between DTOs and entities. Entities never cross the HTTP boundary. Entity relationships are plain `Long` foreign keys, not JPA associations. Every external system (student registry, ISBN lookup, M-Pesa, email, SMS) sits behind an interface with a synthetic stub, selected by `library.adapters.*`.

## Project Structure

```
src/main/java/ke/ac/kisii/library/
├── controller/     REST endpoints, one per module
├── service/        XxxService interface + impl/XxxServiceImpl, per module
├── repository/     Spring Data JPA interfaces
├── entity/         JPA entities
├── mapper/         Entity ↔ DTO conversion
├── dto/            request/ and response/ records
├── enums/          Lowercase wire values (member, active, unpaid ...)
├── security/       JwtService, JwtAuthFilter, SecurityConfig, AccessGuard
├── exception/      GlobalExceptionHandler + ErrorCode
├── adapter/        Registry, ISBN, M-Pesa, mail, SMS (interface + stub)
├── event/          Fine, reservation and notification events
├── config/         CORS, async/scheduling, library settings
├── seed/           Synthetic dev data (dev profile only)
└── LibraryApplication.java
src/main/resources/
├── application.yml
└── db/migration/   Flyway SQL — single source of truth for the schema
```

## Conventions (from the contract)

- **Base URL:** `http://localhost:3000/v1`
- **Auth:** `Authorization: Bearer <token>` from `POST /auth/login`. Public routes are marked below.
- **Paging:** `?page=1&limit=20` (page from 1, limit 1–100) → `{ "data": [...], "meta": { "page", "limit", "total" } }`
- **Errors:** `{ "code": "NOT_FOUND", "message": "Book 99 was not found" }` with only the status codes documented per operation.
- **Values:** lowercase enums (`overdue`), ISO date-times (UTC), `dueDate` as `YYYY-MM-DD`, money as decimals, nullable fields present as `null`.

## API Endpoints

44 operations. The service method name equals the contract `operationId`.

### System and Auth `/health`, `/auth`
| Method | Endpoint | Description | Access |
|---|---|---|---|
| GET | `/health` | API and database status | Public |
| POST | `/auth/login` | Log in, returns a JWT | Public |

### Books `/books`
| Method | Endpoint | Description | Access |
|---|---|---|---|
| GET | `/books` | List/search (`q`, `categoryId`, `sort`, paging) | Logged in |
| POST | `/books` | Create a book | Librarian |
| GET | `/books/{bookId}` | Get a book | Logged in |
| PUT | `/books/{bookId}` | Replace a book | Librarian |
| PATCH | `/books/{bookId}` | Update fields | Librarian |
| DELETE | `/books/{bookId}` | Delete (409 if on loan or reserved) | Librarian |

### Members `/members`
| Method | Endpoint | Description | Access |
|---|---|---|---|
| GET | `/members` | List members | Librarian |
| POST | `/members` | Register a member | Public |
| GET | `/members/{memberId}` | Get a member | Self or librarian |
| PATCH | `/members/{memberId}` | Update a member | Self or librarian |
| POST | `/members/{memberId}/deactivate` | Deactivate a member | Librarian |

### Loans `/loans`
| Method | Endpoint | Description | Access |
|---|---|---|---|
| GET | `/loans` | List loans (`memberId`, `status`) | Logged in (members see own) |
| POST | `/loans` | Borrow a book | Logged in |
| GET | `/loans/{loanId}` | Get a loan | Owner or librarian |
| POST | `/loans/{loanId}/return` | Return a book (late return creates a fine) | Owner or librarian |
| POST | `/loans/{loanId}/renew` | Extend the due date | Owner or librarian |

### Reservations `/reservations`
| Method | Endpoint | Description | Access |
|---|---|---|---|
| GET | `/reservations` | List reservations | Logged in (members see own) |
| POST | `/reservations` | Reserve a book | Logged in |
| GET | `/reservations/{reservationId}` | Get a reservation | Owner or librarian |
| DELETE | `/reservations/{reservationId}` | Cancel a reservation | Owner or librarian |

### Fines `/fines`, `/payments`
| Method | Endpoint | Description | Access |
|---|---|---|---|
| GET | `/fines` | List fines (`status`) | Logged in (members see own) |
| GET | `/fines/{fineId}` | Get a fine | Owner or librarian |
| POST | `/fines/calculate` | Calculate the fine for a loan (read-only) | Owner or librarian |
| POST | `/fines/{fineId}/pay` | Mark a fine paid (optional `mpesaReceipt`) | Owner or librarian |
| POST | `/payments/mpesa/initiate` | Start an M-Pesa payment for a fine (202) | Owner or librarian |

### Categories and Authors `/categories`, `/authors`
| Method | Endpoint | Description | Access |
|---|---|---|---|
| GET | `/categories` | List categories | Public |
| POST | `/categories` | Create a category | Librarian |
| GET | `/categories/{categoryId}` | Get a category | Public |
| GET | `/authors` | List authors (paged) | Public |
| POST | `/authors` | Create an author | Librarian |
| GET | `/authors/{authorId}` | Get an author | Public |

### Notifications `/notifications`
| Method | Endpoint | Description | Access |
|---|---|---|---|
| GET | `/notifications` | List notifications | Logged in (members see own) |
| POST | `/notifications` | Send a notification | Librarian |
| POST | `/notifications/email` | Queue an email (202) | Librarian |
| POST | `/notifications/sms` | Queue an SMS (202) | Librarian |

### External `/external`
| Method | Endpoint | Description | Access |
|---|---|---|---|
| GET | `/external/isbn/{isbn}` | Look up book details by ISBN | Logged in |
| GET | `/external/students/verify?regNo=` | Check enrolment with the student registry | Public |

### AI `/ai`
| Method | Endpoint | Description | Access |
|---|---|---|---|
| GET | `/ai/recommendations/{memberId}` | Book recommendations from borrowing history | Self or librarian |
| GET | `/ai/search?q=` | Natural-language book search | Logged in |
| GET | `/ai/forecast/demand` | Demand forecast (`categoryId`, `horizonDays`) | Librarian |
| POST | `/ai/categorize` | Suggest categories for a book | Librarian |
| POST | `/ai/chat` | Library support assistant | Logged in |

AI results are advisory. They never change inventory, apply a category, or touch accounts or payments.

## Business Rules

| Setting (`library.*`) | Default |
|---|---|
| Loan period | 14 days |
| Renewal | +7 days, at most 2 times |
| Concurrent loans per member | 5 |
| Fine | 10.00 per day late, created when a late book is returned |
| Reservation hold | 48 hours after a copy becomes ready |
| Time zone for "today" and due dates | Africa/Nairobi |

- **Borrow** is refused (409) if the member is deactivated, has an unpaid fine, is at the loan limit, already has the book, or no copy is free. Copies held for other members' ready reservations do not count as free.
- **Return** closes the loan, returns the copy, issues a fine if late, and hands the copy to the first member waiting.
- **Renew** is refused (409) if the loan is returned, the limit is reached, or another member has reserved the book.
- `overdue` is computed when a loan is read: an unreturned loan is overdue from the day after its due date.

## Database

**Engine:** PostgreSQL 16, running in Docker
**Schema management:** Flyway migrations only (`ddl-auto: validate`). Every change is a new versioned file in `db/migration/`; never edit one that has been applied.

```
Category ──→ Book ←──→ Author   (via book_authors)
Member ──┬─→ Loan ──→ Fine
         ├─→ Reservation
         └─→ Notification
Book ──┬─→ Loan
       └─→ Reservation
```

Constraints that protect the rules even under concurrent requests: unique registration number, email, ISBN and category name (case-insensitive); one active loan per member and book; one open reservation per member and book; one overdue fine per loan. Borrowing, returning and paying lock the affected row inside a transaction.

## Getting Started

### Prerequisites
- Java 21
- Maven
- Docker Desktop

### 1. Clone the repository
```bash
git clone <repository-url>
cd library
```

### 2. Configure the environment
```bash
copy .env.example .env     # Linux/Mac: cp .env.example .env
```
Fill in `.env`. It is git-ignored; never commit it.

| Name | Purpose |
|---|---|
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | Database container |
| `DB_HOST_PORT` | Host port for the database (default 5432; change it if taken) |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | How the app connects, e.g. `jdbc:postgresql://localhost:5432/library` |
| `JWT_SECRET` | Token signing secret, 32+ characters (the app refuses to start without it) |
| `JWT_EXPIRY_MINUTES` | Token life, default 60 |
| `CORS_ALLOWED_ORIGINS` | Frontend origin, default `http://localhost:3001` |
| `SPRING_PROFILES_ACTIVE` | Use `dev` to load synthetic seed data |
| `SEED_LIBRARIAN_PASSWORD`, `SEED_MEMBER_PASSWORD` | Passwords for the seeded dev accounts |

### 3. Start PostgreSQL
```bash
docker compose up -d
```

### 4. Run the application
Set the variables above in your IntelliJ run configuration (IntelliJ does not read `.env`), then run `LibraryApplication`. Or:
```bash
mvn spring-boot:run
```
Flyway creates the schema on first start. Check `http://localhost:3000/v1/health`.

### Optional
```bash
docker compose --profile migrate run --rm migrate   # create tables without starting the API
docker compose --profile tools up -d                # database web UI (Adminer)
docker compose --profile app up --build             # run the API in a container
```

### Dev accounts (dev profile only, all synthetic)
`librarian@example.com`, `student1@example.com`, `student2@example.com`, `student3@example.com`, `staff1@example.com`. Passwords come from the two `SEED_*` variables.

## Security Model

- JWT, stateless. The token carries the member id and role (`member` or `librarian`).
- A deactivated member's token stops working immediately, not at expiry.
- Role rules via `@PreAuthorize`; ownership via `AccessGuard` and the service layer. A member can only act as themselves; a librarian may act for any member.
- Passwords are stored as BCrypt hashes. Tokens, passwords and message text are never logged.
- No secrets in the repository: every credential comes from the environment.
- All data in development is synthetic.

## Known Deviations and Decisions

- Registration requires a password of at least 8 characters, although the contract marks it optional, because a member without one could never log in.
- Where the contract documents no 403 for an operation, a non-owner gets 404.
- Added error code `MEMBER_INACTIVE` (409) for borrowing or reserving as a deactivated member.
- The student registry, ISBN service, M-Pesa, email and SMS are stubs until real providers are configured.

## Frontend

Consumed by the Library web frontend (Next.js, separate repository). Run it on a different port than the API, for example `next dev -p 3001`.

## Team

Kisii University — API course project. *(Add member names.)*