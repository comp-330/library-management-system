"""Function contract for payment operations provided to other features."""

from __future__ import annotations

from typing import Any, Mapping, Protocol

from flask import Flask


class PaymentsInterface(Protocol):
    """Payment functions consumed by the gateway and internal callback route."""

    def initiate_mpesa_payment(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Start an M-Pesa STK Push for an unpaid fine."""

    def register_mpesa_callback(self, app: Flask) -> None:
        """Register the internal Daraja callback route on the Flask application."""


PROVIDES = ("initiate_mpesa_payment", "register_mpesa_callback")
REQUIRES = (
    "core_library.interface.prepare_fine_payment",
    "core_library.interface.mark_fine_paid",
    "database.repository.create_record",
    "database.repository.update_record",
    "database.repository.list_records",
    "database.repository.transaction",
    "Daraja OAuth, STK Push, and STK Query APIs",
)
