"""External service functions provided to backend features."""

from __future__ import annotations

from typing import Any, Mapping, Protocol


class ExternalIntegrationsInterface(Protocol):
    """Lookups exposed to the API gateway and core library service."""

    def lookup_book_by_isbn(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Return Open Library metadata for an ISBN."""

    def verify_student_enrollment(self, reg_no: str) -> dict[str, Any]:
        """Verify a student registration number using the configured adapter."""


PROVIDES = ("lookup_book_by_isbn", "verify_student_enrollment")
REQUIRES = (
    "Open Library Books API",
    "student_registry_lookup extension or STUDENT_REGISTRY_MOCK_RECORDS_JSON",
)
