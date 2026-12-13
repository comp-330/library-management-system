
-- =====================================================
-- COMP 330 LIBRARY MANAGEMENT SYSTEM
-- Database Schema
-- MySQL Server 8.0.46
-- =====================================================

create database if not exists library_management_db;

use library_management_db;


-- 1. CATEGORIES TABLE
create table if not exists categories (
    id int auto_increment primary key,
    name varchar(100) not null unique,
    description text,
    created_at timestamp default current_timestamp
);


-- 2. AUTHORS TABLE
create table if not exists authors (
    id int auto_increment primary key,
    name varchar(150) not null,
    bio text,
    created_at timestamp default current_timestamp
);


-- 3. BOOKS TABLE
create table if not exists books (
    id int auto_increment primary key,
    isbn varchar(20) unique,
    title varchar(255) not null,
    description text,
    publisher varchar(150),
    published_year int,
    category_id int,
    total_copies int not null default 1,
    available_copies int not null default 1,
    created_at timestamp default current_timestamp,

    constraint fk_books_categories
        foreign key (category_id)
        references categories(id),

    constraint chk_total_copies
        check (total_copies >= 0),

    constraint chk_available_copies
        check (available_copies >= 0),

    constraint chk_available_not_more_than_total
        check (available_copies <= total_copies)
);


-- 4. BOOK_AUTHORS TABLE
create table if not exists book_authors (
    book_id int not null,
    author_id int not null,

    primary key (book_id, author_id),

    constraint fk_book_authors_book
        foreign key (book_id)
        references books(id)
        on delete cascade,

    constraint fk_book_authors_author
        foreign key (author_id)
        references authors(id)
        on delete cascade
);


-- 5. MEMBERS TABLE
create table if not exists members (
    id int auto_increment primary key,
    reg_no varchar(30) not null unique,
    full_name varchar(150) not null,
    email varchar(255) not null unique,
    phone varchar(30),
    member_type enum('student', 'staff') not null,
    password_hash varchar(255) not null,
    is_active boolean not null default true,
    created_at timestamp default current_timestamp
);


-- 6. LOANS TABLE
create table if not exists loans (
    id int auto_increment primary key,
    book_id int not null,
    member_id int not null,
    borrowed_at timestamp not null default current_timestamp,
    due_date date not null,
    returned_at timestamp null,
    renewal_count int not null default 0,
    status enum('active', 'returned', 'overdue')
        not null default 'active',
    created_at timestamp default current_timestamp,

    constraint fk_loans_book
        foreign key (book_id)
        references books(id),

    constraint fk_loans_member
        foreign key (member_id)
        references members(id),

    constraint chk_renewal_count
        check (renewal_count >= 0)
);


-- 7. RESERVATIONS TABLE
create table if not exists reservations (
    id int auto_increment primary key,
    book_id int not null,
    member_id int not null,
    reserved_at timestamp not null default current_timestamp,
    expires_at timestamp null,
    status enum('waiting', 'ready', 'fulfilled', 'cancelled')
        not null default 'waiting',
    created_at timestamp default current_timestamp,

    constraint fk_reservations_book
        foreign key (book_id)
        references books(id),

    constraint fk_reservations_member
        foreign key (member_id)
        references members(id)
);


-- 8. FINES TABLE
create table if not exists fines (
    id int auto_increment primary key,
    loan_id int not null,
    member_id int not null,
    amount decimal(10, 2) not null,
    reason enum('overdue', 'damage') not null,
    status enum('unpaid', 'paid') not null default 'unpaid',
    issued_at timestamp not null default current_timestamp,
    paid_at timestamp null,
    mpesa_receipt varchar(100),
    created_at timestamp default current_timestamp,

    constraint fk_fines_loan
        foreign key (loan_id)
        references loans(id),

    constraint fk_fines_member
        foreign key (member_id)
        references members(id),

    constraint chk_fine_amount
        check (amount >= 0)
);


-- 9. NOTIFICATIONS TABLE
create table if not exists notifications (
    id int auto_increment primary key,
    member_id int not null,
    channel enum('email', 'sms') not null,
    subject varchar(200),
    message text not null,
    status enum('pending', 'sent', 'failed')
        not null default 'pending',
    sent_at timestamp null default null,
    created_at timestamp default current_timestamp,

    constraint fk_notifications_member
        foreign key (member_id)
        references members(id)
);



