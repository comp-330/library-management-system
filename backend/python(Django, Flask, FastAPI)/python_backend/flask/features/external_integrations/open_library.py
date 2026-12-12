"""Adapter for public book metadata from Open Library."""

from __future__ import annotations

import re
from typing import Any

import requests
from flask import current_app

from ..errors import APIError


OPEN_LIBRARY_BOOKS_URL = "https://openlibrary.org/isbn/{isbn}.json"


def lookup_book_by_isbn(payload: dict[str, Any]) -> dict[str, Any]:
    """Look up ISBN metadata using Open Library's public Books API."""

    isbn = re.sub(r"[\s-]", "", str(payload.get("isbn", "")))
    if not isbn or not re.fullmatch(r"[\dXx]{10}|[\d]{13}", isbn):
        raise APIError("BAD_REQUEST", "isbn must be a valid 10- or 13-character ISBN", 400)
    url = current_app.config.get("OPEN_LIBRARY_BOOKS_URL", OPEN_LIBRARY_BOOKS_URL).format(isbn=isbn)
    try:
        response = requests.get(url, timeout=float(current_app.config.get("EXTERNAL_REQUEST_TIMEOUT", 8)))
    except requests.RequestException:
        current_app.logger.exception("Open Library ISBN request failed")
        raise APIError("SERVICE_UNAVAILABLE", "ISBN metadata service is unavailable", 503)
    if response.status_code == 404:
        raise APIError("NOT_FOUND", f"No book metadata found for ISBN {isbn}", 404)
    if response.status_code >= 500:
        raise APIError("SERVICE_UNAVAILABLE", "ISBN metadata service is unavailable", 503)
    if not response.ok:
        raise APIError("BAD_GATEWAY", "ISBN metadata service rejected the request", 502)
    try:
        data = response.json()
    except ValueError:
        raise APIError("BAD_GATEWAY", "ISBN metadata service returned invalid JSON", 502)

    title = data.get("title")
    if not isinstance(title, str) or not title.strip():
        raise APIError("NOT_FOUND", f"No usable book metadata found for ISBN {isbn}", 404)
    year_match = re.search(r"\b(1[0-9]{3}|20[0-9]{2})\b", str(data.get("publish_date", "")))
    raw_description = data.get("description")
    description = (
        raw_description.get("value")
        if isinstance(raw_description, dict)
        else raw_description
    )
    result = {
        "isbn": isbn,
        "title": title.strip(),
        "publisher": (data.get("publishers") or [""])[0],
        "authorIds": [],
        "totalCopies": 1,
    }
    if year_match:
        result["publishedYear"] = int(year_match.group(1))
    if isinstance(description, str):
        result["description"] = description
    return result
