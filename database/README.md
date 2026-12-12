# Kisii University Library Management System — MySQL Database (Group 4)

## Overview
This directory contains the canonical **MySQL 8.0+** relational schema (`schema.sql`) and synthetic test dataset (`seed.sql`) for the **COMP 330 Kisii University Library Management System API**. Every table, column, enum, and constraint maps directly to `library-openapi-spec.yaml` (v1.0.0).

## Entity-Relationship Summary
- **`members`**: Stores students, staff, and librarians (`reg_no`, `email`, `member_type`, `role`, `password_hash`, `is_active`).
- **`categories` & `authors`**: Lookup tables for book classification and authorship.
- **`books` & `book_authors`**: Catalog items (`isbn`, `title`, `total_copies`, `available_copies`, `category_id`) and a many-to-many junction table resolving `authorIds`.
- **`loans`**: Tracks book borrowing lifecycle (`active`, `returned`, `overdue`), `due_date`, `returned_at`, and `renewal_count`.
- **`reservations`**: FIFO queue (`waiting`, `ready`, `fulfilled`, `cancelled`) ordered by `reserved_at` when `available_copies = 0`.
- **`fines` & `mpesa_transactions`**: Monetary penalties (`DECIMAL(10,2)`) tied to loans/members (`unpaid`/`paid`) and Safaricom M-Pesa STK push tracking (`checkout_request_id`, `mpesa_receipt`).
- **`notifications`, `demand_forecasts`, `chat_messages`**: Supports asynchronous email/SMS queues and advisory AI endpoints (`/ai/forecast/demand`, `/ai/chat`).

## Setup & Migration Instructions
1. Ensure **MySQL 8.0+** (InnoDB engine) is running locally.
2. Create the database and tables:
   ```bash
   mysql -u root -p < database/schema.sql