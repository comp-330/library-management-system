"""Shared gateway runtime helpers and feature-provider dispatch.

The public function and dependency lists are documented in ``interface.py``.
"""

from __future__ import annotations

from pathlib import Path
from typing import Any, Callable, Iterable, Mapping

from flask import Flask, current_app, jsonify, request

from ..errors import APIError

try:
    import yaml
except ImportError:  # pragma: no cover - PyYAML is declared in requirements.txt
    yaml = None


def normalize_pagination(
    page: Any = None,
    limit: Any = None,
) -> tuple[int, int, int]:
    """Validate the contract's page and limit values.

    Missing values default to page 1 and limit 20. The returned tuple is
    ``(page, limit, offset)`` for use by a list feature.
    """

    try:
        page_value = int(page if page is not None else 1)
        limit_value = int(limit if limit is not None else 20)
    except (TypeError, ValueError):
        raise APIError("BAD_REQUEST", "page and limit must be integers", 400)

    if page_value < 1:
        raise APIError("BAD_REQUEST", "page must be at least 1", 400)
    if limit_value < 1 or limit_value > 100:
        raise APIError("BAD_REQUEST", "limit must be between 1 and 100", 400)

    return page_value, limit_value, (page_value - 1) * limit_value


def parse_sort(sort: str | None, allowed_fields: Iterable[str]) -> str | None:
    """Validate a sort expression against feature-approved fields.

    A leading ``-`` means descending order. Returns the validated expression,
    or ``None`` when no sort was requested. Invalid fields raise APIError.
    """

    if not sort:
        return None

    descending = sort.startswith("-")
    field = sort[1:] if descending else sort
    if field not in set(allowed_fields):
        raise APIError("BAD_REQUEST", f"Invalid sort field: {field}", 400)
    return f"-{field}" if descending else field


def page_meta(page: int, limit: int, total: int) -> dict[str, int]:
    """Build the standard pagination metadata object for list responses."""
    return {"page": page, "limit": limit, "total": total}


def register_error_handlers(app: Flask) -> None:
    """Attach shared JSON handlers for gateway, routing, and server errors."""

    @app.errorhandler(APIError)
    def handle_api_error(error: APIError):
        """Return an APIError's code, message, and declared HTTP status."""
        return jsonify(code=error.code, message=error.message), error.status

    @app.errorhandler(404)
    def handle_not_found(_error):
        """Return the shared NOT_FOUND response for an unknown route."""
        return jsonify(code="NOT_FOUND", message=f"Route {request.path} was not found"), 404

    @app.errorhandler(405)
    def handle_method_not_allowed(_error):
        """Return the shared METHOD_NOT_ALLOWED response for a known route."""
        return jsonify(code="METHOD_NOT_ALLOWED", message="Method is not allowed for this route"), 405

    @app.errorhandler(400)
    def handle_bad_request(error):
        """Convert Flask's malformed-request error into the shared error shape."""
        message = getattr(error, "description", "The request is invalid")
        return jsonify(code="BAD_REQUEST", message=str(message)), 400

    @app.errorhandler(500)
    def handle_internal_error(_error):
        """Log an unhandled server exception and hide its details from clients."""
        app.logger.exception("Unhandled internal API error")
        return jsonify(code="INTERNAL_ERROR", message="An unexpected server error occurred"), 500


def get_openapi_contract(spec_path: str | Path) -> Mapping[str, Any]:
    """Load the canonical OpenAPI YAML and check its basic document structure."""

    path = Path(spec_path)
    if not path.is_file():
        raise RuntimeError(f"OpenAPI contract not found: {path}")
    if yaml is None:
        raise RuntimeError("PyYAML is required to load the OpenAPI contract")

    with path.open("r", encoding="utf-8") as contract_file:
        contract = yaml.safe_load(contract_file)

    if not isinstance(contract, dict):
        raise RuntimeError("OpenAPI contract must contain a YAML object")
    if not str(contract.get("openapi", "")).startswith("3."):
        raise RuntimeError("OpenAPI 3.x contract is required")
    if not isinstance(contract.get("paths"), dict):
        raise RuntimeError("OpenAPI contract has no paths section")

    return contract


def register_feature_provider(
    operation_id: str,
    provider: Callable[..., Any],
    app: Flask,
) -> None:
    """Register a feature provider in one Flask application's provider registry.

    The provider receives the gateway's normalized payload dictionary and
    returns a result, or a ``(result, status_code)`` pair when it needs to
    override the route default.
    """

    if not callable(provider):
        raise TypeError(f"Provider for {operation_id} must be callable")
    providers = app.extensions.setdefault("lbms_feature_providers", {})
    providers[operation_id] = provider


def invoke_feature(operation_id: str, payload: Mapping[str, Any]) -> Any:
    """Call the provider registered for an operation with its request payload.

    Raises APIError with HTTP 503 when no feature has registered that operation.
    """

    providers = current_app.extensions.get("lbms_feature_providers", {})
    provider = providers.get(operation_id)
    if provider is None:
        raise APIError(
            "FEATURE_UNAVAILABLE",
            f"No implementation is registered for operation {operation_id}",
            503,
        )
    return provider(payload)