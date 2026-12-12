-- ============================================================================
-- Kisii University Library Management System API (COMP 330)
-- Synthetic Seed Data (Normal, Zero-Copy Conflict, Overdue/Fines, Queue Cases)
-- ============================================================================

USE kisii_library_db;

-- 1. Members (Librarian + Students + Staff + Deactivated member for auth/403 tests)
INSERT INTO members (id, reg_no, full_name, email, phone, member_type, role, password_hash, is_active) VALUES
(1, 'LIB/0001/2020', 'Grace Moraa (Head Librarian)', 'librarian@kisiiuniversity.ac.ke', '254711000001', 'staff', 'librarian', '$2b$12$demoHashLibrarian1234567890abcdef', TRUE),
(2, 'CS/0001/2022', 'Test Student One', 'student1@example.com', '0700000000', 'student', 'member', '$2b$12$demoHashStudent11234567890abcdef', TRUE),
(3, 'IN13/00206/24', 'Barachiah Khakwah', 'khakwah@students.kisiiuniversity.ac.ke', '254712000002', 'student', 'member', '$2b$12$demoHashStudent21234567890abcdef', TRUE),
(4, 'IN13/00059/24', 'Shem Nyangoya', 'shem@students.kisiiuniversity.ac.ke', '254712000003', 'student', 'member', '$2b$12$demoHashStudent31234567890abcdef', TRUE),
(5, 'STF/0042/2021', 'Dr. Peter Omondi', 'pomondi@kisiiuniversity.ac.ke', '254712000004', 'staff', 'member', '$2b$12$demoHashStaff11234567890abcdef', TRUE),
(6, 'IN13/00999/21', 'Former Student (Deactivated)', 'inactive@students.kisiiuniversity.ac.ke', '254712000005', 'student', 'member', '$2b$12$demoHashInactive1234567890abcdef', FALSE);

-- 2. Categories
INSERT INTO categories (id, name, description) VALUES
(1, 'Fiction', 'Literary novels, African classics, and contemporary fiction.'),
(2, 'Computer Science', 'Programming, databases, algorithms, networking, and cybersecurity.'),
(3, 'Engineering & Mathematics', 'Applied mathematics, electronics, and systems engineering.'),
(4, 'Business & Economics', 'Finance, management, and entrepreneurship texts.');

-- 3. Authors
INSERT INTO authors (id, name, bio) VALUES
(1, 'Chinua Achebe', 'Nigerian novelist, poet, and critic, author of Things Fall Apart.'),
(2, 'Ngugi wa Thiong''o', 'Kenyan writer and academic, author of Weep Not, Child.'),
(3, 'Thomas H. Cormen', 'Co-author of Introduction to Algorithms (CLRS).'),
(4, 'Abraham Silberschatz', 'Author of Database System Concepts.'),
(5, 'Martin Kleppmann', 'Author of Designing Data-Intensive Applications.');

-- 4. Books
-- Book 1: Normal available book (matches OpenAPI example ISBN 9780000000001)
-- Book 2: Zero available copies (available_copies = 0) -> triggers 409 Conflict on borrow & enables reservation queue
-- Book 3: Normal Computer Science book
-- Book 4: Book with NULL category_id & NULL description (tests nullable/missing fields)
INSERT INTO books (id, isbn, title, description, publisher, published_year, category_id, total_copies, available_copies) VALUES
(1, '9780000000001', 'Things Fall Apart', 'Classic African novel set in pre-colonial Nigeria.', 'Heinemann', 1958, 1, 5, 4),
(2, '9780262046305', 'Introduction to Algorithms', 'Comprehensive textbook covering data structures and algorithms.', 'MIT Press', 2022, 2, 2, 0),
(3, '9781449373320', 'Designing Data-Intensive Applications', 'The big ideas behind reliable, scalable, and maintainable systems.', 'O''Reilly Media', 2017, 2, 4, 3),
(4, '9780078022159', 'Database System Concepts', NULL, 'McGraw-Hill', 2019, NULL, 3, 3);

-- 5. Book-Author Links
INSERT INTO book_authors (book_id, author_id) VALUES
(1, 1),
(2, 3),
(3, 5),
(4, 4);

-- 6. Loans
-- Loan 1: Active loan on Book 1 by Member 2
-- Loan 2: Overdue loan on Book 2 by Member 3 (blocked by unpaid fine -> 409 Conflict test)
-- Loan 3: Active loan on Book 2 by Member 4 (accounts for second borrowed copy so available_copies = 0)
-- Loan 4: Returned historical loan on Book 3 by Member 2 (for AI recommendations)
INSERT INTO loans (id, book_id, member_id, borrowed_at, due_date, returned_at, renewal_count, status) VALUES
(1, 1, 2, '2026-12-05 10:00:00', '2026-12-19', NULL, 0, 'active'),
(2, 2, 3, '2026-11-20 09:30:00', '2026-12-04', NULL, 1, 'overdue'),
(3, 2, 4, '2026-12-08 14:15:00', '2026-12-22', NULL, 0, 'active'),
(4, 3, 2, '2026-11-01 11:00:00', '2026-11-15', '2026-11-14 16:20:00', 0, 'returned');

-- 7. Reservations (Waiting queue on Book 2 since available_copies = 0)
INSERT INTO reservations (id, book_id, member_id, reserved_at, expires_at, status) VALUES
(1, 2, 5, '2026-12-09 08:45:00', '2026-12-16 08:45:00', 'waiting'),
(2, 1, 4, '2026-12-01 12:00:00', '2026-12-03 12:00:00', 'cancelled');

-- 8. Fines & M-Pesa Transactions
-- Fine 1: Unpaid fine on Loan 2 (Member 3 -> blocks new borrows with 409)
-- Fine 2: Paid fine with M-Pesa receipt (matches OpenAPI example QJK1ABC234)
INSERT INTO fines (id, loan_id, member_id, amount, reason, status, issued_at, paid_at, mpesa_receipt) VALUES
(1, 2, 3, 90.00, 'overdue', 'unpaid', '2026-12-05 00:05:00', NULL, NULL),
(2, 4, 2, 30.00, 'overdue', 'paid', '2026-11-16 00:05:00', '2026-11-16 14:30:00', 'QJK1ABC234');

INSERT INTO mpesa_transactions (id, fine_id, phone, amount, checkout_request_id, mpesa_receipt, status) VALUES
(1, 2, '0700000000', 30.00, 'ws_CO_161120261428001234', 'QJK1ABC234', 'completed'),
(2, 1, '254712000002', 90.00, 'ws_CO_131220260115005678', NULL, 'initiated');

-- 9. Notifications & AI Seed Rows
INSERT INTO notifications (id, member_id, channel, subject, message, status, sent_at) VALUES
(1, 3, 'sms', NULL, 'Reminder: Introduction to Algorithms is overdue. Current fine: KES 90.00.', 'sent', '2026-12-06 08:00:00'),
(2, 2, 'email', 'Loan Due Soon', 'Your loan for Things Fall Apart is due on 2026-12-19.', 'pending', NULL);

INSERT INTO demand_forecasts (id, book_id, forecast_period, estimated_loans, confidence) VALUES
(1, 2, '2027-01-12', 18.50, 0.890),
(2, 3, '2027-01-12', 12.00, 0.820);

INSERT INTO chat_messages (id, conversation_id, member_id, sender, message, sources_json) VALUES
(1, 'conv-demo-001', 2, 'user', 'How many days can I borrow a book?', NULL),
(2, 'conv-demo-001', 2, 'assistant', 'Students can borrow available books for 14 days and renew if no one else has reserved the copy.', JSON_ARRAY('Library Policy Section 3'));