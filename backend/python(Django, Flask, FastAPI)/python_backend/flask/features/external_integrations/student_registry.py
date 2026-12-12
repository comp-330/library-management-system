"""Configurable mock adapter for the unavailable Kisii student registry."""

from __future__ import annotations

import json
from typing import Any

from flask import current_app

from ..errors import APIError


def verify_student_enrollment(reg_no: str) -> dict[str, Any]:
    """Verify enrollment through an injected adapter or explicit mock map."""

    normalized = str(reg_no).strip()
    if not normalized:
        raise APIError("BAD_REQUEST", "regNo is required", 400)
    lookup = current_app.extensions.get("student_registry_lookup")
    if callable(lookup):
        result = lookup(normalized)
        if not isinstance(result, dict) or "enrolled" not in result:
            raise APIError("BAD_GATEWAY", "Student registry adapter returned an invalid response", 502)
        return {"regNo": normalized, "enrolled": bool(result["enrolled"])}

    records: dict[str, Any] = current_app.config.get("STUDENT_REGISTRY_MOCK_RECORDS", {})
    if not records:
        raw_records = current_app.config.get("STUDENT_REGISTRY_MOCK_RECORDS_JSON") or ""
        if raw_records:
            try:
                records = json.loads(raw_records)
            except json.JSONDecodeError:
                raise APIError("SERVICE_UNAVAILABLE", "Student registry mock data is invalid", 503)
    if not isinstance(records, dict):
        raise APIError("SERVICE_UNAVAILABLE", "Student registry mock data must be an object", 503)
    if not records:
        raise APIError("SERVICE_UNAVAILABLE", "Student registry mock adapter is not configured", 503)

    value = records.get(normalized, False)
    enrolled = value.get("enrolled", False) if isinstance(value, dict) else bool(value)
    return {"regNo": normalized, "enrolled": bool(enrolled)}
