"""Function contract for notification operations provided to other features."""

from __future__ import annotations

from typing import Any, Mapping, Protocol


class NotificationsInterface(Protocol):
    """Notification functions consumed by the gateway and scheduled jobs."""

    def list_notifications(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """List notifications visible to the authenticated member."""

    def send_notification(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Send an email or SMS notification."""

    def send_email_notification(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Send an email notification."""

    def send_sms_notification(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Send an SMS notification."""

    def send_system_notification(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Send a notification requested by a trusted internal job."""


PROVIDES = (
    "list_notifications",
    "send_notification",
    "send_email_notification",
    "send_sms_notification",
    "send_system_notification",
)
REQUIRES = (
    "database.repository.get_record",
    "database.repository.list_records",
    "database.repository.create_record",
    "Gmail SMTP host, username, and Google App Password",
    "No SMS provider (SMS operations return 503)",
)
