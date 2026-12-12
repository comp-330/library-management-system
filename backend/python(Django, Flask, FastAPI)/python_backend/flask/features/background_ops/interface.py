"""Function contract for scheduled library operations."""

from __future__ import annotations

from datetime import date
from typing import Protocol


class BackgroundOperationsInterface(Protocol):
    """Scheduled operations an external scheduler may invoke."""

    def issue_overdue_fines(self, as_of: date | None = None) -> dict[str, int]:
        """Mark overdue loans and create or update their unpaid fines."""

    def send_due_date_reminders(self, as_of: date | None = None) -> dict[str, int]:
        """Send due-date reminders through the notifications feature."""

    def run_daily_jobs(self, as_of: date | None = None) -> dict[str, dict[str, int]]:
        """Run all configured daily library jobs."""


PROVIDES = ("issue_overdue_fines", "send_due_date_reminders", "run_daily_jobs")
REQUIRES = (
    "database.repository list/get/create/update/transaction operations",
    "notifications.gmail_smtp.send_system_notification",
    "external scheduler invocation",
)
