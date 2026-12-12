"""Core library services exposed to the API gateway.

These functions contain domain rules and use only the database interface
ports. They do not import an ORM, open a connection, or store runtime state.
"""

from __future__ import annotations

from datetime import date, datetime, timedelta, timezone
import re
from typing import Any, Mapping

from flask import current_app

from ..api_gateway.gateway_services import page_meta, parse_sort
from ..database import repository as database
from ..errors import APIError
from ..external_integrations.student_registry import verify_student_enrollment


def _identity(payload: Mapping[str, Any]) -> Mapping[str, Any]:
    """Return the identity attached by gateway token validation."""

    identity = payload.get("_identity")
    if not isinstance(identity, Mapping):
        raise APIError("UNAUTHORIZED", "A valid authenticated identity is required", 401)
    return identity


def _require_librarian(payload: Mapping[str, Any]) -> Mapping[str, Any]:
    """Reject non-librarian identities for librarian-only operations."""

    identity = _identity(payload)
    if identity.get("role") != "librarian":
        raise APIError("FORBIDDEN", "Librarian access is required", 403)
    return identity


def _require_owner_or_librarian(payload: Mapping[str, Any], member_id: int) -> None:
    """Ensure a member only accesses their own record unless librarian."""

    identity = _identity(payload)
    if identity.get("role") != "librarian" and identity.get("memberId") != member_id:
        raise APIError("FORBIDDEN", "You may only access your own member data", 403)


def _page(records: list[dict[str, Any]], payload: Mapping[str, Any]) -> dict[str, Any]:
    """Apply validated paging and return the shared data/meta envelope."""

    pagination = payload.get("_pagination", {})
    page = int(pagination.get("page", 1))
    limit = int(pagination.get("limit", 20))
    offset = int(pagination.get("offset", (page - 1) * limit))
    return {
        "data": records[offset : offset + limit],
        "meta": page_meta(page, limit, len(records)),
    }


def _sort_records(
    records: list[dict[str, Any]],
    sort_value: str | None,
    allowed_fields: set[str],
) -> list[dict[str, Any]]:
    """Apply a validated field sort when a list endpoint supplied sort."""

    parsed = parse_sort(sort_value, allowed_fields)
    if parsed is None:
        return records
    descending = parsed.startswith("-")
    field = parsed[1:] if descending else parsed
    return sorted(records, key=lambda row: (row.get(field) is None, row.get(field)), reverse=descending)


def _require_fields(payload: Mapping[str, Any], fields: tuple[str, ...]) -> None:
    """Defensively validate required service inputs, independent of HTTP routes."""

    missing = [field for field in fields if payload.get(field) is None]
    if missing:
        raise APIError("BAD_REQUEST", f"Missing required field: {', '.join(missing)}", 400)


def _integer(value: Any, field: str, *, minimum: int | None = None) -> int:
    """Convert an integer-like query value and reject booleans or invalid ranges."""

    if isinstance(value, bool):
        raise APIError("BAD_REQUEST", f"{field} must be an integer", 400)
    try:
        result = int(value)
    except (TypeError, ValueError):
        raise APIError("BAD_REQUEST", f"{field} must be an integer", 400)
    if isinstance(value, float) and not value.is_integer():
        raise APIError("BAD_REQUEST", f"{field} must be an integer", 400)
    if minimum is not None and result < minimum:
        raise APIError("BAD_REQUEST", f"{field} must be at least {minimum}", 400)
    return result


def _book_values(
    payload: Mapping[str, Any],
    existing: Mapping[str, Any] | None = None,
) -> dict[str, Any]:
    """Validate writable book properties and preserve the available-copy invariant."""

    _require_fields(payload, ("title",))
    title = payload["title"]
    if not isinstance(title, str) or not title.strip() or len(title) > 255:
        raise APIError("BAD_REQUEST", "title must be a non-empty string of at most 255 characters", 400)

    values = {
        key: payload[key]
        for key in ("isbn", "title", "description", "publisher", "publishedYear", "categoryId")
        if key in payload
    }
    values["title"] = title.strip()
    for field, maximum in (("isbn", 20), ("publisher", 150)):
        if field in values and (
            not isinstance(values[field], str) or len(values[field]) > maximum
        ):
            raise APIError("BAD_REQUEST", f"{field} must be a string of at most {maximum} characters", 400)
    if "description" in values and not isinstance(values["description"], str):
        raise APIError("BAD_REQUEST", "description must be a string", 400)
    if "publishedYear" in values and (
        isinstance(values["publishedYear"], bool)
        or not isinstance(values["publishedYear"], int)
    ):
        raise APIError("BAD_REQUEST", "publishedYear must be an integer", 400)

    category_id = values.get("categoryId")
    if category_id is not None:
        category_id = _integer(category_id, "categoryId", minimum=1)
        database.get_record("categories", category_id)
        values["categoryId"] = category_id

    author_ids = payload.get(
        "authorIds",
        existing.get("authorIds", []) if existing is not None else [],
    )
    if not isinstance(author_ids, list):
        raise APIError("BAD_REQUEST", "authorIds must be an array of integers", 400)
    normalized_author_ids = [
        _integer(author_id, "authorIds item", minimum=1)
        for author_id in author_ids
    ]
    for author_id in normalized_author_ids:
        database.get_record("authors", author_id)
    values["authorIds"] = normalized_author_ids

    copies_value = payload.get(
        "totalCopies",
        existing.get("totalCopies", 1) if existing is not None else 1,
    )
    total_copies = _integer(copies_value, "totalCopies", minimum=0)
    already_loaned = 0
    if existing is not None:
        already_loaned = int(existing.get("totalCopies", 0)) - int(
            existing.get("availableCopies", 0)
        )
    if total_copies < already_loaned:
        raise APIError("CONFLICT", "totalCopies cannot be less than the number currently loaned", 409)
    values["totalCopies"] = total_copies
    values["availableCopies"] = total_copies - already_loaned
    return values


def _public_member(member: Mapping[str, Any]) -> dict[str, Any]:
    """Remove password credentials and internal repository-only fields."""

    return {
        key: value
        for key, value in member.items()
        if key not in {"password", "passwordHash", "password_hash", "role"}
    }


def _list(resource: str, payload: Mapping[str, Any], *, librarian_only: bool = False):
    """Return filtered, paginated records, applying member ownership."""

    if librarian_only:
        _require_librarian(payload)
    filters = {
        key: value
        for key, value in payload.items()
        if key in {"memberId", "status", "categoryId", "q"}
    }
    for field in ("memberId", "categoryId"):
        if field in filters:
            filters[field] = _integer(filters[field], field, minimum=1)
    identity = payload.get("_identity")
    if identity is None and resource not in {"categories", "authors"}:
        identity = _identity(payload)
    if (
        identity is not None
        and identity.get("role") != "librarian"
        and resource in {"loans", "reservations", "fines", "notifications"}
    ):
        filters["memberId"] = identity.get("memberId")
    rows = database.list_records(resource, filters)
    query = str(payload.get("q", "")).casefold().strip()
    if query and resource == "books":
        rows = [
            row for row in rows
            if query in " ".join(
                str(row.get(key, ""))
                for key in ("title", "isbn", "description", "publisher", "authorNames")
            ).casefold()
        ]
    sort_fields = {
        "books": {"title", "isbn", "publishedYear", "availableCopies"},
        "members": {"fullName", "regNo", "email"},
        "loans": {"borrowedAt", "dueDate", "status"},
        "reservations": {"reservedAt", "expiresAt", "status"},
        "fines": {"amount", "issuedAt", "status"},
        "notifications": {"sentAt", "status", "channel"},
        "authors": {"name"},
    }
    rows = _sort_records(rows, payload.get("sort"), sort_fields.get(resource, set()))
    if resource == "members":
        rows = [_public_member(row) for row in rows]
    return _page(rows, payload)


def _get_owned(resource: str, record_id: int, payload: Mapping[str, Any]) -> dict[str, Any]:
    """Fetch a record and enforce its member ownership when applicable."""

    row = database.get_record(resource, record_id)
    if resource in {"loans", "reservations", "fines", "notifications"}:
        _require_owner_or_librarian(payload, int(row["memberId"]))
    if resource == "members":
        _require_owner_or_librarian(payload, int(row["id"]))
        return _public_member(row)
    return row


def list_books(payload: Mapping[str, Any]) -> dict[str, Any]:
    """List or search books with optional category filter, sort, and pagination."""

    return _list("books", payload)


def create_book(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Create a catalog book after librarian authorization and reference checks."""

    _require_librarian(payload)
    return database.create_record("books", _book_values(payload))


def get_book(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Return a single book identified by bookId."""

    return database.get_record("books", int(payload["bookId"]))


def replace_book(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Replace all writable book fields after librarian authorization."""

    _require_librarian(payload)
    book_id = int(payload["bookId"])
    existing = database.get_record("books", book_id)
    return database.update_record("books", book_id, _book_values(payload, existing))


def update_book(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Apply supplied book fields while preserving fields that were omitted."""

    _require_librarian(payload)
    book_id = int(payload["bookId"])
    existing = database.get_record("books", book_id)
    body = {
        key: value
        for key, value in payload.items()
        if key in {
            "isbn", "title", "description", "publisher",
            "publishedYear", "categoryId", "authorIds", "totalCopies",
        }
    }
    if not body:
        raise APIError("BAD_REQUEST", "At least one book field must be provided", 400)
    values = _book_values({**existing, **body}, existing)
    return database.update_record("books", book_id, values)


def delete_book(payload: Mapping[str, Any]) -> None:
    """Delete a book unless it has an active loan or reservation."""

    _require_librarian(payload)
    book_id = int(payload["bookId"])
    database.get_record("books", book_id)
    book_loans = database.list_records("loans", {"bookId": book_id})
    if any(loan.get("status") in {"active", "overdue"} for loan in book_loans):
        raise APIError("CONFLICT", "A book with active loans cannot be deleted", 409)
    if database.list_records("reservations", {"bookId": book_id, "status": "waiting"}):
        raise APIError("CONFLICT", "A reserved book cannot be deleted", 409)
    database.delete_record("books", book_id)
    return None


def list_members(payload: Mapping[str, Any]) -> dict[str, Any]:
    """List member profiles for librarians only."""

    return _list("members", payload, librarian_only=True)


def register_member(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Register a member after verifying uniqueness and student enrollment."""

    _require_fields(payload, ("regNo", "fullName", "email"))
    for field, maximum in (("regNo", 30), ("fullName", 150), ("email", 254)):
        value = payload[field]
        if not isinstance(value, str) or not value.strip() or len(value) > maximum:
            raise APIError("BAD_REQUEST", f"{field} must be a non-empty string of at most {maximum} characters", 400)
    if not re.fullmatch(r"[^@\s]+@[^@\s]+\.[^@\s]+", payload["email"]):
        raise APIError("BAD_REQUEST", "email must be a valid email address", 400)
    if payload.get("phone") is not None and not isinstance(payload["phone"], str):
        raise APIError("BAD_REQUEST", "phone must be a string", 400)
    reg_no = str(payload["regNo"]).strip()
    if database.list_records("members", {"regNo": reg_no}):
        raise APIError("CONFLICT", "A member with this registration number already exists", 409)
    if database.list_records("members", {"email": str(payload["email"]).lower()}):
        raise APIError("CONFLICT", "A member with this email already exists", 409)
    member_type = payload.get("memberType", "student")
    if member_type not in {"student", "staff"}:
        raise APIError("BAD_REQUEST", "memberType must be student or staff", 400)
    if member_type == "student":
        verification = verify_student_enrollment(reg_no)
        if not verification.get("enrolled"):
            raise APIError("BAD_REQUEST", "Student enrollment could not be verified", 400)
    values = {
        "regNo": reg_no,
        "fullName": str(payload["fullName"]).strip(),
        "email": str(payload["email"]).strip().lower(),
        "phone": payload.get("phone"),
        "memberType": member_type,
        "isActive": True,
    }
    password = payload.get("password")
    if password:
        if not isinstance(password, str):
            raise APIError("BAD_REQUEST", "password must be a string", 400)
        from werkzeug.security import generate_password_hash

        values["passwordHash"] = generate_password_hash(str(password))
    return _public_member(database.create_record("members", values))


def get_member(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Return a member profile to that member or to a librarian."""

    return _get_owned("members", int(payload["memberId"]), payload)


def update_member(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Update an owner's or librarian's permitted member profile fields."""

    member_id = int(payload["memberId"])
    _require_owner_or_librarian(payload, member_id)
    changes = {
        key: value for key, value in payload.items()
        if key in {"fullName", "email", "phone"}
    }
    if not changes:
        raise APIError("BAD_REQUEST", "No editable member fields were supplied", 400)
    return _public_member(database.update_record("members", member_id, changes))


def deactivate_member(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Deactivate a member profile; this operation is reserved for librarians."""

    _require_librarian(payload)
    return _public_member(database.update_record("members", int(payload["memberId"]), {"isActive": False}))


def list_loans(payload: Mapping[str, Any]) -> dict[str, Any]:
    """List loans while restricting member identities to their own records."""

    return _list("loans", payload)


def borrow_book(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Create an active loan, decrement availability, and set its due date."""

    identity = _identity(payload)
    _require_fields(payload, ("bookId", "memberId"))
    member_id = int(payload["memberId"])
    if identity.get("role") != "librarian" and identity.get("memberId") != member_id:
        raise APIError("FORBIDDEN", "Members may only borrow books for themselves", 403)
    book_id = int(payload["bookId"])
    with database.transaction():
        book = database.get_record("books", book_id)
        member = database.get_record("members", member_id)
        if not member.get("isActive", True):
            raise APIError("CONFLICT", "Inactive members cannot borrow books", 409)
        unpaid = database.list_records("fines", {"memberId": member_id, "status": "unpaid"})
        if unpaid:
            raise APIError("CONFLICT", "Member has unpaid fines and cannot borrow", 409)
        if int(book.get("availableCopies", 0)) < 1:
            raise APIError("CONFLICT", "No copies are currently available", 409)
        loan_days = int(current_app.config.get("LOAN_PERIOD_DAYS", 14))
        borrowed_at = datetime.now(timezone.utc)
        loan = database.create_record(
            "loans",
            {
                "bookId": book_id,
                "memberId": member_id,
                "borrowedAt": borrowed_at.isoformat(),
                "dueDate": (borrowed_at.date() + timedelta(days=loan_days)).isoformat(),
                "returnedAt": None,
                "renewalCount": 0,
                "status": "active",
            },
        )
        database.update_record(
            "books",
            book_id,
            {"availableCopies": int(book.get("availableCopies", 0)) - 1},
        )
    return loan


def get_loan(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Fetch a loan by ID and enforce member ownership."""

    return _get_owned("loans", int(payload["loanId"]), payload)


def return_loan(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Close an active loan, restore book availability, and issue overdue fine."""

    loan_id = int(payload["loanId"])
    loan = _get_owned("loans", loan_id, payload)
    if loan["status"] == "returned":
        raise APIError("CONFLICT", "This loan has already been returned", 409)
    now = datetime.now(timezone.utc)
    due_date = date.fromisoformat(str(loan["dueDate"])[:10])
    overdue_days = max((now.date() - due_date).days, 0)
    with database.transaction():
        updated = database.update_record(
            "loans",
            loan_id,
            {"status": "returned", "returnedAt": now.isoformat()},
        )
        book = database.get_record("books", int(loan["bookId"]))
        database.update_record(
            "books",
            int(loan["bookId"]),
            {"availableCopies": int(book.get("availableCopies", 0)) + 1},
        )
        if overdue_days:
            rate = float(current_app.config.get("FINE_PER_DAY", 10))
            amount = round(overdue_days * rate, 2)
            existing = database.list_records("fines", {"loanId": loan_id, "status": "unpaid"})
            if not existing:
                database.create_record(
                    "fines",
                    {
                        "loanId": loan_id,
                        "memberId": int(loan["memberId"]),
                        "amount": amount,
                        "reason": "overdue",
                        "status": "unpaid",
                        "issuedAt": now.isoformat(),
                        "paidAt": None,
                        "mpesaReceipt": None,
                    },
                )
    return updated


def renew_loan(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Extend an active loan if renewal limits and reservation rules allow it."""

    loan_id = int(payload["loanId"])
    loan = _get_owned("loans", loan_id, payload)
    if loan.get("status") != "active":
        raise APIError("CONFLICT", "Only active loans can be renewed", 409)
    max_renewals = int(current_app.config.get("MAX_LOAN_RENEWALS", 2))
    if int(loan.get("renewalCount", 0)) >= max_renewals:
        raise APIError("CONFLICT", "The loan renewal limit has been reached", 409)
    reservations = database.list_records(
        "reservations",
        {"bookId": int(loan["bookId"]), "status": "waiting"},
    )
    if any(int(row["memberId"]) != int(loan["memberId"]) for row in reservations):
        raise APIError("CONFLICT", "Another member is waiting for this book", 409)
    due_date = date.fromisoformat(str(loan["dueDate"])[:10])
    new_due = due_date + timedelta(days=int(current_app.config.get("LOAN_PERIOD_DAYS", 14)))
    return database.update_record(
        "loans",
        loan_id,
        {"dueDate": new_due.isoformat(), "renewalCount": int(loan.get("renewalCount", 0)) + 1},
    )


def list_reservations(payload: Mapping[str, Any]) -> dict[str, Any]:
    """List reservations, limiting member users to their own queue entries."""

    return _list("reservations", payload)


def create_reservation(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Create a reservation with waiting/ready status based on availability."""

    identity = _identity(payload)
    _require_fields(payload, ("bookId", "memberId"))
    member_id = int(payload["memberId"])
    if identity.get("role") != "librarian" and identity.get("memberId") != member_id:
        raise APIError("FORBIDDEN", "Members may only reserve books for themselves", 403)
    book_id = int(payload["bookId"])
    with database.transaction():
        book = database.get_record("books", book_id)
        member = database.get_record("members", member_id)
        if not member.get("isActive", True):
            raise APIError("CONFLICT", "Inactive members cannot reserve books", 409)
        duplicate = database.list_records(
            "reservations",
            {"bookId": book_id, "memberId": member_id, "status": "waiting"},
        )
        if duplicate:
            raise APIError("CONFLICT", "Member already has a reservation for this book", 409)
        reserved_at = datetime.now(timezone.utc)
        is_available = int(book.get("availableCopies", 0)) > 0
        return database.create_record(
            "reservations",
            {
                "bookId": book_id,
                "memberId": member_id,
                "reservedAt": reserved_at.isoformat(),
                "expiresAt": (reserved_at + timedelta(days=7)).isoformat() if is_available else None,
                "status": "ready" if is_available else "waiting",
            },
        )


def get_reservation(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Fetch a reservation and enforce member ownership."""

    return _get_owned("reservations", int(payload["reservationId"]), payload)


def cancel_reservation(payload: Mapping[str, Any]) -> None:
    """Cancel a waiting or ready reservation; completed entries cannot be cancelled."""

    reservation_id = int(payload["reservationId"])
    reservation = _get_owned("reservations", reservation_id, payload)
    if reservation.get("status") in {"fulfilled", "cancelled"}:
        raise APIError("CONFLICT", "This reservation cannot be cancelled", 409)
    database.update_record("reservations", reservation_id, {"status": "cancelled"})
    return None


def list_fines(payload: Mapping[str, Any]) -> dict[str, Any]:
    """List fines, restricting member accounts to their own fines."""

    return _list("fines", payload)


def get_fine(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Fetch a fine by ID while enforcing member ownership."""

    return _get_owned("fines", int(payload["fineId"]), payload)


def calculate_fine(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Calculate overdue days and amount for a loan without issuing a duplicate."""

    _require_fields(payload, ("loanId",))
    loan_id = int(payload["loanId"])
    loan = _get_owned("loans", loan_id, payload)
    due_date = date.fromisoformat(str(loan["dueDate"])[:10])
    days_overdue = max((date.today() - due_date).days, 0)
    return {
        "loanId": loan_id,
        "daysOverdue": days_overdue,
        "amount": round(days_overdue * float(current_app.config.get("FINE_PER_DAY", 10)), 2),
    }


def mark_fine_paid(fine_id: int, receipt: str | None) -> dict[str, Any]:
    """Mark a fine paid after a confirmed payment callback."""

    fine = database.get_record("fines", fine_id)
    if fine.get("status") == "paid":
        if receipt is None or fine.get("mpesaReceipt") == receipt:
            return fine
        raise APIError("CONFLICT", "Fine has already been paid", 409)
    return database.update_record(
        "fines",
        fine_id,
        {
            "status": "paid",
            "paidAt": datetime.now(timezone.utc).isoformat(),
            "mpesaReceipt": receipt,
        },
    )


def pay_fine(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Record a fine payment using an M-Pesa receipt provided by the caller."""

    fine_id = int(payload["fineId"])
    fine = _get_owned("fines", fine_id, payload)
    if fine.get("status") == "paid":
        raise APIError("CONFLICT", "Fine has already been paid", 409)
    receipt = payload.get("mpesaReceipt")
    return mark_fine_paid(fine_id, str(receipt) if receipt else None)


def list_categories(_payload: Mapping[str, Any] | None = None) -> list[dict[str, Any]]:
    """Return all categories; the OpenAPI contract defines an unpaged array."""

    return database.list_records("categories")


def create_category(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Create a category after checking its required name and duplicates."""

    _require_librarian(payload)
    _require_fields(payload, ("name",))
    name = str(payload["name"]).strip()
    if database.list_records("categories", {"name": name}):
        raise APIError("CONFLICT", "A category with this name already exists", 409)
    return database.create_record(
        "categories",
        {"name": name, "description": payload.get("description")},
    )


def get_category(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Return a category by its integer ID."""

    return database.get_record("categories", int(payload["categoryId"]))


def list_authors(payload: Mapping[str, Any]) -> dict[str, Any]:
    """List authors with pagination."""

    return _list("authors", payload)


def create_author(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Create an author after checking its required name."""

    _require_librarian(payload)
    _require_fields(payload, ("name",))
    name = str(payload["name"]).strip()
    if database.list_records("authors", {"name": name}):
        raise APIError("CONFLICT", "An author with this name already exists", 409)
    return database.create_record("authors", {"name": name, "bio": payload.get("bio")})


def get_author(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Return an author by integer ID."""

    return database.get_record("authors", int(payload["authorId"]))


def list_notifications(payload: Mapping[str, Any]) -> dict[str, Any]:
    """List notifications for the authenticated member or librarian."""

    return _list("notifications", payload)


def prepare_fine_payment(fine_id: int) -> dict[str, Any]:
    """Return an unpaid fine after checking existence for the payment adapter."""

    fine = database.get_record("fines", fine_id)
    if fine.get("status") == "paid":
        raise APIError("CONFLICT", "Fine has already been paid", 409)
    return fine
