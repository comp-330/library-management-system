BEGIN;

CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE TYPE member_type          AS ENUM ('student', 'staff');
CREATE TYPE member_role          AS ENUM ('member', 'librarian');
CREATE TYPE loan_status          AS ENUM ('active', 'returned', 'overdue');
CREATE TYPE fine_status          AS ENUM ('unpaid', 'paid');
CREATE TYPE fine_reason          AS ENUM ('overdue', 'damage');
CREATE TYPE reservation_status   AS ENUM ('waiting', 'ready', 'fulfilled', 'cancelled');
CREATE TYPE notification_channel AS ENUM ('email', 'sms');
CREATE TYPE notification_status  AS ENUM ('pending', 'sent', 'failed');

CREATE OR REPLACE FUNCTION set_updated_at() RETURNS trigger AS $$
BEGIN
  NEW.updated_at := now();
  RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TABLE categories (
  id          integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  name        varchar(100) NOT NULL,
  description text,
  created_at  timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_categories_name ON categories (lower(name));

CREATE TABLE authors (
  id         integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  name       varchar(150) NOT NULL,
  bio        text,
  created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_authors_name ON authors (lower(name));

CREATE TABLE books (
  id             integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  isbn           varchar(20),
  title          varchar(255) NOT NULL,
  description    text,
  publisher      varchar(150),
  published_year integer,
  category_id    integer REFERENCES categories(id) ON DELETE SET NULL,
  total_copies   integer NOT NULL DEFAULT 1 CHECK (total_copies >= 0),
  created_at     timestamptz NOT NULL DEFAULT now(),
  updated_at     timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_books_isbn ON books (isbn) WHERE isbn IS NOT NULL;
CREATE INDEX idx_books_category ON books (category_id);
CREATE INDEX idx_books_title    ON books (lower(title));
CREATE TRIGGER trg_books_updated BEFORE UPDATE ON books
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE book_authors (
  book_id   integer NOT NULL REFERENCES books(id)   ON DELETE CASCADE,
  author_id integer NOT NULL REFERENCES authors(id) ON DELETE RESTRICT,
  PRIMARY KEY (book_id, author_id)
);
CREATE INDEX idx_book_authors_author ON book_authors (author_id);

CREATE TABLE members (
  id            integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  reg_no        varchar(30)  NOT NULL,
  full_name     varchar(150) NOT NULL,
  email         varchar(255) NOT NULL,
  phone         varchar(20),
  member_type   member_type  NOT NULL DEFAULT 'student',
  role          member_role  NOT NULL DEFAULT 'member',
  password_hash text,
  is_active     boolean      NOT NULL DEFAULT true,
  created_at    timestamptz  NOT NULL DEFAULT now(),
  updated_at    timestamptz  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_members_reg_no ON members (upper(reg_no));
CREATE UNIQUE INDEX uq_members_email  ON members (lower(email));
CREATE TRIGGER trg_members_updated BEFORE UPDATE ON members
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE loans (
  id            integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  book_id       integer NOT NULL REFERENCES books(id)   ON DELETE RESTRICT,
  member_id     integer NOT NULL REFERENCES members(id) ON DELETE RESTRICT,
  borrowed_at   timestamptz NOT NULL DEFAULT now(),
  due_date      date        NOT NULL DEFAULT (CURRENT_DATE + 14),
  returned_at   timestamptz,
  renewal_count integer     NOT NULL DEFAULT 0 CHECK (renewal_count >= 0),
  status        loan_status NOT NULL DEFAULT 'active',
  CHECK ((status = 'returned') = (returned_at IS NOT NULL))
);
CREATE INDEX idx_loans_member ON loans (member_id, status);
CREATE INDEX idx_loans_book   ON loans (book_id, status);
CREATE INDEX idx_loans_due    ON loans (due_date) WHERE status <> 'returned';
CREATE UNIQUE INDEX uq_loans_open_member_book
  ON loans (member_id, book_id) WHERE status <> 'returned';

CREATE TABLE reservations (
  id          integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  book_id     integer NOT NULL REFERENCES books(id)   ON DELETE CASCADE,
  member_id   integer NOT NULL REFERENCES members(id) ON DELETE CASCADE,
  reserved_at timestamptz NOT NULL DEFAULT now(),
  expires_at  timestamptz,
  status      reservation_status NOT NULL DEFAULT 'waiting'
);
CREATE INDEX idx_reservations_book   ON reservations (book_id, status, reserved_at);
CREATE INDEX idx_reservations_member ON reservations (member_id);
CREATE UNIQUE INDEX uq_reservations_open
  ON reservations (member_id, book_id) WHERE status IN ('waiting', 'ready');

CREATE TABLE fines (
  id            integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  loan_id       integer NOT NULL REFERENCES loans(id)   ON DELETE RESTRICT,
  member_id     integer NOT NULL REFERENCES members(id) ON DELETE RESTRICT,
  amount        numeric(10,2) NOT NULL CHECK (amount >= 0),
  reason        fine_reason   NOT NULL DEFAULT 'overdue',
  status        fine_status   NOT NULL DEFAULT 'unpaid',
  issued_at     timestamptz   NOT NULL DEFAULT now(),
  paid_at       timestamptz,
  mpesa_receipt varchar(30),
  CHECK ((status = 'paid') = (paid_at IS NOT NULL))
);
CREATE INDEX idx_fines_member ON fines (member_id, status);
CREATE INDEX idx_fines_loan   ON fines (loan_id);
CREATE UNIQUE INDEX uq_fine_loan_reason ON fines (loan_id, reason);
CREATE UNIQUE INDEX uq_fines_mpesa_receipt ON fines (mpesa_receipt) WHERE mpesa_receipt IS NOT NULL;

CREATE TABLE mpesa_payments (
  id                  integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  fine_id             integer NOT NULL REFERENCES fines(id) ON DELETE CASCADE,
  phone               varchar(15) NOT NULL,
  amount              numeric(10,2) NOT NULL CHECK (amount >= 0),
  checkout_request_id varchar(100) NOT NULL UNIQUE,
  status              varchar(20) NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'successful', 'failed')),
  mpesa_receipt       varchar(30),
  paid_at             timestamptz,
  created_at          timestamptz NOT NULL DEFAULT now(),
  updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_mpesa_fine ON mpesa_payments (fine_id);
CREATE TRIGGER trg_mpesa_updated BEFORE UPDATE ON mpesa_payments
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE notifications (
  id        integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  member_id integer NOT NULL REFERENCES members(id) ON DELETE CASCADE,
  channel   notification_channel NOT NULL,
  subject   varchar(200),
  message   text NOT NULL,
  status    notification_status NOT NULL DEFAULT 'pending',
  sent_at   timestamptz,
  created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_notifications_member ON notifications (member_id, created_at DESC);
CREATE INDEX idx_notifications_pending ON notifications (status) WHERE status = 'pending';

CREATE VIEW books_api AS
SELECT
  b.id, b.isbn, b.title, b.description, b.publisher,
  b.published_year, b.category_id, b.total_copies,
  GREATEST(b.total_copies - COALESCE(l.out_count, 0), 0)::int AS available_copies,
  COALESCE(a.author_ids, '{}') AS author_ids
FROM books b
LEFT JOIN (
  SELECT book_id, COUNT(*) AS out_count
  FROM loans WHERE status IN ('active', 'overdue') GROUP BY book_id
) l ON l.book_id = b.id
LEFT JOIN (
  SELECT book_id, array_agg(author_id ORDER BY author_id) AS author_ids
  FROM book_authors GROUP BY book_id
) a ON a.book_id = b.id;

CREATE VIEW blocked_members AS
SELECT m.id AS member_id,
       CASE WHEN NOT m.is_active THEN 'deactivated' ELSE 'unpaid_fines' END AS reason
FROM members m
WHERE NOT m.is_active
   OR EXISTS (SELECT 1 FROM fines f WHERE f.member_id = m.id AND f.status = 'unpaid');

CREATE OR REPLACE FUNCTION calculate_fine(p_loan_id integer, p_rate numeric DEFAULT 10.00)
RETURNS TABLE (loan_id integer, days_overdue integer, amount numeric) AS $$
  SELECT l.id,
         GREATEST(COALESCE(l.returned_at::date, CURRENT_DATE) - l.due_date, 0),
         GREATEST(COALESCE(l.returned_at::date, CURRENT_DATE) - l.due_date, 0) * p_rate
  FROM loans l WHERE l.id = p_loan_id;
$$ LANGUAGE sql STABLE;

CREATE OR REPLACE FUNCTION mark_overdue_loans() RETURNS integer AS $$
DECLARE n integer;
BEGIN
  UPDATE loans SET status = 'overdue'
  WHERE status = 'active' AND due_date < CURRENT_DATE;
  GET DIAGNOSTICS n = ROW_COUNT;
  RETURN n;
END;
$$ LANGUAGE plpgsql;

CREATE OR REPLACE FUNCTION check_loan_allowed() RETURNS trigger AS $$
DECLARE avail integer;
BEGIN
  PERFORM 1 FROM books WHERE id = NEW.book_id FOR UPDATE;

  IF EXISTS (SELECT 1 FROM blocked_members WHERE member_id = NEW.member_id) THEN
    RAISE EXCEPTION 'MEMBER_BLOCKED: member % has unpaid fines or is deactivated', NEW.member_id
      USING ERRCODE = 'P0409';
  END IF;

  SELECT available_copies INTO avail FROM books_api WHERE id = NEW.book_id;
  IF avail IS NULL OR avail < 1 THEN
    RAISE EXCEPTION 'NO_COPIES: no copies of book % available', NEW.book_id
      USING ERRCODE = 'P0409';
  END IF;
  RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_loans_check BEFORE INSERT ON loans
  FOR EACH ROW EXECUTE FUNCTION check_loan_allowed();

INSERT INTO categories (name, description) VALUES
  ('Fiction', 'Novels and short stories'),
  ('Computer Science', 'Programming, databases, networks'),
  ('Mathematics', 'Pure and applied mathematics');

INSERT INTO authors (name, bio) VALUES
  ('Chinua Achebe', 'Nigerian novelist and critic'),
  ('Abraham Silberschatz', 'Computer scientist, database systems author'),
  ('Eric Matthes', 'Author of Python Crash Course');

INSERT INTO books (isbn, title, description, publisher, published_year, category_id, total_copies) VALUES
  ('9780000000001', 'Things Fall Apart', 'Classic African novel', 'Heinemann', 1958, 1, 3),
  ('9780000000002', 'Database System Concepts', 'Introduction to databases', 'McGraw-Hill', 2019, 2, 2),
  ('9780000000003', 'Python Crash Course', 'Learning Python for beginners', 'No Starch Press', 2019, 2, 2);

INSERT INTO book_authors (book_id, author_id) VALUES (1,1), (2,2), (3,3);

INSERT INTO members (reg_no, full_name, email, phone, member_type, role, password_hash) VALUES
  ('LIB/0001', 'Head Librarian', 'librarian@example.com', '0700000001', 'staff',   'librarian', crypt('password123', gen_salt('bf'))),
  ('CS/0001/2022', 'Test Student', 'student1@example.com', '0700000000', 'student', 'member',    crypt('password123', gen_salt('bf'))),
  ('CS/0002/2022', 'Second Student', 'student2@example.com', '0700000002', 'student', 'member',  crypt('password123', gen_salt('bf')));

COMMIT;
