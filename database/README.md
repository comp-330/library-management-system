# Library Management System – Database

## 1. Overview

This directory contains the database schema for the Kisii University Library Management System.

The database is built using MySQL 8.0 and is designed to support the library's core operations, including book management, authors, categories, borrowing, reservations, fines, and notifications.

## 2. Database Information

- **Database name:** `library_management_db`
- **Database engine:** MySQL
- **Version:** MySQL 8.0
- **Schema file:** `schema.sql`

## 3. Database Tables

The database currently contains nine tables:

| Table | Description |
|---|---|
| categories | Stores book categories |
| authors | Stores author information |
| books | Stores book records |
| book_authors | Connects books with authors |
| members | Stores library member information |
| loans | Records borrowed books |
| reservations | Records book reservations |
| fines | Stores member fines |
| notifications | Stores email and SMS notifications |

## 4. Relationships

- A category can contain many books.
- A book can have multiple authors.
- An author can write multiple books.
- A member can have multiple loans.
- A member can have multiple reservations.
- A loan can have associated fines.
- A member can have multiple fines.
- A member can receive multiple notifications.

## 5. Creating the Database

1. Install MySQL 8.0 or a compatible version.
2. Open MySQL Workbench.
3. Open `schema.sql`.
4. Execute the SQL script.
5. Confirm that all nine tables have been created.

The script creates the database if it does not already exist.

## 6. Sample Data

The development database currently contains synthetic sample records for:

- Four categories.
- Four authors.
- Four books.
- Four book-author relationships.

No real library member information is included in the sample records.

## 7. Important Notes

- Do not commit database passwords, credentials, or connection strings.
- Do not use real member information in development seed data.
- Password hashing and authentication implementation should be agreed upon with the backend team.
- Changes to shared database structures should be coordinated with the backend team.
- The `schema.sql` file defines the database structure; sample records were entered separately.

## 8. Future Improvements

- Add a dedicated seed script when development data requirements are agreed upon.
- Introduce database migrations.
- Document environment configuration.
- Test database backup and restoration procedures.
