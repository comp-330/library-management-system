"""Persistence contract consumed by library backend feature modules."""

from __future__ import annotations

from contextlib import AbstractContextManager
from typing import Any, Mapping, Protocol, Sequence


class LibraryRepository(Protocol):
    """Operations the database team must implement for feature services."""

    def list_records(
        self,
        resource: str,
        filters: Mapping[str, Any] | None = None,
    ) -> Sequence[dict[str, Any]]:
        """List resource records matching equality filters."""

    def get_record(self, resource: str, record_id: int) -> dict[str, Any] | None:
        """Get a resource by ID, or return None when absent."""

    def create_record(self, resource: str, values: Mapping[str, Any]) -> dict[str, Any]:
        """Create a resource and return its public record."""

    def update_record(
        self,
        resource: str,
        record_id: int,
        values: Mapping[str, Any],
    ) -> dict[str, Any] | None:
        """Update a resource by ID, or return None when absent."""

    def delete_record(self, resource: str, record_id: int) -> bool:
        """Delete a resource and return whether it existed."""

    def transaction(self) -> AbstractContextManager[None]:
        """Provide an atomic unit of work."""

    def verify_credentials(self, email: str) -> dict[str, Any] | None:
        """Find member credentials by email."""

    def check_health(self) -> dict[str, str]:
        """Report database connectivity without disclosing connection details."""


PROVIDES = (
    "get_repository",
    "list_records",
    "get_record",
    "create_record",
    "update_record",
    "delete_record",
    "verify_credentials",
    "transaction",
    "check_database_health",
)
REQUIRES = ("LibraryRepository persistence adapter",)
