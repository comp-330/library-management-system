CREATE DATABASE IF NOT EXISTS kisii_library
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE kisii_library;

-- M1
CREATE TABLE IF NOT EXISTS categories (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  name        VARCHAR(120)    NOT NULL,
  slug        VARCHAR(120)    NOT NULL,
  description VARCHAR(500)    NOT NULL DEFAULT '',
  created_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_categories_name (name),
  UNIQUE KEY uq_categories_slug (slug)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- M1
CREATE TABLE IF NOT EXISTS authors (
  id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  full_name  VARCHAR(180)    NOT NULL,
  bio        TEXT            NULL,
  created_at DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY idx_authors_full_name (full_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- M1
CREATE TABLE IF NOT EXISTS books (
  id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  isbn             VARCHAR(20)     NULL,
  title            VARCHAR(255)    NOT NULL,
  subtitle         VARCHAR(255)    NULL,
  category_id      BIGINT UNSIGNED NULL,
  published_year   SMALLINT        NULL,
  publisher        VARCHAR(180)    NULL,
  total_copies     INT UNSIGNED    NOT NULL DEFAULT 1,
  available_copies INT UNSIGNED    NOT NULL DEFAULT 1,
  shelf_location   VARCHAR(100)    NULL,
  summary          TEXT            NULL,
  created_at       DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at       DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_books_isbn (isbn),
  KEY idx_books_title (title),
  KEY idx_books_category_id (category_id),
  KEY idx_books_available (available_copies),
  CONSTRAINT fk_books_category
    FOREIGN KEY (category_id) REFERENCES categories (id)
    ON DELETE SET NULL ON UPDATE CASCADE,
  CONSTRAINT chk_books_copies
    CHECK (available_copies <= total_copies)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- M1
CREATE TABLE IF NOT EXISTS book_authors (
  book_id   BIGINT UNSIGNED NOT NULL,
  author_id BIGINT UNSIGNED NOT NULL,
  PRIMARY KEY (book_id, author_id),
  KEY idx_book_authors_author (author_id),
  CONSTRAINT fk_ba_book
    FOREIGN KEY (book_id) REFERENCES books (id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_ba_author
    FOREIGN KEY (author_id) REFERENCES authors (id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- M2
CREATE TABLE IF NOT EXISTS members (
  id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  member_code         VARCHAR(50)     NOT NULL,
  reg_or_staff_no     VARCHAR(60)     NOT NULL,
  member_type         ENUM('STUDENT', 'STAFF') NOT NULL DEFAULT 'STUDENT',
  full_name           VARCHAR(180)    NOT NULL,
  email               VARCHAR(180)    NOT NULL,
  phone               VARCHAR(30)     NOT NULL,
  password_hash       VARCHAR(255)    NOT NULL,
  must_change_pwd     BOOLEAN         NOT NULL DEFAULT FALSE,
  last_login_at       DATETIME(3)     NULL,
  department          VARCHAR(150)    NULL,
  registry_verified   BOOLEAN         NOT NULL DEFAULT FALSE,
  registry_checked_at DATETIME(3)     NULL,
  is_active           BOOLEAN         NOT NULL DEFAULT TRUE,
  created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_members_code (member_code),
  UNIQUE KEY uq_members_reg_no (reg_or_staff_no),
  UNIQUE KEY uq_members_email (email),
  KEY idx_members_active_type (is_active, member_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- M2
CREATE TABLE IF NOT EXISTS notifications (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  member_id   BIGINT UNSIGNED NOT NULL,
  channel     ENUM('EMAIL', 'SMS') NOT NULL,
  recipient   VARCHAR(180)    NOT NULL,
  subject     VARCHAR(255)    NULL,
  message     TEXT            NOT NULL,
  status      ENUM('PENDING', 'SENT', 'FAILED') NOT NULL DEFAULT 'PENDING',
  sent_at     DATETIME(3)     NULL,
  created_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY idx_notifications_member (member_id, status),
  CONSTRAINT fk_notifications_member
    FOREIGN KEY (member_id) REFERENCES members (id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- M3
CREATE TABLE IF NOT EXISTS loans (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  book_id       BIGINT UNSIGNED NOT NULL,
  member_id     BIGINT UNSIGNED NOT NULL,
  borrowed_at   DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  due_at        DATETIME(3)     NOT NULL,
  returned_at   DATETIME(3)     NULL,
  renew_count   TINYINT UNSIGNED NOT NULL DEFAULT 0,
  max_renewals  TINYINT UNSIGNED NOT NULL DEFAULT 2,
  status        ENUM('ACTIVE', 'RETURNED', 'OVERDUE', 'LOST') NOT NULL DEFAULT 'ACTIVE',
  created_at    DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY idx_loans_member_status (member_id, status),
  KEY idx_loans_book_status (book_id, status),
  KEY idx_loans_due_at (status, due_at),
  CONSTRAINT fk_loans_book
    FOREIGN KEY (book_id) REFERENCES books (id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_loans_member
    FOREIGN KEY (member_id) REFERENCES members (id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- M3
CREATE TABLE IF NOT EXISTS reservations (
  id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  book_id      BIGINT UNSIGNED NOT NULL,
  member_id    BIGINT UNSIGNED NOT NULL,
  queue_pos    INT UNSIGNED    NOT NULL DEFAULT 1,
  status       ENUM('QUEUED', 'READY_FOR_PICKUP', 'FULFILLED', 'CANCELLED', 'EXPIRED') NOT NULL DEFAULT 'QUEUED',
  reserved_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  expires_at   DATETIME(3)     NULL,
  cancelled_at DATETIME(3)     NULL,
  PRIMARY KEY (id),
  KEY idx_reservations_book_queue (book_id, status, queue_pos),
  KEY idx_reservations_member (member_id, status),
  CONSTRAINT fk_reservations_book
    FOREIGN KEY (book_id) REFERENCES books (id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_reservations_member
    FOREIGN KEY (member_id) REFERENCES members (id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- M3
CREATE TABLE IF NOT EXISTS fines (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  loan_id     BIGINT UNSIGNED NULL,
  member_id   BIGINT UNSIGNED NOT NULL,
  reason      ENUM('OVERDUE', 'DAMAGE', 'LOST_BOOK') NOT NULL DEFAULT 'OVERDUE',
  amount_kes  DECIMAL(10, 2)  NOT NULL,
  paid_kes    DECIMAL(10, 2)  NOT NULL DEFAULT 0.00,
  status      ENUM('UNPAID', 'PARTIAL', 'PAID', 'WAIVED') NOT NULL DEFAULT 'UNPAID',
  assessed_at DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  settled_at  DATETIME(3)     NULL,
  PRIMARY KEY (id),
  KEY idx_fines_member_status (member_id, status),
  KEY idx_fines_loan (loan_id),
  CONSTRAINT fk_fines_loan
    FOREIGN KEY (loan_id) REFERENCES loans (id)
    ON DELETE SET NULL ON UPDATE CASCADE,
  CONSTRAINT fk_fines_member
    FOREIGN KEY (member_id) REFERENCES members (id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- M4
CREATE TABLE IF NOT EXISTS book_embeddings (
  book_id        BIGINT UNSIGNED NOT NULL,
  model_name     VARCHAR(100)    NOT NULL,
  embedding_json LONGTEXT        NOT NULL,
  updated_at     DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (book_id),
  CONSTRAINT fk_embeddings_book
    FOREIGN KEY (book_id) REFERENCES books (id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- M4
CREATE TABLE IF NOT EXISTS ai_interactions (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  member_id     BIGINT UNSIGNED NULL,
  feature       ENUM('RECOMMENDATION', 'SMART_SEARCH', 'DEMAND_FORECAST', 'AUTO_CATEGORIZE', 'CHATBOT') NOT NULL,
  prompt_text   TEXT            NULL,
  query_params  LONGTEXT        NULL,
  response_json LONGTEXT        NULL,
  created_at    DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY idx_ai_member_feature (member_id, feature),
  KEY idx_ai_created (feature, created_at),
  CONSTRAINT fk_ai_member
    FOREIGN KEY (member_id) REFERENCES members (id)
    ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- M5
CREATE TABLE IF NOT EXISTS mpesa_payments (
  id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  fine_id             BIGINT UNSIGNED NOT NULL,
  member_id           BIGINT UNSIGNED NOT NULL,
  phone               VARCHAR(30)     NOT NULL,
  amount_kes          DECIMAL(10, 2)  NOT NULL,
  account_reference   VARCHAR(64)     NOT NULL,
  merchant_request_id VARCHAR(128)    NULL,
  checkout_request_id VARCHAR(128)    NULL,
  mpesa_receipt_no    VARCHAR(64)     NULL,
  status              ENUM('PENDING', 'COMPLETED', 'FAILED', 'CANCELLED') NOT NULL DEFAULT 'PENDING',
  raw_payload         LONGTEXT        NULL,
  created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_mpesa_receipt (mpesa_receipt_no),
  KEY idx_mpesa_checkout (checkout_request_id),
  KEY idx_mpesa_fine (fine_id, status),
  CONSTRAINT fk_mpesa_fine
    FOREIGN KEY (fine_id) REFERENCES fines (id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_mpesa_member
    FOREIGN KEY (member_id) REFERENCES members (id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- M5
CREATE TABLE IF NOT EXISTS external_sync_logs (
  id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  system_name    ENUM('STUDENT_REGISTRY', 'ISBN_LOOKUP', 'MPESA', 'EMAIL', 'SMS') NOT NULL,
  lookup_key     VARCHAR(180)    NOT NULL,
  request_status ENUM('SUCCESS', 'NOT_FOUND', 'ERROR') NOT NULL,
  http_status    SMALLINT        NULL,
  response_data  LONGTEXT        NULL,
  synced_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY idx_sync_system_key (system_name, lookup_key),
  KEY idx_sync_time (synced_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- M6
CREATE TABLE IF NOT EXISTS schema_migrations (
  version    VARCHAR(64)  NOT NULL,
  applied_by VARCHAR(120) NOT NULL,
  applied_at DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- M6
CREATE TABLE IF NOT EXISTS db_health_logs (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  service     VARCHAR(80)     NOT NULL DEFAULT 'mysql',
  status      ENUM('OK', 'DEGRADED', 'ERROR') NOT NULL DEFAULT 'OK',
  latency_ms  INT UNSIGNED    NULL,
  details     VARCHAR(500)    NULL,
  recorded_at DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY idx_health_recorded (status, recorded_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- M1
CREATE OR REPLACE VIEW v_book_catalog AS
SELECT
  b.id,
  b.isbn,
  b.title,
  b.subtitle,
  b.category_id,
  c.name AS category_name,
  b.published_year,
  b.publisher,
  b.total_copies,
  b.available_copies,
  b.shelf_location,
  COALESCE(GROUP_CONCAT(DISTINCT a.full_name ORDER BY a.full_name SEPARATOR ', '), '') AS authors
FROM books b
LEFT JOIN categories c ON c.id = b.category_id
LEFT JOIN book_authors ba ON ba.book_id = b.id
LEFT JOIN authors a ON a.id = ba.author_id
GROUP BY b.id;

-- M2
CREATE OR REPLACE VIEW v_member_standing AS
SELECT
  m.id AS member_id,
  m.member_code,
  m.reg_or_staff_no,
  m.member_type,
  m.full_name,
  m.is_active,
  m.registry_verified,
  COALESCE(l.active_loans, 0) AS active_loans,
  COALESCE(f.unpaid_balance_kes, 0.00) AS unpaid_balance_kes,
  CASE
    WHEN m.is_active = FALSE THEN FALSE
    WHEN m.member_type = 'STUDENT' AND COALESCE(l.active_loans, 0) > 0 THEN FALSE
    ELSE TRUE
  END AS can_borrow
FROM members m
LEFT JOIN (
  SELECT member_id, COUNT(*) AS active_loans
  FROM loans
  WHERE status IN ('ACTIVE', 'OVERDUE', 'LOST')
  GROUP BY member_id
) l ON l.member_id = m.id
LEFT JOIN (
  SELECT member_id, COALESCE(SUM(amount_kes - paid_kes), 0.00) AS unpaid_balance_kes
  FROM fines
  WHERE status IN ('UNPAID', 'PARTIAL')
  GROUP BY member_id
) f ON f.member_id = m.id;

DROP TRIGGER IF EXISTS trg_loans_prevent_unreturned_student_borrow;
DROP PROCEDURE IF EXISTS sp_authenticate_member;
DROP PROCEDURE IF EXISTS sp_borrow_book;
DROP PROCEDURE IF EXISTS sp_return_book;
DROP PROCEDURE IF EXISTS sp_record_mpesa_payment;

DELIMITER //

-- M2
CREATE PROCEDURE sp_authenticate_member(
  IN p_identifier VARCHAR(180),
  IN p_plain_password VARCHAR(255)
)
BEGIN
  DECLARE v_member_id BIGINT UNSIGNED;
  DECLARE v_stored_hash VARCHAR(255);
  DECLARE v_active BOOLEAN DEFAULT FALSE;

  SELECT id, password_hash, is_active
  INTO v_member_id, v_stored_hash, v_active
  FROM members
  WHERE reg_or_staff_no = p_identifier
     OR email = p_identifier
     OR member_code = p_identifier
  LIMIT 1;

  IF v_member_id IS NULL THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Invalid student/staff credentials';
  END IF;

  IF v_active = FALSE THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Member account is deactivated';
  END IF;

  IF v_stored_hash <> SHA2(p_plain_password, 256) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Invalid student/staff credentials';
  END IF;

  UPDATE members
  SET last_login_at = NOW(3)
  WHERE id = v_member_id;

  SELECT id, member_code, reg_or_staff_no, member_type, full_name, email, department, registry_verified, must_change_pwd, last_login_at
  FROM members
  WHERE id = v_member_id;
END //

-- M3
CREATE TRIGGER trg_loans_prevent_unreturned_student_borrow
BEFORE INSERT ON loans
FOR EACH ROW
BEGIN
  DECLARE v_member_type VARCHAR(20);
  DECLARE v_active BOOLEAN DEFAULT FALSE;
  DECLARE v_unreturned_count INT UNSIGNED DEFAULT 0;

  SELECT member_type, is_active
  INTO v_member_type, v_active
  FROM members
  WHERE id = NEW.member_id;

  IF v_member_type IS NULL OR v_active = FALSE THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Member not found or inactive';
  END IF;

  IF v_member_type = 'STUDENT' AND NEW.status IN ('ACTIVE', 'OVERDUE', 'LOST') THEN
    SELECT COUNT(*)
    INTO v_unreturned_count
    FROM loans
    WHERE member_id = NEW.member_id
      AND status IN ('ACTIVE', 'OVERDUE', 'LOST');

    IF v_unreturned_count > 0 THEN
      SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'Student already has an unreturned book and cannot borrow another until it is returned';
    END IF;
  END IF;
END //

-- M3
CREATE PROCEDURE sp_borrow_book(
  IN p_book_id BIGINT UNSIGNED,
  IN p_member_id BIGINT UNSIGNED,
  IN p_loan_days INT UNSIGNED,
  OUT p_loan_id BIGINT UNSIGNED
)
BEGIN
  DECLARE v_avail INT UNSIGNED DEFAULT 0;
  DECLARE v_active BOOLEAN DEFAULT FALSE;
  DECLARE v_member_type VARCHAR(20);
  DECLARE v_unreturned_count INT UNSIGNED DEFAULT 0;

  START TRANSACTION;

  SELECT is_active, member_type
  INTO v_active, v_member_type
  FROM members
  WHERE id = p_member_id
  FOR UPDATE;

  IF v_active IS NULL OR v_active = FALSE THEN
    ROLLBACK;
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Member not found or inactive';
  END IF;

  IF v_member_type = 'STUDENT' THEN
    SELECT COUNT(*)
    INTO v_unreturned_count
    FROM loans
    WHERE member_id = p_member_id
      AND status IN ('ACTIVE', 'OVERDUE', 'LOST')
    FOR UPDATE;

    IF v_unreturned_count > 0 THEN
      ROLLBACK;
      SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'Student already has an unreturned book and cannot borrow another until it is returned';
    END IF;
  END IF;

  SELECT available_copies INTO v_avail
  FROM books
  WHERE id = p_book_id
  FOR UPDATE;

  IF v_avail IS NULL OR v_avail = 0 THEN
    ROLLBACK;
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'No available copies for this book';
  END IF;

  UPDATE books
  SET available_copies = available_copies - 1
  WHERE id = p_book_id;

  INSERT INTO loans (book_id, member_id, borrowed_at, due_at, status)
  VALUES (p_book_id, p_member_id, NOW(3), NOW(3) + INTERVAL p_loan_days DAY, 'ACTIVE');

  SET p_loan_id = LAST_INSERT_ID();
  COMMIT;
END //

-- M3
CREATE PROCEDURE sp_return_book(
  IN p_loan_id BIGINT UNSIGNED,
  IN p_daily_fine_kes DECIMAL(10, 2)
)
BEGIN
  DECLARE v_book_id BIGINT UNSIGNED;
  DECLARE v_member_id BIGINT UNSIGNED;
  DECLARE v_due_at DATETIME(3);
  DECLARE v_status VARCHAR(20);
  DECLARE v_overdue_days INT DEFAULT 0;

  START TRANSACTION;

  SELECT book_id, member_id, due_at, status
  INTO v_book_id, v_member_id, v_due_at, v_status
  FROM loans
  WHERE id = p_loan_id
  FOR UPDATE;

  IF v_book_id IS NULL OR v_status NOT IN ('ACTIVE', 'OVERDUE') THEN
    ROLLBACK;
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Active or overdue loan not found';
  END IF;

  UPDATE loans
  SET status = 'RETURNED',
      returned_at = NOW(3)
  WHERE id = p_loan_id;

  UPDATE books
  SET available_copies = LEAST(total_copies, available_copies + 1)
  WHERE id = v_book_id;

  SET v_overdue_days = GREATEST(0, TIMESTAMPDIFF(DAY, v_due_at, NOW(3)));

  IF v_overdue_days > 0 AND p_daily_fine_kes > 0 THEN
    INSERT INTO fines (loan_id, member_id, reason, amount_kes, paid_kes, status)
    VALUES (p_loan_id, v_member_id, 'OVERDUE', v_overdue_days * p_daily_fine_kes, 0.00, 'UNPAID');
  END IF;

  COMMIT;
END //

-- M5
CREATE PROCEDURE sp_record_mpesa_payment(
  IN p_payment_id BIGINT UNSIGNED,
  IN p_receipt_no VARCHAR(64),
  IN p_payload LONGTEXT
)
BEGIN
  DECLARE v_fine_id BIGINT UNSIGNED;
  DECLARE v_amount DECIMAL(10, 2);
  DECLARE v_paid DECIMAL(10, 2);
  DECLARE v_total DECIMAL(10, 2);

  START TRANSACTION;

  SELECT fine_id, amount_kes INTO v_fine_id, v_amount
  FROM mpesa_payments
  WHERE id = p_payment_id AND status = 'PENDING'
  FOR UPDATE;

  IF v_fine_id IS NULL THEN
    ROLLBACK;
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Pending M-Pesa payment not found';
  END IF;

  UPDATE mpesa_payments
  SET status = 'COMPLETED',
      mpesa_receipt_no = p_receipt_no,
      raw_payload = p_payload
  WHERE id = p_payment_id;

  SELECT amount_kes, paid_kes INTO v_total, v_paid
  FROM fines
  WHERE id = v_fine_id
  FOR UPDATE;

  SET v_paid = LEAST(v_total, v_paid + v_amount);

  UPDATE fines
  SET paid_kes = v_paid,
      status = IF(v_paid >= v_total, 'PAID', 'PARTIAL'),
      settled_at = IF(v_paid >= v_total, NOW(3), settled_at)
  WHERE id = v_fine_id;

  COMMIT;
END //

DELIMITER ;

-- M7
CREATE USER IF NOT EXISTS 'library_api'@'localhost' IDENTIFIED BY 'KisiiLib_Api2026!';
CREATE USER IF NOT EXISTS 'library_api'@'127.0.0.1' IDENTIFIED BY 'KisiiLib_Api2026!';
CREATE USER IF NOT EXISTS 'library_readonly'@'127.0.0.1' IDENTIFIED BY 'KisiiLib_Read2026!';

GRANT SELECT, INSERT, UPDATE, DELETE, EXECUTE ON kisii_library.* TO 'library_api'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE, EXECUTE ON kisii_library.* TO 'library_api'@'127.0.0.1';
GRANT SELECT ON kisii_library.* TO 'library_readonly'@'127.0.0.1';
FLUSH PRIVILEGES;
