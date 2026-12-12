"""Shared application exceptions translated into API responses by the gateway."""


class APIError(Exception):
    """An expected API failure with a contract error code and HTTP status."""

    def __init__(self, code: str, message: str, status: int = 400) -> None:
        super().__init__(message)
        self.code = code
        self.message = message
        self.status = status
