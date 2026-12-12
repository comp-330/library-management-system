"""Scheduled library jobs implemented through feature and repository interfaces.

An external scheduler should call ``run_daily_jobs``. No scheduler, database
connection, or background worker is started by importing this module.
"""

from __future__ import annotations

from datetime import date, datetime, timezone
from typing import Any

from flask import current_app

from ..database import repository as database
from ..notifications import gmail_smtp as notifications


def _as_date(value: Any) -> date:
    """Convert repository date values to a date or fail explicitly."""

    if isinstance(value, datetime):
        return value.date()
    if isinstance(value, date):
        return value
    return date.fromisoformat(str(value)[:10])


def issue_overdue_fines(as_of: date | None = None) -> dict[str, int]:
    """Mark overdue loans and create or update one unpaid fine per loan."""

    today = as_of or date.today()
    fine_per_day = float(current_app.config.get("FINE_PER_DAY", 10))
    changed_loans = 0
    created_fines = 0
    updated_fines = 0
    for loan in database.list_records("loans"):
        if loan.get("status") not in {"active", "overdue"}:
            continue
        due_date = _as_date(loan["dueDate"])
        days_overdue = (today - due_date).days
        if days_overdue <= 0:
            continue
        loan_id = int(loan["id"])
        amount = round(days_overdue * fine_per_day, 2)
        with database.transaction():
            if loan.get("status") != "overdue":
                database.update_record("loans", loan_id, {"status": "overdue"})
                changed_loans += 1
            fines = database.list_records("fines", {"loanId": loan_id})
            unpaid = [fine for fine in fines if fine.get("status") == "unpaid"]
            if unpaid:
                database.update_record("fines", int(unpaid[0]["id"]), {"amount": amount})
                updated_fines += 1
            elif not fines:
                database.create_record(
                    "fines",
                    {
                        "loanId": loan_id,
                        "memberId": int(loan["memberId"]),
                        "amount": amount,
                        "reason": "overdue",
                        "status": "unpaid",
                        "issuedAt": datetime.now(timezone.utc).isoformat(),
                        "paidAt": None,
                        "mpesaReceipt": None,
                    },
                )
                created_fines += 1
    return {
        "overdueLoansUpdated": changed_loans,
        "finesCreated": created_fines,
        "finesUpdated": updated_fines,
    }


def send_due_date_reminders(as_of: date | None = None) -> dict[str, int]:
    """Send an idempotent email/SMS reminder for loans due within the configured window."""

    today = as_of or date.today()
    reminder_days = int(current_app.config.get("DUE_DATE_REMINDER_DAYS", 2))
    sent = 0
    skipped_without_contact = 0
    for loan in database.list_records("loans"):
        if loan.get("status") != "active":
            continue
        due_date = _as_date(loan["dueDate"])
        days_remaining = (due_date - today).days
        if days_remaining < 0 or days_remaining > reminder_days:
            continue
        member_id = int(loan["memberId"])
        member = database.get_record("members", member_id)
        book = database.get_record("books", int(loan["bookId"]))
        message = (
            f'Reminder: "{book.get("title", "your borrowed book")}" '
            f"is due on {due_date.isoformat()}."
        )
        if not member.get("email"):
            skipped_without_contact += 1
            current_app.logger.warning(
                "Skipped due-date reminder for loan %s: member has no email address",
                loan["id"],
            )
            continue
        channel = "email"
        existing = database.list_records(
            "notifications",
            {"memberId": member_id, "channel": channel, "message": message},
        )
        if existing:
            continue
        payload = {
            "memberId": member_id,
            "channel": channel,
            "message": message,
            "subject": "Library loan due date reminder",
        }
        notifications.send_system_notification(payload)
        sent += 1
    return {"remindersSent": sent, "skippedWithoutContact": skipped_without_contact}


def run_daily_jobs(as_of: date | None = None) -> dict[str, dict[str, int]]:
    """Run overdue fine updates and due-date reminders for an external scheduler."""

    return {
        "overdueFines": issue_overdue_fines(as_of),
        "dueDateReminders": send_due_date_reminders(as_of),
    }