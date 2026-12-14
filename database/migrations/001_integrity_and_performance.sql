-- 001_integrity_and_performance.sql
-- Run AFTER schema.sql (and seed.sql). It adds rules and speed to the schema
-- without renaming or removing any column, so what the API returns does not change.

SET SQL_SAFE_UPDATES = 0;

-- 1. One active reservation per member per book.
--    The contract says a duplicate reservation returns 409; this makes the
--    database refuse the duplicate even if two requests arrive at once.
ALTER TABLE reservations
  ADD COLUMN active_key VARCHAR(50)
    GENERATED ALWAYS AS (
      IF(status IN ('waiting','ready'), CONCAT(book_id, '-', member_id), NULL)
    ) STORED,
  ADD UNIQUE KEY uq_reservations_active (active_key);

-- 2. The contract limits a notification subject to 200 characters.
ALTER TABLE notifications MODIFY subject VARCHAR(200) NULL;

-- 3. Indexes for the searches and filters in the contract.
CREATE INDEX idx_books_title          ON books (title);
CREATE INDEX idx_authors_name         ON authors (name);
CREATE INDEX idx_loans_member_status  ON loans (member_id, status);
CREATE INDEX idx_fines_member_status  ON fines (member_id, status);
CREATE INDEX idx_reservations_book    ON reservations (book_id, status);
CREATE INDEX idx_notifications_status ON notifications (status);

-- 4. Borrowing and returning as single all-or-nothing steps.
DROP PROCEDURE IF EXISTS borrow_book;
DROP PROCEDURE IF EXISTS return_book;

DELIMITER $$

CREATE PROCEDURE borrow_book(IN p_book_id INT, IN p_member_id INT)
BEGIN
  DECLARE v_active    TINYINT;
  DECLARE v_book      INT;
  DECLARE v_available INT;
  DECLARE v_unpaid    INT DEFAULT 0;
  DECLARE v_open      INT DEFAULT 0;
  DECLARE v_limit     INT DEFAULT 5;   -- borrowing limit per member (agree this with the backend team)
  DECLARE v_loan_id   INT;

  DECLARE EXIT HANDLER FOR SQLEXCEPTION
  BEGIN
    ROLLBACK;
    RESIGNAL;
  END;

  START TRANSACTION;

  SELECT is_active INTO v_active FROM members WHERE member_id = p_member_id FOR UPDATE;
  IF v_active IS NULL THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'MEMBER_NOT_FOUND';
  END IF;
  IF v_active = 0 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'MEMBER_NOT_ACTIVE';
  END IF;

  SELECT book_id, available_copies INTO v_book, v_available
    FROM books WHERE book_id = p_book_id FOR UPDATE;
  IF v_book IS NULL THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'BOOK_NOT_FOUND';
  END IF;

  SELECT COUNT(*) INTO v_unpaid FROM fines
    WHERE member_id = p_member_id AND status = 'unpaid';
  IF v_unpaid > 0 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'UNPAID_FINES';
  END IF;

  SELECT COUNT(*) INTO v_open FROM loans
    WHERE member_id = p_member_id AND returned_at IS NULL;
  IF v_open >= v_limit THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'BORROWING_LIMIT_REACHED';
  END IF;

  IF v_available <= 0 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'NO_COPIES_AVAILABLE';
  END IF;

  INSERT INTO loans (book_id, member_id, borrowed_at, due_date, renewal_count, status)
  VALUES (p_book_id, p_member_id, NOW(), NOW() + INTERVAL 14 DAY, 0, 'active');
  SET v_loan_id = LAST_INSERT_ID();

  UPDATE books SET available_copies = available_copies - 1 WHERE book_id = p_book_id;

  COMMIT;
  SELECT v_loan_id AS loan_id;
END$$

CREATE PROCEDURE return_book(IN p_loan_id INT)
BEGIN
  DECLARE v_book     INT;
  DECLARE v_returned DATETIME;

  DECLARE EXIT HANDLER FOR SQLEXCEPTION
  BEGIN
    ROLLBACK;
    RESIGNAL;
  END;

  START TRANSACTION;

  SELECT book_id, returned_at INTO v_book, v_returned
    FROM loans WHERE loan_id = p_loan_id FOR UPDATE;
  IF v_book IS NULL THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'LOAN_NOT_FOUND';
  END IF;
  IF v_returned IS NOT NULL THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'ALREADY_RETURNED';
  END IF;

  UPDATE loans SET returned_at = NOW(), status = 'returned' WHERE loan_id = p_loan_id;
  UPDATE books SET available_copies = available_copies + 1 WHERE book_id = v_book;

  COMMIT;
  SELECT p_loan_id AS loan_id;
END$$

DELIMITER ;
