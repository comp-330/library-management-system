"""Opt-in in-memory repository seeded from the canonical OpenAPI schemas."""

from __future__ import annotations

from contextlib import contextmanager
from copy import deepcopy
from datetime import date, datetime, timedelta, timezone
from pathlib import Path
from typing import Any, Iterator, Mapping

import yaml
from werkzeug.security import generate_password_hash

from .interface import LibraryRepository


class OpenAPIMockRepository:
    """Schema-aware, in-memory repository for local API/Postman exploration.

    Record fields are generated from OpenAPI component schemas. A small set of
    explicit relationship and authentication values makes the generated records
    useful for normal library workflows as well as schema inspection.
    """

    def __init__(self, spec_path: str | Path) -> None:
        """Load the selected OpenAPI schemas and create deterministic demo data."""

        path = Path(spec_path)
        if not path.is_file():
            raise RuntimeError(f"OpenAPI contract not found for mock repository: {path}")
        with path.open("r", encoding="utf-8") as spec_file:
            contract = yaml.safe_load(spec_file)
        if not isinstance(contract, dict):
            raise RuntimeError("OpenAPI contract must contain a YAML object")
        components = contract.get("components")
        schemas = components.get("schemas") if isinstance(components, dict) else None
        if not isinstance(schemas, dict):
            raise RuntimeError("OpenAPI contract has no component schemas")

        self._schemas: Mapping[str, Any] = schemas
        self.records: dict[str, list[dict[str, Any]]] = {}
        self._seed_records()

    def _sample_schema(
        self,
        schema: Mapping[str, Any],
        *,
        field_name: str = "",
        index: int = 1,
        depth: int = 0,
    ) -> Any:
        """Build a JSON-like synthetic value using schema examples and types."""

        if depth > 12:
            return None

        reference = schema.get("$ref")
        if isinstance(reference, str) and reference.startswith("#/components/schemas/"):
            referenced_name = reference.rsplit("/", 1)[-1]
            referenced_schema = self._schemas.get(referenced_name)
            if not isinstance(referenced_schema, Mapping):
                raise RuntimeError(f"OpenAPI schema reference not found: {reference}")
            return self._sample_schema(
                referenced_schema,
                field_name=field_name,
                index=index,
                depth=depth + 1,
            )

        if "example" in schema:
            return deepcopy(schema["example"])
        if "default" in schema:
            return deepcopy(schema["default"])
        if isinstance(schema.get("enum"), list):
            choices = schema["enum"]
            return deepcopy(choices[min(index - 1, len(choices) - 1)]) if choices else None

        combined: dict[str, Any] = {}
        for part in schema.get("allOf", []):
            value = self._sample_schema(
                part,
                field_name=field_name,
                index=index,
                depth=depth + 1,
            )
            if isinstance(value, dict):
                combined.update(value)
        if combined:
            return combined

        properties = schema.get("properties")
        schema_type = schema.get("type")
        if schema_type == "object" or isinstance(properties, dict):
            return {
                name: self._sample_schema(
                    property_schema,
                    field_name=name,
                    index=index,
                    depth=depth + 1,
                )
                for name, property_schema in (properties or {}).items()
                if isinstance(property_schema, Mapping)
            }
        if schema_type == "array":
            return []
        if schema.get("nullable"):
            return None

        field = field_name.casefold()
        schema_format = schema.get("format")
        if schema_type == "string":
            if schema_format == "email" or field == "email":
                return f"member{index}@example.test"
            if schema_format == "password" or field == "password":
                return "password"
            if schema_format == "date":
                return date.today().isoformat()
            if schema_format == "date-time":
                return datetime.now(timezone.utc).isoformat()
            if field == "regno":
                return f"CS/{index:04d}/2022"
            if field == "isbn":
                return f"978{index:010d}"
            if field in {"status"}:
                return "active"
            if field == "channel":
                return "email"
            if field in {"title", "name"}:
                return f"Demo {field.title()} {index}"
            if field == "message":
                return f"Demo message {index}"
            if field == "conversationid":
                return f"demo-conversation-{index}"
            return f"Demo {field_name or 'value'} {index}"
        if schema_type == "integer":
            if field == "renewalcount":
                return 0
            if field == "publishedyear":
                return 2024
            if field == "totalcopies":
                return 3
            if field == "availablecopies":
                return 2
            if field in {"id", "bookid", "memberid", "loanid", "fineid", "categoryid", "authorid"}:
                return index
            return max(int(schema.get("minimum", 1)), 1)
        if schema_type == "number":
            return max(float(schema.get("minimum", 0)), 1.0)
        if schema_type == "boolean":
            return True
        return None

    def _sample_record(self, schema_name: str, index: int) -> dict[str, Any]:
        """Generate one record for a named OpenAPI schema."""

        schema = self._schemas.get(schema_name)
        if not isinstance(schema, Mapping):
            raise RuntimeError(f"OpenAPI component schema is missing: {schema_name}")
        record = self._sample_schema(schema, index=index)
        if not isinstance(record, dict):
            raise RuntimeError(f"OpenAPI component schema is not an object: {schema_name}")
        return record

    def _seed_records(self) -> None:
        """Create schema-shaped demo rows and connect related library records."""

        self.records["categories"] = []
        for index, name in enumerate(("Computing", "Fiction", "General"), start=1):
            record = self._sample_record("Category", index)
            record.update(id=index, name=name, description=f"Demo {name.lower()} category")
            self.records["categories"].append(record)

        self.records["authors"] = []
        for index in range(1, 4):
            record = self._sample_record("Author", index)
            record.update(id=index, name=f"Demo Author {index}", bio="Synthetic demo author")
            self.records["authors"].append(record)

        self.records["members"] = []
        demo_members = (
            (1, "CS/0001/2022", "Test Student", "student1@example.com", "student", "member"),
            (2, "LIB/0001/2020", "Test Librarian", "librarian@example.com", "staff", "librarian"),
        )
        for member_id, reg_no, full_name, email, member_type, role in demo_members:
            record = self._sample_record("Member", member_id)
            record.update(
                id=member_id,
                regNo=reg_no,
                fullName=full_name,
                email=email,
                phone=f"25470000000{member_id}",
                memberType=member_type,
                isActive=True,
                role=role,
                passwordHash=generate_password_hash("password"),
            )
            self.records["members"].append(record)

        self.records["books"] = []
        demo_titles = ("Learning Python", "Library Systems", "Introduction to Research")
        for index, title in enumerate(demo_titles, start=1):
            record = self._sample_record("Book", index)
            record.update(
                id=index,
                isbn=f"978{index:010d}",
                title=title,
                description=f"Synthetic demo catalog record for {title}.",
                publisher="Demo University Press",
                publishedYear=2024,
                categoryId=1 if index == 1 else index,
                authorIds=[index],
                totalCopies=3,
                availableCopies=2 if index == 1 else 3,
            )
            self.records["books"].append(record)

        today = date.today()
        now = datetime.now(timezone.utc)
        loan = self._sample_record("Loan", 1)
        loan.update(
            id=1,
            bookId=1,
            memberId=1,
            borrowedAt=(now - timedelta(days=7)).isoformat(),
            dueDate=(today + timedelta(days=7)).isoformat(),
            returnedAt=None,
            renewalCount=0,
            status="active",
        )
        self.records["loans"] = [loan]

        reservation = self._sample_record("Reservation", 1)
        reservation.update(
            id=1,
            bookId=2,
            memberId=1,
            reservedAt=now.isoformat(),
            expiresAt=(now + timedelta(days=7)).isoformat(),
            status="waiting",
        )
        self.records["reservations"] = [reservation]

        fine = self._sample_record("Fine", 1)
        fine.update(
            id=1,
            loanId=1,
            memberId=1,
            amount=100.0,
            reason="overdue",
            status="unpaid",
            issuedAt=(now - timedelta(days=2)).isoformat(),
            paidAt=None,
            mpesaReceipt=None,
        )
        self.records["fines"] = [fine]
        self.records["notifications"] = []
        self.records["mpesaPayments"] = []

    def list_records(
        self,
        resource: str,
        filters: Mapping[str, Any] | None = None,
    ) -> list[dict[str, Any]]:
        """Return copies of records matching the requested equality filters."""

        rows = self.records.setdefault(resource, [])
        if not filters:
            return deepcopy(rows)
        return [
            deepcopy(row)
            for row in rows
            if all(self._matches(row.get(key), value) for key, value in filters.items())
        ]

    def get_record(self, resource: str, record_id: int) -> dict[str, Any] | None:
        """Return a copy of one record by ID."""

        for row in self.records.setdefault(resource, []):
            if row.get("id") == record_id:
                return deepcopy(row)
        return None

    def create_record(self, resource: str, values: Mapping[str, Any]) -> dict[str, Any]:
        """Add a record and allocate its resource-local ID."""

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
        """Update a record in place and return a copy of its new state."""

        for row in self.records.setdefault(resource, []):
            if row.get("id") == record_id:
                row.update(deepcopy(dict(values)))
                return deepcopy(row)
        return None

    def delete_record(self, resource: str, record_id: int) -> bool:
        """Delete a record and report whether it existed."""

        rows = self.records.setdefault(resource, [])
        for index, row in enumerate(rows):
            if row.get("id") == record_id:
                del rows[index]
                return True
        return False

    def verify_credentials(self, email: str) -> dict[str, Any] | None:
        """Find a member by email for the authentication adapter."""

        members = self.list_records("members", {"email": email})
        return members[0] if members else None

    def check_health(self) -> dict[str, str]:
        """Identify this process-local repository as available."""

        return {"status": "connected"}

    @contextmanager
    def transaction(self) -> Iterator[None]:
        """Restore the in-memory state when a feature transaction fails."""

        snapshot = deepcopy(self.records)
        try:
            yield
        except Exception:
            self.records = snapshot
            raise

    @staticmethod
    def _matches(left: Any, right: Any) -> bool:
        """Compare numeric IDs while tolerating their string query form."""

        if isinstance(left, int) and not isinstance(left, bool):
            try:
                return left == int(right)
            except (TypeError, ValueError):
                return False
        return left == right
