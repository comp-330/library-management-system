"""Gmail SMTP email delivery and notification persistence."""

from __future__ import annotations

import smtplib
import ssl
from datetime import datetime, timezone
from email.message import EmailMessage
from typing import Any, Mapping

from flask import current_app

from ..api_gateway.gateway_services import page_meta
from ..database import repository as database
from ..errors import APIError


def _member(member_id: int) -> dict[str, Any]:
    """Get the recipient profile required by the email adapter."""

    return database.get_record("members", member_id)


def _require_librarian(payload: Mapping[str, Any]) -> None:
    """Limit outbound notifications to librarian identities."""

    identity = payload.get("_identity")
    if not isinstance(identity, Mapping):
        raise APIError("UNAUTHORIZED", "A valid authenticated identity is required", 401)
    if identity.get("role") != "librarian":
        raise APIError("FORBIDDEN", "Librarian access is required", 403)


def _store_notification(
    payload: Mapping[str, Any],
    channel: str,
) -> dict[str, Any]:
    """Persist successful notification status through the database port."""

    record = {
        "memberId": int(payload["memberId"]),
        "channel": channel,
        "message": str(payload["message"]),
        "status": "sent",
        "sentAt": datetime.now(timezone.utc).isoformat(),
    }
    if payload.get("subject") is not None:
        record["subject"] = payload["subject"]
    return database.create_record("notifications", record)


def _send_email(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Deliver an email for an authorized public or internal caller."""

    member = _member(int(payload["memberId"]))
    recipient = member.get("email")
    if not recipient:
        raise APIError("BAD_REQUEST", "Member has no email address", 400)
    message_body = str(payload.get("message", "")).strip()
    if not message_body:
        raise APIError("BAD_REQUEST", "message is required", 400)

    username = current_app.config.get("GMAIL_SMTP_USERNAME")
    password = current_app.config.get("GMAIL_SMTP_PASSWORD")
    sender = current_app.config.get("GMAIL_FROM_EMAIL") or username
    if not username or not password or not sender:
        raise APIError("SERVICE_UNAVAILABLE", "Gmail SMTP is not configured", 503)

    email = EmailMessage()
    email["Subject"] = str(payload.get("subject") or "Library notification")
    email["From"] = str(sender)
    email["To"] = str(recipient)
    email.set_content(message_body)

    host = str(current_app.config.get("GMAIL_SMTP_HOST", "smtp.gmail.com"))
    port = int(current_app.config.get("GMAIL_SMTP_PORT", 587))
    timeout = float(current_app.config.get("GMAIL_SMTP_TIMEOUT", 15))
    try:
        with smtplib.SMTP(host, port, timeout=timeout) as smtp:
            smtp.ehlo()
            smtp.starttls(context=ssl.create_default_context())
            smtp.ehlo()
            smtp.login(str(username), str(password))
            smtp.send_message(email)
    except (OSError, smtplib.SMTPException):
        current_app.logger.exception("Gmail SMTP delivery failed")
        raise APIError("SERVICE_UNAVAILABLE", "Email delivery failed", 503)

    return _store_notification(payload, "email")


def send_notification(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Send an email notification; reject SMS until an SMS provider is selected."""

    channel = payload.get("channel")
    if channel not in {"email", "sms"}:
        raise APIError("BAD_REQUEST", "channel must be email or sms", 400)
    _require_librarian(payload)
    if channel == "sms":
        return send_sms_notification(payload)
    return _send_email(payload)


def send_email_notification(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Send an email through Gmail SMTP and record successful delivery."""

    _require_librarian(payload)
    return _send_email(payload)


def send_sms_notification(_payload: Mapping[str, Any]) -> dict[str, Any]:
    """Return an explicit unavailable error because Gmail SMTP cannot send SMS."""

    raise APIError(
        "SERVICE_UNAVAILABLE",
        "SMS delivery is not configured; Gmail SMTP supports email only",
        503,
    )


def send_system_notification(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Send a scheduled system notification without fabricating a user identity."""

    channel = payload.get("channel")
    if channel == "email":
        return _send_email(payload)
    if channel == "sms":
        return send_sms_notification(payload)
    raise APIError("BAD_REQUEST", "channel must be email or sms", 400)


def list_notifications(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Return a paginated notification list visible to the authenticated caller."""

    identity = payload.get("_identity")
    if not isinstance(identity, Mapping):
        raise APIError("UNAUTHORIZED", "A valid authenticated identity is required", 401)
    filters = {}
    if identity.get("role") != "librarian":
        filters["memberId"] = int(identity["memberId"])
    elif payload.get("memberId") is not None:
        filters["memberId"] = int(payload["memberId"])
    records = database.list_records("notifications", filters)
    pagination = payload.get("_pagination", {})
    page = int(pagination.get("page", 1))
    limit = int(pagination.get("limit", 20))
    offset = int(pagination.get("offset", (page - 1) * limit))
    return {
        "data": records[offset : offset + limit],
        "meta": page_meta(page, limit, len(records)),
    }
