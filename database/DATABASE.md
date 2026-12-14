# Database Handoff: Kisii University Library API

- **Database:** MySQL 8.0, schema name `kisii_library`
- **Owner:** Group 5 (database team)
- **Contract:** `library-openapi-spec.yaml` (canonical API contract)
- **Credits:** schema, seed data and ER diagram by Shirleen Mkonzo. Integrity rules, borrow and return procedures, indexes and this handoff by Elimina Asiya.

This document is the database handoff for the backend and frontend groups.

![ER diagram](ERD.png)

## 1. Files in the `database` folder

| File | What it does |
|---|---|
| `schema.sql` | Creates all tables. Safe to re-run: it drops and recreates them. |
| `seed.sql` | Synthetic test data (4 members, 4 books, loans, fines, payments, a reservation, notifications, forecasts). |
| `migrations/001_integrity_and_performance.sql` | Adds the one-active-reservation rule, a 200-character notification subject, search indexes, and the `borrow_book` and `return_book` procedures. No column is renamed or removed. |
| `ERD.png`, `ER DIAGRAM.pdf` | Schema diagram. |
| `DATABASE.md` | This document. |

## 2. Setup

1. Install MySQL Server 8.0.
2. Create the schema and load the files, in this order:

```bash
mysql -u <DB_USER> -p -e "CREATE DATABASE kisii_library CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
mysql -u <DB_USER> -p kisii_library < database/schema.sql
mysql -u <DB_USER> -p kisii_library < database/seed.sql
mysql -u <DB_USER> -p kisii_library < database/migrations/001_integrity_and_performance.sql
```

3. Check that it worked: `SELECT COUNT(*) FROM members;` should return 4.

## 3. Configuration names (no secret values in Git)

The backend reads these from environment variables or from a `.env` file that is listed in `.gitignore`. Only `.env.example`, with empty values, is committed.

| Name | Meaning |
|---|---|
| `DB_HOST` | Database server address (`localhost` for development) |
| `DB_PORT` | Database port (3306 by default) |
| `DB_NAME` | `kisii_library` |
| `DB_USER` | Database user for the API (not root) |
| `DB_PASSWORD` | Password for that user (never committed) |

## 4. Tables

| Table | Purpose | Key columns |
|---|---|---|
| `members` | Students, staff and librarians | member_id, reg_no, full_name, email, phone, member_type, password_hash, role, is_active |
| `authors` | Authors | author_id, name, bio |
| `categories` | Book categories | category_id, name, description |
| `books` | Catalogue records | book_id, isbn (optional), title, description, publisher, published_year, category_id, total_copies, available_copies |
| `book_authors` | Links books to authors | book_id, author_id |
| `loans` | Borrowing records | loan_id, book_id, member_id, borrowed_at, due_date, returned_at, renewal_count, status |
| `reservations` | Holds on books | reservation_id, book_id, member_id, reserved_at, expires_at, status, active_key |
| `fines` | Money owed by members | fine_id, loan_id, member_id, amount, reason, status, issued_at, paid_at, mpesa_receipt |
| `payments` | M-Pesa payment attempts for a fine | payment_id, fine_id, phone, amount, payment_method, checkout_request_id, mpesa_receipt, status, paid_at |
| `notifications` | Email and SMS messages | notification_id, member_id, channel, subject, message, status, sent_at |
| `book_predictions` | Demand forecasts | forecast_id, book_id, forecast_period, estimated_loans, confidence |

## 5. Integrity rules

1. These values are unique: book ISBN, category name, member email, member registration number, payment `checkout_request_id` and fine `mpesa_receipt`.
2. A loan can carry only one fine per reason (`uq_fine_loan_reason`).
3. A member can have only one active (waiting or ready) reservation per book. `reservations.active_key` is unique. A cancelled or fulfilled reservation does not block a new one.
4. Stock is checked in the database: `available_copies` can never be below 0 or above `total_copies`.
5. Loans, reservations, fines, payments and forecasts link to real records through foreign keys.
6. Allowed values:
   - `loans.status`: active, returned, overdue
   - `reservations.status`: waiting, ready, fulfilled, cancelled
   - `fines.status`: unpaid, paid; `fines.reason`: overdue, damage
   - `payments.status`: pending, successful, failed
   - `notifications.status`: pending, sent, failed; `channel`: email, sms
   - `members.role`: member, librarian; `member_type`: student, staff

### Borrowing a copy: `CALL borrow_book(book_id, member_id)`

It runs as one transaction, so if any step fails nothing is saved. It locks the member and the book row, so two people cannot take the last copy at the same time. It checks that the member exists and is active, that the book exists, that the member has no unpaid fines and is under the borrowing limit (5 open loans, a constant inside the procedure), and that a copy is available. It then creates the loan (due in 14 days) and lowers `available_copies` by 1. On success it returns `loan_id`.

### Returning a copy: `CALL return_book(loan_id)`

One transaction: it closes the loan (`returned_at` set, status `returned`) and raises `available_copies` by 1. On success it returns `loan_id`.

On failure both procedures raise an error whose message is one of these codes:

| Error message | Suggested HTTP status |
|---|---|
| `MEMBER_NOT_FOUND`, `BOOK_NOT_FOUND`, `LOAN_NOT_FOUND` | 404 |
| `MEMBER_NOT_ACTIVE` | 403 |
| `UNPAID_FINES`, `BORROWING_LIMIT_REACHED`, `NO_COPIES_AVAILABLE`, `ALREADY_RETURNED` | 409 |

A duplicate active reservation raises MySQL error 1062 (duplicate entry on `uq_reservations_active`). The backend should return 409.

## 6. Alignment with the OpenAPI contract

Field names and allowed values follow the contract, so the backend needs almost no mapping (for example `renewal_count` is `renewalCount`, `mpesa_receipt` is `mpesaReceipt`, `is_active` is `isActive`).

| Area | Database | Contract | Needed |
|---|---|---|---|
| Loan due date | `due_date` is a datetime | `dueDate` is a date | Backend returns the date part |
| Borrowing limit | 5 open loans, set in `borrow_book` | not stated | Agree the number with the backend team |
| Book copies | `total_copies` and `available_copies` counters | `totalCopies`, `availableCopies` | Backend calls `borrow_book` and `return_book` so the counters stay correct |
| Notification subject | up to 200 characters | up to 200 characters | None |

No database change will alter what the API returns without telling the backend group first.

## 7. Backup, restore and health

Back up (includes the stored procedures):

```bash
mysqldump -u <DB_USER> -p --routines --triggers kisii_library > backup_YYYY-MM-DD.sql
```

Restore into an empty schema:

```bash
mysql -u <DB_USER> -p kisii_library < backup_YYYY-MM-DD.sql
```

**Restore check:** after restoring, run `SELECT COUNT(*) FROM members;` (expect 4), then `CALL borrow_book(1, 3);` (it should return a loan id) and `CALL return_book(<that loan id>);` to undo it.

**Health check:** for the API's `/health` operation, run `SELECT 1;`. The database field is "connected" when it succeeds.

**Logging:** never log `password_hash`, tokens or full member records. Log ids and error codes only.

## 8. Test data

All data is synthetic: made-up names, `@library.test` emails, and the registration number format from the contract. The seed uses one shared test password hash. The backend must hash real passwords with a slow hash such as bcrypt or argon2.

| Case | Example |
|---|---|
| Normal | Things Fall Apart: 3 copies, all available |
| Conflict | Introduction to Algorithms: 0 copies available, 2 open loans and a waiting reservation |
| Overdue | Loan 2 is overdue, with an unpaid fine and a pending payment |
| Paid fine | Loan 1 was returned, with a paid fine and a successful payment |
| Empty | Member 4 (librarian) has no loans |
| Notifications | Three sent and one pending |
| Forecasts | Two months of demand forecasts for each book |
