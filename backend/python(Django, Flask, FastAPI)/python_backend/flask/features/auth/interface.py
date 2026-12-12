"""Function contract for authentication operations provided to other features."""

from __future__ import annotations

from typing import Any, Mapping, Protocol


class AuthenticationInterface(Protocol):
    """Authentication operations consumed by the gateway and registration flows."""

    def login(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Verify credentials and issue an access token."""

    def validate_bearer_token(self, token: str) -> dict[str, Any]:
        """Validate a token and return the member identity and role."""


PROVIDES = ("login", "validate_bearer_token")
REQUIRES = ("database.repository.verify_credentials", "JWT_SECRET_KEY configuration")
