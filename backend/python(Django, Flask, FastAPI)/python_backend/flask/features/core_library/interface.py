"""Function contract for core library domain operations."""

from __future__ import annotations

from typing import Any, Mapping, Protocol


class CoreLibraryInterface(Protocol):
    """Catalog, member, loan, reservation, fine, author, and category operations."""

    def list_books(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """List or search catalog books."""

    def create_book(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Add a book to the catalog."""

    def get_book(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Fetch one catalog book."""

    def replace_book(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Replace all writable fields on a book."""

    def update_book(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Partially update a book."""

    def delete_book(self, payload: Mapping[str, Any]) -> None:
        """Remove a book when its state permits deletion."""

    def list_members(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """List member profiles for librarians."""

    def register_member(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Register a member and verify student status when applicable."""

    def get_member(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Fetch an authorized member profile."""

    def update_member(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Update allowed member profile fields."""

    def deactivate_member(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Deactivate a member profile."""

    def list_loans(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """List loans visible to the caller."""

    def borrow_book(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Create a loan and update book availability."""

    def get_loan(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Fetch an authorized loan."""

    def return_loan(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Return a loan and calculate any overdue fine."""

    def renew_loan(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Renew a loan when renewal rules allow it."""

    def list_reservations(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """List reservations visible to the caller."""

    def create_reservation(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Create a reservation for a book."""

    def get_reservation(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Fetch an authorized reservation."""

    def cancel_reservation(self, payload: Mapping[str, Any]) -> None:
        """Cancel an eligible reservation."""

    def list_fines(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """List fines visible to the caller."""

    def get_fine(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Fetch an authorized fine."""

    def calculate_fine(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Calculate an overdue fine without recording payment."""

    def pay_fine(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Record a fine payment with a supplied receipt."""

    def list_categories(self, payload: Mapping[str, Any] | None = None) -> list[dict[str, Any]]:
        """List public book categories."""

    def create_category(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Create a category."""

    def get_category(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Fetch a category."""

    def list_authors(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """List authors."""

    def create_author(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Create an author."""

    def get_author(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Fetch an author."""

    def list_notifications(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """List notifications visible to the caller."""

    def mark_fine_paid(self, fine_id: int, receipt: str | None) -> dict[str, Any]:
        """Mark a fine paid after confirmed payment."""

    def prepare_fine_payment(self, fine_id: int) -> dict[str, Any]:
        """Fetch and validate an unpaid fine for a payment request."""


PROVIDES = (
    "list_books", "create_book", "get_book", "replace_book", "update_book",
    "delete_book", "list_members", "register_member", "get_member",
    "update_member", "deactivate_member", "list_loans", "borrow_book",
    "get_loan", "return_loan", "renew_loan", "list_reservations",
    "create_reservation", "get_reservation", "cancel_reservation",
    "list_fines", "get_fine", "calculate_fine", "pay_fine",
    "list_categories", "create_category", "get_category", "list_authors",
    "create_author", "get_author", "list_notifications", "mark_fine_paid",
    "prepare_fine_payment",
)
REQUIRES = (
    "database.repository",
    "external_integrations.student_registry.verify_student_enrollment",
    "api_gateway.gateway_services.page_meta",
    "api_gateway.gateway_services.parse_sort",
)
