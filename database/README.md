# Database

The canonical relational schema is in [`schema.sql`](schema.sql).

## PostgreSQL setup

Requires PostgreSQL 13 or later.

```bash
createdb kisii_library
psql -d kisii_library -f schema.sql
```

The schema models categories, authors, books and their many-to-many author relationship,
members and authentication roles, loans, reservations, fines, and queued notifications.
Use transactions for copy borrowing/returning, reservation state changes, fine payments,
and any operation that updates multiple related rows.