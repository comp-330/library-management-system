"""Authentication functions exposed to the API gateway and other features."""

from __future__ import annotations

from datetime import datetime, timedelta, timezone
from typing import Any, Mapping

import jwt
from flask import current_app
from werkzeug.security import check_password_hash

from ..errors import APIError
from ..database.repository import verify_credentials


def login(payload: Mapping[str, Any]) -> dict[str, Any]:
    """Verify member credentials through the database port and issue a JWT."""

    email = str(payload.get("email", "")).strip().lower()
    password = str(payload.get("password", ""))
    if not email or not password:
        raise APIError("BAD_REQUEST", "Email and password are required", 400)

    member = verify_credentials(email)
    if (
        member is None
        or not member.get("isActive", True)
        or not check_password_hash(
            str(member.get("passwordHash", member.get("password_hash", ""))),
            password,
        )
    ):
        raise APIError("UNAUTHORIZED", "Email or password is incorrect", 401)

    secret = current_app.config.get("JWT_SECRET_KEY")
    if not secret:
        raise APIError("SERVICE_UNAVAILABLE", "JWT signing is not configured", 503)

    now = datetime.now(timezone.utc)
    expires = now + timedelta(minutes=int(current_app.config.get("JWT_ACCESS_TOKEN_MINUTES", 60)))
    claims = {
        "sub": str(member["id"]),
        "memberId": int(member["id"]),
        "role": member.get("role", "member"),
        "iat": now,
        "exp": expires,
    }
    token = jwt.encode(claims, secret, algorithm="HS256")
    return {
        "token": token,
        "memberId": int(member["id"]),
        "role": claims["role"],
    }


def validate_bearer_token(token: str) -> dict[str, Any]:
    """Decode and validate a JWT, returning its member identity and role."""

    secret = current_app.config.get("JWT_SECRET_KEY")
    if not secret:
        raise APIError("SERVICE_UNAVAILABLE", "JWT signing is not configured", 503)
    try:
        claims = jwt.decode(token, secret, algorithms=["HS256"])
        member_id = int(claims["memberId"])
        role = claims["role"]
    except (jwt.PyJWTError, KeyError, TypeError, ValueError):
        raise APIError("UNAUTHORIZED", "Bearer token is invalid or expired", 401)
    if role not in {"member", "librarian"}:
        raise APIError("UNAUTHORIZED", "Bearer token role is invalid", 401)
    return {"memberId": member_id, "role": role}
