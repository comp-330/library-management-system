BEGIN;

INSERT INTO categories (name, description) VALUES
  ('Biography', 'Life stories and memoirs'),
  ('Networking', 'Computer networks and security'),
  ('Software Engineering', 'Design, testing and clean code');

INSERT INTO authors (name, bio) VALUES
  ('Ngũgĩ wa Thiong''o', 'Kenyan writer and academic'),
  ('Wangari Maathai', 'Kenyan environmentalist and Nobel laureate'),
  ('Andrew S. Tanenbaum', 'Computer scientist, networks and operating systems author'),
  ('Robert C. Martin', 'Software engineer and author'),
  ('Thomas H. Cormen', 'Computer scientist, algorithms author'),
  ('Chimamanda Ngozi Adichie', 'Nigerian novelist');

INSERT INTO books (isbn, title, description, publisher, published_year, category_id, total_copies)
SELECT v.isbn, v.title, v.descr, v.publisher, v.yr, c.id, v.copies
FROM (VALUES
  ('9780000000011', 'A Grain of Wheat',            'Novel set in the run-up to Kenyan independence', 'Heinemann',        1967, 'Fiction',              3),
  ('9780000000012', 'Weep Not, Child',             'Coming-of-age novel set in colonial Kenya',      'Heinemann',        1964, 'Fiction',              2),
  ('9780000000013', 'Half of a Yellow Sun',        'Novel about the Nigerian civil war',             'Fourth Estate',    2006, 'Fiction',              2),
  ('9780000000014', 'Unbowed',                     'Memoir of Wangari Maathai',                      'Knopf',            2006, 'Biography',            2),
  ('9780000000015', 'Computer Networks',           'Principles of networking',                       'Pearson',          2010, 'Networking',           3),
  ('9780000000016', 'Clean Code',                  'A handbook of agile software craftsmanship',     'Prentice Hall',    2008, 'Software Engineering', 3),
  ('9780000000017', 'Introduction to Algorithms',  'Comprehensive algorithms textbook',              'MIT Press',        2009, 'Computer Science',     4),
  ('9780000000018', 'Operating System Concepts',   'Operating systems fundamentals',                 'Wiley',            2018, 'Computer Science',     2),
  ('9780000000019', 'Linear Algebra Done Right',   'Linear algebra for undergraduates',              'Springer',         2015, 'Mathematics',          2),
  ('9780000000020', 'Discrete Mathematics',        'Logic, sets and graph theory',                   'McGraw-Hill',      2012, 'Mathematics',          2)
) AS v(isbn, title, descr, publisher, yr, cat, copies)
JOIN categories c ON c.name = v.cat;

INSERT INTO book_authors (book_id, author_id)
SELECT b.id, a.id
FROM (VALUES
  ('9780000000011', 'Ngũgĩ wa Thiong''o'),
  ('9780000000012', 'Ngũgĩ wa Thiong''o'),
  ('9780000000013', 'Chimamanda Ngozi Adichie'),
  ('9780000000014', 'Wangari Maathai'),
  ('9780000000015', 'Andrew S. Tanenbaum'),
  ('9780000000016', 'Robert C. Martin'),
  ('9780000000017', 'Thomas H. Cormen'),
  ('9780000000018', 'Abraham Silberschatz')
) AS v(isbn, author)
JOIN books b   ON b.isbn = v.isbn
JOIN authors a ON a.name = v.author;

INSERT INTO members (reg_no, full_name, email, phone, member_type, role, password_hash) VALUES
  ('CS/0003/2022', 'Brian Otieno',      'brian.otieno@example.com',  '0711000003', 'student', 'member',    crypt('password123', gen_salt('bf'))),
  ('CS/0004/2022', 'Faith Nyaboke',     'faith.nyaboke@example.com', '0711000004', 'student', 'member',    crypt('password123', gen_salt('bf'))),
  ('CS/0005/2022', 'Kevin Mokaya',      'kevin.mokaya@example.com',  '0711000005', 'student', 'member',    crypt('password123', gen_salt('bf'))),
  ('CS/0006/2022', 'Mercy Kerubo',      'mercy.kerubo@example.com',  '0711000006', 'student', 'member',    crypt('password123', gen_salt('bf'))),
  ('CS/0007/2022', 'Dennis Omwenga',    'dennis.omwenga@example.com','0711000007', 'student', 'member',    crypt('password123', gen_salt('bf'))),
  ('STF/0001',     'Dr. Grace Nyakundi','grace.nyakundi@example.com','0711000008', 'staff',   'member',    crypt('password123', gen_salt('bf')));

INSERT INTO members (reg_no, full_name, email, phone, member_type, role, is_active, password_hash) VALUES
  ('CS/0008/2020', 'Old Student', 'old.student@example.com', '0711000009', 'student', 'member', false, crypt('password123', gen_salt('bf')));

INSERT INTO loans (book_id, member_id, borrowed_at, due_date, returned_at, renewal_count, status)
SELECT b.id, m.id,
       now() - make_interval(days => v.borrowed_ago),
       CURRENT_DATE - v.due_ago,
       CASE WHEN v.status = 'returned' THEN now() - make_interval(days => v.returned_ago) END,
       v.renewals,
       v.status::loan_status
FROM (VALUES
  ('brian.otieno@example.com',   '9780000000003',  3, -11, NULL, 0, 'active'),
  ('faith.nyaboke@example.com',  '9780000000003',  5,  -9, NULL, 1, 'active'),
  ('faith.nyaboke@example.com',  '9780000000016',  2, -12, NULL, 0, 'active'),
  ('dennis.omwenga@example.com', '9780000000017',  1, -13, NULL, 0, 'active'),
  ('kevin.mokaya@example.com',   '9780000000015', 21,   7, NULL, 0, 'overdue'),
  ('mercy.kerubo@example.com',   '9780000000011', 25,  11, NULL, 0, 'overdue'),
  ('mercy.kerubo@example.com',   '9780000000019', 30,  16,   14, 0, 'returned'),
  ('brian.otieno@example.com',   '9780000000012', 40,  26,   30, 0, 'returned')
) AS v(email, isbn, borrowed_ago, due_ago, returned_ago, renewals, status)
JOIN members m ON m.email = v.email
JOIN books b   ON b.isbn  = v.isbn;

INSERT INTO fines (loan_id, member_id, amount, reason, status, paid_at, mpesa_receipt)
SELECT l.id, l.member_id, v.amount, v.reason::fine_reason, v.status::fine_status,
       CASE WHEN v.status = 'paid' THEN now() - interval '10 days' END,
       v.receipt
FROM (VALUES
  ('kevin.mokaya@example.com', '9780000000015',  70.00, 'overdue', 'unpaid', NULL),
  ('mercy.kerubo@example.com', '9780000000011', 110.00, 'overdue', 'unpaid', NULL),
  ('mercy.kerubo@example.com', '9780000000019',  20.00, 'overdue', 'paid',   'QJK1ABC234')
) AS v(email, isbn, amount, reason, status, receipt)
JOIN members m ON m.email = v.email
JOIN books b   ON b.isbn  = v.isbn
JOIN loans l   ON l.member_id = m.id AND l.book_id = b.id;

INSERT INTO reservations (book_id, member_id, status, expires_at)
SELECT b.id, m.id, v.status::reservation_status,
       CASE WHEN v.status = 'ready' THEN now() + interval '2 days' END
FROM (VALUES
  ('dennis.omwenga@example.com', '9780000000003', 'waiting'),
  ('student2@example.com',       '9780000000003', 'waiting'),
  ('student1@example.com',       '9780000000016', 'ready')
) AS v(email, isbn, status)
JOIN members m ON m.email = v.email
JOIN books b   ON b.isbn  = v.isbn;

INSERT INTO notifications (member_id, channel, subject, message, status, sent_at)
SELECT m.id, v.channel::notification_channel, v.subject, v.message, v.status::notification_status,
       CASE WHEN v.status = 'sent' THEN now() - interval '1 day' END
FROM (VALUES
  ('kevin.mokaya@example.com', 'email', 'Overdue book',   'Your book Computer Networks is overdue. A fine applies.', 'sent'),
  ('mercy.kerubo@example.com', 'sms',   'Overdue book',   'A Grain of Wheat is overdue. Please return it.',          'sent'),
  ('student1@example.com',     'email', 'Book ready',     'Clean Code is ready for pickup.',                         'pending'),
  ('faith.nyaboke@example.com','email', 'Due soon',       'Your loan is due in 3 days.',                             'failed')
) AS v(email, channel, subject, message, status)
JOIN members m ON m.email = v.email;

INSERT INTO mpesa_payments (fine_id, phone, amount, checkout_request_id, status, mpesa_receipt, paid_at)
SELECT f.id, v.phone, f.amount, v.checkout, v.status, v.receipt,
       CASE WHEN v.status = 'successful' THEN now() - interval '10 days' END
FROM (VALUES
  ('mercy.kerubo@example.com', 20.00, '254711000006', 'ws_CO_20261210_0001', 'successful', 'QJK1ABC234'),
  ('kevin.mokaya@example.com', 70.00, '254711000005', 'ws_CO_20261219_0002', 'pending',    NULL)
) AS v(email, amount, phone, checkout, status, receipt)
JOIN members m ON m.email = v.email
JOIN fines f   ON f.member_id = m.id AND f.amount = v.amount;

COMMIT;
