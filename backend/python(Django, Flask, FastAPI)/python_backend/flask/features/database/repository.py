"""Repository access helpers used by features; opens no connection itself."""

from __future__ import annotations

from contextlib import AbstractContextManager
from typing import Any, Mapping

from flask import current_app

from .interface import LibraryRepository
from ..errors import APIError


def get_repository() -> LibraryRepository:
    """Get the repository adapter injected by the database implementation.

    Raises SERVICE_UNAVAILABLE until an adapter is configured; it never
    creates a connection or silently substitutes a mock.
    """

    repository = current_app.extensions.get("library_repository")
    if repository is None:
        raise APIError(
            "SERVICE_UNAVAILABLE",
            "The database repository has not been configured",
            503,
        )
    return repository


def list_records(
    resource: str,
    filters: Mapping[str, Any] | None = None,
) -> list[dict[str, Any]]:
    """Read records through the injected repository for a named resource."""

    return list(get_repository().list_records(resource, filters))


def get_record(resource: str, record_id: int) -> dict[str, Any]:
    """Read one record or raise the standard NOT_FOUND API error."""

    record = get_repository().get_record(resource, record_id)
    if record is None:
        raise APIError("NOT_FOUND", f"{resource.rstrip('s').title()} {record_id} was not found", 404)
    return record


def create_record(resource: str, values: Mapping[str, Any]) -> dict[str, Any]:
    """Create one resource through the injected repository."""

    return get_repository().create_record(resource, values)


def update_record(
    resource: str,
    record_id: int,
    values: Mapping[str, Any],
) -> dict[str, Any]:
    """Update one record or raise NOT_FOUND when the ID does not exist."""

    record = get_repository().update_record(resource, record_id, values)
    if record is None:
        raise APIError("NOT_FOUND", f"{resource.rstrip('s').title()} {record_id} was not found", 404)
    return record


def delete_record(resource: str, record_id: int) -> None:
    """Delete one record or raise NOT_FOUND when the ID does not exist."""

    if not get_repository().delete_record(resource, record_id):
        raise APIError("NOT_FOUND", f"{resource.rstrip('s').title()} {record_id} was not found", 404)


def verify_credentials(email: str) -> dict[str, Any] | None:
    """Find a member by email for the authentication feature."""

    return get_repository().verify_credentials(email)


def transaction() -> AbstractContextManager[None]:
    """Start an atomic unit of work using the database team's adapter."""

    return get_repository().transaction()


def check_database_health() -> dict[str, str]:
    """Ask the injected adapter for connection status without opening a connection."""

    return get_repository().check_health()
