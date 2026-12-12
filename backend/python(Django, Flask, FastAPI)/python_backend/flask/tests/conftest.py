"""Test-only repository fixtures; production code never supplies mock records."""

from __future__ import annotations

from contextlib import contextmanager
from copy import deepcopy
from typing import Any, Mapping

import pytest
from werkzeug.security import generate_password_hash

from app import create_app


class FakeLibraryRepository:
    """In-memory test double implementing the database interface Protocol."""

    def __init__(self) -> None:
        self.records: dict[str, list[dict[str, Any]]] = {
            "members": [
                {
                    "id": 1,
                    "regNo": "CS/0001/2022",
                    "fullName": "Test Student",
                    "email": "student1@example.com",
                    "phone": "254700000000",
                    "memberType": "student",
                    "role": "member",
                    "isActive": True,
                    "passwordHash": generate_password_hash("password"),
                },
                {
                    "id": 2,
                    "regNo": "LIB/0001/2020",
                    "fullName": "Test Librarian",
                    "email": "librarian@example.com",
                    "phone": "254711111111",
                    "memberType": "staff",
                    "role": "librarian",
                    "isActive": True,
                    "passwordHash": generate_password_hash("password"),
                },
            ],
            "books": [
                {
                    "id": 1,
                    "isbn": "9780000000001",
                    "title": "Learning Python",
                    "description": "A test catalog record",
                    "publisher": "Example Press",
                    "publishedYear": 2024,
                    "categoryId": 1,
                    "authorIds": [1],
                    "totalCopies": 2,
                    "availableCopies": 2,
                }
            ],
            "authors": [{"id": 1, "name": "Example Author", "bio": ""}],
            "categories": [{"id": 1, "name": "Computing", "description": ""}],
            "loans": [],
            "reservations": [],
            "fines": [
                {
                    "id": 1,
                    "loanId": 1,
                    "memberId": 1,
                    "amount": 100,
                    "reason": "overdue",
                    "status": "unpaid",
                    "issuedAt": "2026-01-01T00:00:00+00:00",
                    "paidAt": None,
                    "mpesaReceipt": None,
                }
            ],
            "notifications": [],
            "mpesaPayments": [],
        }

    def list_records(
        self,
        resource: str,
        filters: Mapping[str, Any] | None = None,
    ) -> list[dict[str, Any]]:
        rows = self.records.setdefault(resource, [])
        if not filters:
            return deepcopy(rows)
        return [
            deepcopy(row)
            for row in rows
            if all(
                self._equivalent(row.get(key), value)
                for key, value in filters.items()
            )
        ]

    def get_record(self, resource: str, record_id: int) -> dict[str, Any] | None:
        for row in self.records.setdefault(resource, []):
            if row.get("id") == record_id:
                return deepcopy(row)
        return None

    def create_record(self, resource: str, values: Mapping[str, Any]) -> dict[str, Any]:
        rows = self.records.setdefault(resource, [])
        record = deepcopy(dict(values))
        record.setdefault("id", max((int(row["id"]) for row in rows), default=0) + 1)
        rows.append(record)
        return deepcopy(record)

    def update_record(
        self,
        resource: str,
        record_id: int,
        values: Mapping[str, Any],
    ) -> dict[str, Any] | None:
        for row in self.records.setdefault(resource, []):
            if row.get("id") == record_id:
                row.update(deepcopy(dict(values)))
                return deepcopy(row)
        return None

    def delete_record(self, resource: str, record_id: int) -> bool:
        rows = self.records.setdefault(resource, [])
        for index, row in enumerate(rows):
            if row.get("id") == record_id:
                del rows[index]
                return True
        return False

    def verify_credentials(self, email: str) -> dict[str, Any] | None:
        rows = self.list_records("members", {"email": email})
        return rows[0] if rows else None

    def check_health(self) -> dict[str, str]:
        return {"status": "connected"}

    @contextmanager
    def transaction(self):
        snapshot = deepcopy(self.records)
        try:
            yield
        except Exception:
            self.records = snapshot
            raise

    @staticmethod
    def _equivalent(left: Any, right: Any) -> bool:
        if isinstance(left, int) and not isinstance(left, bool):
            try:
                return left == int(right)
            except (TypeError, ValueError):
                return False
        return left == right


@pytest.fixture
def app():
    application = create_app(
        {
            "TESTING": True,
            "JWT_SECRET_KEY": "test-only-signing-secret",
            "STUDENT_REGISTRY_MOCK_RECORDS": {"CS/0001/2022": True},
        }
    )
    application.extensions["library_repository"] = FakeLibraryRepository()
    return application


@pytest.fixture
def client(app):
    return app.test_client()


@pytest.fixture
def auth_headers(client):
    response = client.post(
        "/auth/login",
        json={"email": "student1@example.com", "password": "password"},
    )
    assert response.status_code == 200
    return {"Authorization": f"Bearer {response.get_json()['token']}"}


@pytest.fixture
def librarian_headers(client):
    response = client.post(
        "/auth/login",
        json={"email": "librarian@example.com", "password": "password"},
    )
    assert response.status_code == 200
    return {"Authorization": f"Bearer {response.get_json()['token']}"}
