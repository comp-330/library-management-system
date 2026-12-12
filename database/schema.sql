-- Kisii University Library Management System
-- PostgreSQL schema derived from library-openapi-spec.yaml

BEGIN;

CREATE TABLE categories (hg
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL UNIQUE,
    description TEXT
);

CREATE TABLE authors (
    id   BIGSERIAL PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    bio  TEXT
);

CREATE TABLE books (
    id               BIGSERIAL PRIMARY KEY,
    isbn             VARCHAR(20),
    title            VARCHAR(255) NOT NULL,
    description      TEXT,
    publisher        VARCHAR(150),
    published_year   INTEGER,
    category_id      BIGINT REFERENCES categories(id) ON DELETE SET NULL,
    total_copies     INTEGER NOT NULL DEFAULT 1 CHECK (total_copies >= 0),
    available_copies INTEGER NOT NULL DEFAULT 1 CHECK (available_copies >= 0),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT books_available_not_above_total
        CHECK (available_copies <= total_copies),
    CONSTRAINT books_published_year_valid
        CHECK (published_year IS NULL OR published_year BETWEEN 1000 AND 9999)
);

CREATE UNIQUE INDEX uq_books_isbn ON books(isbn) WHERE isbn IS NOT NULL;
CREATE INDEX idx_books_category ON books(category_id);
CREATE INDEX idx_books_title ON books USING btree (lower(title));
CREATE INDEX idx_books_isbn ON books(isbn);

CREATE TABLE book_authors (
    book_id   BIGINT NOT NULL REFERENCES books(id) ON DELETE CASCADE,
    author_id BIGINT NOT NULL REFERENCES authors(id) ON DELETE CASCADE,
    PRIMARY KEY (book_id, author_id)
);

CREATE TABLE members (
    id            BIGSERIAL PRIMARY KEY,
    reg_no        VARCHAR(30) NOT NULL UNIQUE,
    full_name     VARCHAR(150) NOT NULL,
    email         VARCHAR(255) NOT NULL UNIQUE,
    phone         VARCHAR(30),
    member_type   VARCHAR(20) NOT NULL DEFAULT 'student'
                  CHECK (member_type IN ('student', 'staff')),
    role          VARCHAR(20) NOT NULL DEFAULT 'member'
                  CHECK (role IN ('member', 'librarian')),
    password_hash TEXT,
    is_active     BOOLEAN NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_members_role ON members(role);
CREATE INDEX idx_members_active ON members(is_active);

CREATE TABLE loans (
    id            BIGSERIAL PRIMARY KEY,
    book_id       BIGINT NOT NULL REFERENCES books(id),
    member_id     BIGINT NOT NULL REFERENCES members(id),
    borrowed_at   TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    due_date      DATE NOT NULL,
    returned_at   TIMESTAMPTZ,
    renewal_count INTEGER NOT NULL DEFAULT 0 CHECK (renewal_count >= 0),
    status        VARCHAR(20) NOT NULL DEFAULT 'active'
                  CHECK (status IN ('active', 'returned', 'overdue')),
    CONSTRAINT loans_return_date_valid
        CHECK (returned_at IS NULL OR returned_at >= borrowed_at),
    CONSTRAINT loans_active_requires_no_return
        CHECK (status = 'returned' OR returned_at IS NULL),
    CONSTRAINT loans_returned_requires_return_date
        CHECK (status <> 'returned' OR returned_at IS NOT NULL)
);

CREATE INDEX idx_loans_member ON loans(member_id);
CREATE INDEX idx_loans_book ON loans(book_id);
CREATE INDEX idx_loans_status ON loans(status);
CREATE INDEX idx_loans_due_date ON loans(due_date);
CREATE UNIQUE INDEX uq_member_active_loan
    ON loans(book_id, member_id)
    WHERE status IN ('active', 'overdue');

CREATE TABLE reservations (
    id          BIGSERIAL PRIMARY KEY,
    book_id     BIGINT NOT NULL REFERENCES books(id),
    member_id   BIGINT NOT NULL REFERENCES members(id),
    reserved_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at  TIMESTAMPTZ,
    status      VARCHAR(20) NOT NULL DEFAULT 'waiting'
                CHECK (status IN ('waiting', 'ready', 'fulfilled', 'cancelled')),
    CONSTRAINT reservations_expiry_valid
        CHECK (expires_at IS NULL OR expires_at >= reserved_at)
);

CREATE INDEX idx_reservations_book_status
    ON reservations(book_id, status, reserved_at);
CREATE INDEX idx_reservations_member ON reservations(member_id);
CREATE UNIQUE INDEX uq_member_active_reservation
    ON reservations(book_id, member_id)
    WHERE status IN ('waiting', 'ready');

CREATE TABLE fines (
    id            BIGSERIAL PRIMARY KEY,
    loan_id       BIGINT NOT NULL REFERENCES loans(id),
    member_id     BIGINT NOT NULL REFERENCES members(id),
    amount        NUMERIC(12, 2) NOT NULL CHECK (amount >= 0),
    reason        VARCHAR(20) NOT NULL
                  CHECK (reason IN ('overdue', 'damage')),
    status        VARCHAR(20) NOT NULL DEFAULT 'unpaid'
                  CHECK (status IN ('unpaid', 'paid')),
    issued_at     TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    paid_at       TIMESTAMPTZ,
    mpesa_receipt VARCHAR(100),
    CONSTRAINT fines_paid_date_valid
        CHECK (status = 'paid' OR paid_at IS NULL),
    CONSTRAINT fines_paid_requires_payment_date
        CHECK (status = 'unpaid' OR paid_at IS NOT NULL)
);

CREATE INDEX idx_fines_member ON fines(member_id);
CREATE INDEX idx_fines_status ON fines(status);
CREATE UNIQUE INDEX uq_fines_loan_reason ON fines(loan_id, reason);

CREATE TABLE notifications (
    id         BIGSERIAL PRIMARY KEY,
    member_id  BIGINT NOT NULL REFERENCES members(id) ON DELETE CASCADE,
    channel    VARCHAR(20) NOT NULL CHECK (channel IN ('email', 'sms')),
    subject    VARCHAR(200),
    message    TEXT NOT NULL,
    status     VARCHAR(20) NOT NULL DEFAULT 'pending'
               CHECK (status IN ('pending', 'sent', 'failed')),
    sent_at    TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT notifications_sent_requires_sent_at
        CHECK (status = 'sent' OR sent_at IS NULL)
);

CREATE INDEX idx_notifications_member ON notifications(member_id);
CREATE INDEX idx_notifications_status ON notifications(status);

COMMIT;