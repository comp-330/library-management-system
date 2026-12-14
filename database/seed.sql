USE kisii_library;

-- SEED M1
INSERT INTO categories (name, slug, description) VALUES
  ('Computer Science & Software', 'computer-science-software', 'Programming, databases, APIs, and AI'),
  ('Information Systems', 'information-systems', 'Systems analysis, networking, and enterprise IT'),
  ('Mathematics & Statistics', 'mathematics-statistics', 'Discrete math, probability, and quantitative methods')
ON DUPLICATE KEY UPDATE name = VALUES(name);

-- SEED M1
INSERT INTO authors (full_name, bio) VALUES
  ('Martin Kleppmann', 'Author of Designing Data-Intensive Applications'),
  ('Andrew S. Tanenbaum', 'Computer scientist and systems educator'),
  ('Robert C. Martin', 'Software engineer and author of Clean Code')
ON DUPLICATE KEY UPDATE bio = VALUES(bio);

-- SEED M1
INSERT INTO books (isbn, title, subtitle, category_id, published_year, publisher, total_copies, available_copies, shelf_location, summary)
SELECT
  '9781449373320',
  'Designing Data-Intensive Applications',
  'The Big Ideas Behind Reliable, Scalable, and Maintainable Systems',
  c.id, 2017, 'O''Reilly Media', 5, 4, 'CS-A-101',
  'Covers replication, partitioning, transactions, batch/stream processing, and distributed data systems.'
FROM categories c WHERE c.slug = 'computer-science-software'
ON DUPLICATE KEY UPDATE title = VALUES(title);

-- SEED M1
INSERT INTO books (isbn, title, subtitle, category_id, published_year, publisher, total_copies, available_copies, shelf_location, summary)
SELECT
  '9780133591620',
  'Modern Operating Systems',
  'Fourth Edition',
  c.id, 2014, 'Pearson', 4, 4, 'CS-A-104',
  'Covers processes, threads, memory management, file systems, and security.'
FROM categories c WHERE c.slug = 'computer-science-software'
ON DUPLICATE KEY UPDATE title = VALUES(title);

-- SEED M1
INSERT INTO books (isbn, title, subtitle, category_id, published_year, publisher, total_copies, available_copies, shelf_location, summary)
SELECT
  '9780132350884',
  'Clean Code',
  'A Handbook of Agile Software Craftsmanship',
  c.id, 2008, 'Prentice Hall', 6, 6, 'CS-A-108',
  'Principles, patterns, and best practices for writing clean, maintainable software.'
FROM categories c WHERE c.slug = 'computer-science-software'
ON DUPLICATE KEY UPDATE title = VALUES(title);

-- SEED M1
INSERT IGNORE INTO book_authors (book_id, author_id)
SELECT b.id, a.id FROM books b JOIN authors a ON a.full_name = 'Martin Kleppmann' WHERE b.isbn = '9781449373320';

-- SEED M1
INSERT IGNORE INTO book_authors (book_id, author_id)
SELECT b.id, a.id FROM books b JOIN authors a ON a.full_name = 'Andrew S. Tanenbaum' WHERE b.isbn = '9780133591620';

-- SEED M1
INSERT IGNORE INTO book_authors (book_id, author_id)
SELECT b.id, a.id FROM books b JOIN authors a ON a.full_name = 'Robert C. Martin' WHERE b.isbn = '9780132350884';

-- SEED M2
INSERT INTO members (member_code, reg_or_staff_no, member_type, full_name, email, phone, password_hash, must_change_pwd, department, registry_verified, registry_checked_at, is_active)
VALUES
  ('KSU-MEM-001', 'IN13/00146/24', 'STUDENT', 'Barrack Giel Ombui', 'barrack.ombui@students.kisiiuniversity.ac.ke', '254712000111', SHA2('KisiiStudent@2026', 256), FALSE, 'Computing & Informatics', TRUE, NOW(3), TRUE),
  ('KSU-MEM-002', 'STF/042', 'STAFF', 'Dr. Wanjiku Faith', 'fwanjiku@kisiiuniversity.ac.ke', '254722000222', SHA2('KisiiStaff@2026', 256), FALSE, 'Information Systems', TRUE, NOW(3), TRUE),
  ('KSU-MEM-003', 'IN13/00201/24', 'STUDENT', 'Mercy Moraa Nyabuto', 'mercy.nyabuto@students.kisiiuniversity.ac.ke', '254733000333', SHA2('MercyPass@2026', 256), TRUE, 'Computer Science', TRUE, NOW(3), TRUE)
ON DUPLICATE KEY UPDATE
  full_name = VALUES(full_name),
  password_hash = VALUES(password_hash);

-- SEED M2
INSERT INTO notifications (member_id, channel, recipient, subject, message, status, sent_at)
SELECT id, 'EMAIL', email, 'Library Loan Reminder', 'Your borrowed book is due in 4 days.', 'SENT', NOW(3)
FROM members WHERE member_code = 'KSU-MEM-001'
  AND NOT EXISTS (SELECT 1 FROM notifications WHERE member_id = members.id AND channel = 'EMAIL');

-- SEED M2
INSERT INTO notifications (member_id, channel, recipient, subject, message, status, sent_at)
SELECT id, 'SMS', phone, 'Overdue Alert', 'Reminder: please check your library loan status.', 'PENDING', NULL
FROM members WHERE member_code = 'KSU-MEM-001'
  AND NOT EXISTS (SELECT 1 FROM notifications WHERE member_id = members.id AND channel = 'SMS');

-- SEED M3
INSERT INTO loans (book_id, member_id, borrowed_at, due_at, status)
SELECT b.id, m.id, NOW(3) - INTERVAL 10 DAY, NOW(3) + INTERVAL 4 DAY, 'ACTIVE'
FROM books b
JOIN members m ON m.member_code = 'KSU-MEM-001'
WHERE b.isbn = '9781449373320'
  AND NOT EXISTS (
    SELECT 1 FROM loans l WHERE l.member_id = m.id AND l.status IN ('ACTIVE', 'OVERDUE', 'LOST')
  );

-- SEED M3
INSERT INTO reservations (book_id, member_id, queue_pos, status)
SELECT b.id, m.id, 1, 'QUEUED'
FROM books b
JOIN members m ON m.member_code = 'KSU-MEM-002'
WHERE b.isbn = '9781449373320'
  AND NOT EXISTS (
    SELECT 1 FROM reservations r WHERE r.book_id = b.id AND r.member_id = m.id AND r.status = 'QUEUED'
  );

-- SEED M3
INSERT INTO fines (loan_id, member_id, reason, amount_kes, paid_kes, status)
SELECT l.id, l.member_id, 'OVERDUE', 150.00, 0.00, 'UNPAID'
FROM loans l
JOIN members m ON m.id = l.member_id
WHERE m.member_code = 'KSU-MEM-001'
  AND NOT EXISTS (SELECT 1 FROM fines f WHERE f.member_id = m.id);

-- SEED M4
INSERT INTO book_embeddings (book_id, model_name, embedding_json)
SELECT id, 'text-embedding-3-small', '[0.012, -0.034, 0.089, 0.041]'
FROM books WHERE isbn = '9781449373320'
ON DUPLICATE KEY UPDATE model_name = VALUES(model_name);

-- SEED M4
INSERT INTO book_embeddings (book_id, model_name, embedding_json)
SELECT id, 'text-embedding-3-small', '[0.055, 0.019, -0.022, 0.077]'
FROM books WHERE isbn = '9780133591620'
ON DUPLICATE KEY UPDATE model_name = VALUES(model_name);

-- SEED M4
INSERT INTO ai_interactions (member_id, feature, prompt_text, query_params, response_json)
SELECT id, 'SMART_SEARCH', 'distributed databases and replication', '{"limit": 5}', '{"top_isbn": "9781449373320", "score": 0.94}'
FROM members WHERE member_code = 'KSU-MEM-001'
  AND NOT EXISTS (SELECT 1 FROM ai_interactions WHERE feature = 'SMART_SEARCH');

-- SEED M4
INSERT INTO ai_interactions (member_id, feature, prompt_text, query_params, response_json)
SELECT id, 'RECOMMENDATION', 'suggest software engineering books', '{"member_id": 1}', '{"recommended_isbns": ["9780132350884"]}'
FROM members WHERE member_code = 'KSU-MEM-001'
  AND NOT EXISTS (SELECT 1 FROM ai_interactions WHERE feature = 'RECOMMENDATION');

-- SEED M4
INSERT INTO ai_interactions (member_id, feature, prompt_text, query_params, response_json)
SELECT id, 'DEMAND_FORECAST', 'forecast next semester demand', '{"horizon_days": 30}', '{"high_demand_isbns": ["9781449373320"]}'
FROM members WHERE member_code = 'KSU-MEM-001'
  AND NOT EXISTS (SELECT 1 FROM ai_interactions WHERE feature = 'DEMAND_FORECAST');

-- SEED M4
INSERT INTO ai_interactions (member_id, feature, prompt_text, query_params, response_json)
SELECT id, 'AUTO_CATEGORIZE', 'categorize operating systems textbook', '{"title": "Modern Operating Systems"}', '{"category_slug": "computer-science-software"}'
FROM members WHERE member_code = 'KSU-MEM-001'
  AND NOT EXISTS (SELECT 1 FROM ai_interactions WHERE feature = 'AUTO_CATEGORIZE');

-- SEED M4
INSERT INTO ai_interactions (member_id, feature, prompt_text, query_params, response_json)
SELECT id, 'CHATBOT', 'how do I pay an overdue fine via M-Pesa?', '{"channel": "web"}', '{"answer": "Use the M-Pesa fine payment option with your phone number."}'
FROM members WHERE member_code = 'KSU-MEM-001'
  AND NOT EXISTS (SELECT 1 FROM ai_interactions WHERE feature = 'CHATBOT');

-- SEED M5
INSERT INTO mpesa_payments (fine_id, member_id, phone, amount_kes, account_reference, checkout_request_id, status)
SELECT f.id, f.member_id, '254712000111', 150.00, 'KSU-FINE-001', 'ws_CO_131220260945001', 'PENDING'
FROM fines f
JOIN members m ON m.id = f.member_id
WHERE m.member_code = 'KSU-MEM-001'
  AND NOT EXISTS (SELECT 1 FROM mpesa_payments WHERE account_reference = 'KSU-FINE-001');

-- SEED M5
INSERT INTO external_sync_logs (system_name, lookup_key, request_status, http_status, response_data)
SELECT 'STUDENT_REGISTRY', 'IN13/00146/24', 'SUCCESS', 200, '{"status": "ENROLLED", "faculty": "SIST"}'
WHERE NOT EXISTS (SELECT 1 FROM external_sync_logs WHERE system_name = 'STUDENT_REGISTRY' AND lookup_key = 'IN13/00146/24');

-- SEED M5
INSERT INTO external_sync_logs (system_name, lookup_key, request_status, http_status, response_data)
SELECT 'ISBN_LOOKUP', '9781449373320', 'SUCCESS', 200, '{"title": "Designing Data-Intensive Applications"}'
WHERE NOT EXISTS (SELECT 1 FROM external_sync_logs WHERE system_name = 'ISBN_LOOKUP' AND lookup_key = '9781449373320');

-- SEED M5
INSERT INTO external_sync_logs (system_name, lookup_key, request_status, http_status, response_data)
SELECT 'MPESA', 'ws_CO_131220260945001', 'SUCCESS', 200, '{"MerchantRequestID": "12345-67890-1"}'
WHERE NOT EXISTS (SELECT 1 FROM external_sync_logs WHERE system_name = 'MPESA' AND lookup_key = 'ws_CO_131220260945001');

-- SEED M5
INSERT INTO external_sync_logs (system_name, lookup_key, request_status, http_status, response_data)
SELECT 'EMAIL', 'barrack.ombui@students.kisiiuniversity.ac.ke', 'SUCCESS', 202, '{"queued": true}'
WHERE NOT EXISTS (SELECT 1 FROM external_sync_logs WHERE system_name = 'EMAIL' AND lookup_key = 'barrack.ombui@students.kisiiuniversity.ac.ke');

-- SEED M5
INSERT INTO external_sync_logs (system_name, lookup_key, request_status, http_status, response_data)
SELECT 'SMS', '254712000111', 'SUCCESS', 202, '{"delivered": true}'
WHERE NOT EXISTS (SELECT 1 FROM external_sync_logs WHERE system_name = 'SMS' AND lookup_key = '254712000111');

-- SEED M6
INSERT IGNORE INTO schema_migrations (version, applied_by)
VALUES ('001_unified_kisii_library_schema', 'member6_d6_d7_ci');

-- SEED M6
INSERT IGNORE INTO schema_migrations (version, applied_by)
VALUES ('002_complete_ai_and_external_seeds', 'member6_d6_d7_ci');

-- SEED M6
INSERT IGNORE INTO schema_migrations (version, applied_by)
VALUES ('003_student_passwords_and_single_unreturned_loan_rule', 'member6_d6_d7_ci');

-- SEED M6
INSERT INTO db_health_logs (service, status, latency_ms, details)
SELECT 'mysql', 'OK', 4, 'Initial XAMPP schema and seed verification'
WHERE NOT EXISTS (SELECT 1 FROM db_health_logs);
