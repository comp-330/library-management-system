"""Safaricom Daraja sandbox STK Push adapter and internal callback route."""

from __future__ import annotations

import base64
import hmac
import re
from datetime import datetime
from typing import Any, Mapping
from urllib.parse import parse_qsl, urlencode, urlsplit, urlunsplit

import requests
from flask import Flask, current_app, jsonify, request

from ..core_library.library_services import mark_fine_paid, prepare_fine_payment
from ..database import repository as database
from ..errors import APIError


SANDBOX_BASE_URL = "https://sandbox.safaricom.co.ke"


def _config(name: str) -> str:
    """Read one required M-Pesa setting and raise a service error if absent."""

    value = current_app.config.get(name)
    if not value:
        raise APIError("SERVICE_UNAVAILABLE", f"M-Pesa setting {name} is not configured", 503)
    return str(value)


def _normalize_phone(phone: Any) -> str:
    """Normalize common Kenyan mobile formats to Daraja's 2547XXXXXXXX form."""

    digits = re.sub(r"\D", "", str(phone or ""))
    if digits.startswith("0") and len(digits) == 10:
        digits = "254" + digits[1:]
    elif digits.startswith("7") and len(digits) == 9:
        digits = "254" + digits
    elif digits.startswith("1") and len(digits) == 9:
        digits = "254" + digits
    if not re.fullmatch(r"254[17]\d{8}", digits):
        raise APIError("BAD_REQUEST", "phone must be a valid Kenyan mobile number", 400)
    return digits


def _callback_url() -> str:
    """Validate the public callback URL and append its optional shared token."""

    callback_url = _config("MPESA_CALLBACK_URL")
    parsed = urlsplit(callback_url)
    if parsed.scheme != "https" or not parsed.netloc:
        raise APIError("SERVICE_UNAVAILABLE", "MPESA_CALLBACK_URL must use public HTTPS", 503)
    if parsed.path.rstrip("/") != "/internal/payments/mpesa/callback":
        raise APIError(
            "SERVICE_UNAVAILABLE",
            "MPESA_CALLBACK_URL must include /internal/payments/mpesa/callback",
            503,
        )

    callback_token = current_app.config.get("MPESA_CALLBACK_TOKEN")
    if not callback_token:
        return callback_url
    query = [(key, value) for key, value in parse_qsl(parsed.query) if key != "token"]
    query.append(("token", str(callback_token)))
    return urlunsplit(parsed._replace(query=urlencode(query)))


def _safe_daraja_error(
    response: requests.Response,
    sensitive_values: tuple[Any, ...],
) -> tuple[str, str]:
    """Extract short provider diagnostics while redacting request credentials and phone data."""

    try:
        body = response.json()
    except ValueError:
        body = {}
    if not isinstance(body, Mapping):
        body = {}

    code = body.get("errorCode") or body.get("error_code") or body.get("code") or "unknown"
    message = (
        body.get("errorMessage")
        or body.get("error_message")
        or body.get("message")
        or "No provider detail"
    )
    safe_message = str(message)
    for sensitive_value in sensitive_values:
        if sensitive_value:
            safe_message = safe_message.replace(str(sensitive_value), "[redacted]")
    return str(code), safe_message[:300]


def _request_access_token() -> str:
    """Request a short-lived Daraja OAuth access token."""

    key = _config("MPESA_CONSUMER_KEY")
    secret = _config("MPESA_CONSUMER_SECRET")
    base_url = str(current_app.config.get("MPESA_BASE_URL", SANDBOX_BASE_URL)).rstrip("/")
    try:
        response = requests.get(
            f"{base_url}/oauth/v1/generate",
            params={"grant_type": "client_credentials"},
            auth=(key, secret),
            timeout=float(current_app.config.get("EXTERNAL_REQUEST_TIMEOUT", 8)),
        )
    except requests.RequestException:
        current_app.logger.exception("Daraja OAuth request failed")
        raise APIError("SERVICE_UNAVAILABLE", "M-Pesa service is unavailable", 503)
    if not response.ok:
        current_app.logger.error("Daraja OAuth returned HTTP %s", response.status_code)
        raise APIError("SERVICE_UNAVAILABLE", "M-Pesa authentication failed", 503)
    try:
        token = response.json()["access_token"]
    except (ValueError, KeyError, TypeError):
        raise APIError("BAD_GATEWAY", "M-Pesa returned an invalid OAuth response", 502)
    return str(token)


def initiate_mpesa_payment(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Send an STK Push for an unpaid fine and persist its checkout reference."""

    fine_id = int(payload["fineId"])
    fine = prepare_fine_payment(fine_id)
    identity = payload.get("_identity")
    if not isinstance(identity, Mapping):
        raise APIError("UNAUTHORIZED", "A valid authenticated identity is required", 401)
    if identity.get("role") != "librarian" and identity.get("memberId") != int(fine["memberId"]):
        raise APIError("FORBIDDEN", "You may only pay your own fine", 403)
    phone = _normalize_phone(payload.get("phone"))
    amount = int(round(float(fine["amount"])))
    if amount < 1:
        raise APIError("BAD_REQUEST", "Fine amount must be at least one shilling", 400)

    shortcode = _config("MPESA_SHORTCODE")
    passkey = _config("MPESA_PASSKEY")
    callback_url = _callback_url()
    access_token = _request_access_token()
    timestamp = datetime.now().strftime("%Y%m%d%H%M%S")
    password = base64.b64encode(f"{shortcode}{passkey}{timestamp}".encode("utf-8")).decode("ascii")
    payment = database.create_record(
        "mpesaPayments",
        {
            "fineId": fine_id,
            "memberId": int(fine["memberId"]),
            "phone": phone,
            "amount": amount,
            "status": "initiating",
            "createdAt": datetime.now().astimezone().isoformat(),
        },
    )
    base_url = str(current_app.config.get("MPESA_BASE_URL", SANDBOX_BASE_URL)).rstrip("/")
    body = {
        "BusinessShortCode": shortcode,
        "Password": password,
        "Timestamp": timestamp,
        "TransactionType": current_app.config.get(
            "MPESA_TRANSACTION_TYPE", "CustomerPayBillOnline"
        ),
        "Amount": amount,
        "PartyA": phone,
        "PartyB": shortcode,
        "PhoneNumber": phone,
        "CallBackURL": callback_url,
        "AccountReference": str(fine_id),
        "TransactionDesc": f"Library fine {fine_id}",
    }
    try:
        response = requests.post(
            f"{base_url}/mpesa/stkpush/v1/processrequest",
            json=body,
            headers={"Authorization": f"Bearer {access_token}"},
            timeout=float(current_app.config.get("EXTERNAL_REQUEST_TIMEOUT", 8)),
        )
    except requests.RequestException:
        current_app.logger.exception("Daraja STK Push request failed")
        database.update_record(
            "mpesaPayments", int(payment["id"]), {"status": "failed"}
        )
        raise APIError("SERVICE_UNAVAILABLE", "M-Pesa payment request failed", 503)
    if not response.ok:
        error_code, error_message = _safe_daraja_error(
            response,
            (
                current_app.config.get("MPESA_CONSUMER_KEY"),
                current_app.config.get("MPESA_CONSUMER_SECRET"),
                current_app.config.get("MPESA_PASSKEY"),
                current_app.config.get("MPESA_CALLBACK_TOKEN"),
                access_token,
                password,
                callback_url,
                phone,
            ),
        )
        current_app.logger.error(
            "Daraja STK Push returned HTTP %s, provider code %s: %s",
            response.status_code,
            error_code,
            error_message,
        )
        database.update_record("mpesaPayments", int(payment["id"]), {"status": "failed"})
        raise APIError("SERVICE_UNAVAILABLE", "M-Pesa payment request was rejected", 503)
    try:
        result = response.json()
        checkout_id = str(result["CheckoutRequestID"])
    except (ValueError, KeyError, TypeError):
        database.update_record("mpesaPayments", int(payment["id"]), {"status": "failed"})
        raise APIError("BAD_GATEWAY", "M-Pesa returned an invalid STK Push response", 502)
    database.update_record(
        "mpesaPayments",
        int(payment["id"]),
        {
            "checkoutRequestId": checkout_id,
            "merchantRequestId": result.get("MerchantRequestID"),
            "status": "pending",
        },
    )
    return {"checkoutRequestId": checkout_id}


def _callback_receipt(callback: Mapping[str, Any]) -> str | None:
    """Extract the M-Pesa receipt from a successful Daraja callback."""

    metadata = callback.get("CallbackMetadata", {})
    items = metadata.get("Item", []) if isinstance(metadata, Mapping) else []
    for item in items:
        if isinstance(item, Mapping) and item.get("Name") == "MpesaReceiptNumber":
            value = item.get("Value")
            return str(value) if value else None
    return None


def _query_stk_result(checkout_id: str) -> str:
    """Confirm callback status with Daraja's STK Query API before changing a fine."""

    shortcode = _config("MPESA_SHORTCODE")
    passkey = _config("MPESA_PASSKEY")
    timestamp = datetime.now().strftime("%Y%m%d%H%M%S")
    password = base64.b64encode(f"{shortcode}{passkey}{timestamp}".encode("utf-8")).decode("ascii")
    base_url = str(current_app.config.get("MPESA_BASE_URL", SANDBOX_BASE_URL)).rstrip("/")
    try:
        response = requests.post(
            f"{base_url}/mpesa/stkpushquery/v1/query",
            json={
                "BusinessShortCode": shortcode,
                "Password": password,
                "Timestamp": timestamp,
                "CheckoutRequestID": checkout_id,
            },
            headers={"Authorization": f"Bearer {_request_access_token()}"},
            timeout=float(current_app.config.get("EXTERNAL_REQUEST_TIMEOUT", 8)),
        )
    except requests.RequestException:
        current_app.logger.exception("Daraja STK Query request failed")
        raise APIError("SERVICE_UNAVAILABLE", "M-Pesa payment verification is unavailable", 503)
    if not response.ok:
        current_app.logger.error("Daraja STK Query returned HTTP %s", response.status_code)
        raise APIError("SERVICE_UNAVAILABLE", "M-Pesa payment verification is unavailable", 503)
    try:
        result_code = response.json()["ResultCode"]
    except (ValueError, KeyError, TypeError):
        raise APIError("BAD_GATEWAY", "M-Pesa returned an invalid payment verification response", 502)
    return str(result_code)


def handle_mpesa_callback() -> tuple[Any, int]:
    """Verify Daraja's callback against STK Query before recording its result."""

    callback_token = current_app.config.get("MPESA_CALLBACK_TOKEN")
    supplied_token = request.headers.get("X-Callback-Token") or request.args.get("token", "")
    if callback_token and not hmac.compare_digest(str(callback_token), supplied_token):
        raise APIError("UNAUTHORIZED", "Invalid M-Pesa callback token", 401)
    body = request.get_json(silent=True)
    callback = (
        body.get("Body", {}).get("stkCallback")
        if isinstance(body, Mapping) and isinstance(body.get("Body"), Mapping)
        else None
    )
    if not isinstance(callback, Mapping):
        raise APIError("BAD_REQUEST", "Invalid M-Pesa callback payload", 400)
    checkout_id = callback.get("CheckoutRequestID")
    if not checkout_id:
        raise APIError("BAD_REQUEST", "Callback is missing CheckoutRequestID", 400)
    payments = database.list_records("mpesaPayments", {"checkoutRequestId": str(checkout_id)})
    if not payments:
        raise APIError("NOT_FOUND", "M-Pesa payment request was not found", 404)
    result_code = callback.get("ResultCode")
    confirmed_code = _query_stk_result(str(checkout_id))
    if str(result_code) != confirmed_code:
        raise APIError("SERVICE_UNAVAILABLE", "M-Pesa callback result is not yet confirmed", 503)
    payment = payments[0]
    with database.transaction():
        if str(result_code) == "0":
            receipt = _callback_receipt(callback)
            if not receipt:
                raise APIError("BAD_REQUEST", "Successful callback has no receipt number", 400)
            if payment.get("status") == "completed":
                if payment.get("mpesaReceipt") != receipt:
                    raise APIError("CONFLICT", "Payment callback receipt does not match", 409)
            else:
                mark_fine_paid(int(payment["fineId"]), receipt)
                database.update_record(
                    "mpesaPayments",
                    int(payment["id"]),
                    {
                        "status": "completed",
                        "mpesaReceipt": receipt,
                        "resultDescription": callback.get("ResultDesc"),
                    },
                )
        else:
            if payment.get("status") != "completed":
                database.update_record(
                    "mpesaPayments",
                    int(payment["id"]),
                    {
                        "status": "failed",
                        "resultCode": result_code,
                        "resultDescription": callback.get("ResultDesc"),
                    },
                )
    return jsonify({"ResultCode": 0, "ResultDesc": "Accepted"}), 200


def register_mpesa_callback(app: Flask) -> None:
    """Register the internal Daraja callback, outside the public OpenAPI routes."""

    app.add_url_rule(
        "/internal/payments/mpesa/callback",
        endpoint="mpesa_callback",
        view_func=handle_mpesa_callback,
        methods=["POST"],
    )
