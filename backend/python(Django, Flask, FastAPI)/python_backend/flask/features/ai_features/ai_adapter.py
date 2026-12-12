"""HTTP adapter for Google's Gemini generateContent API."""

from __future__ import annotations

import json
from typing import Any

import requests
from flask import current_app

from ..errors import APIError


GEMINI_API_URL = (
    "https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent"
)


def generate_json(prompt: str) -> Any:
    """Send a JSON-output prompt to Gemini and parse its response body."""

    api_key = current_app.config.get("GEMINI_API_KEY")
    if not api_key:
        raise APIError("SERVICE_UNAVAILABLE", "Gemini API is not configured", 503)
    model = str(current_app.config.get("GEMINI_MODEL", "gemini-3.5-flash-lite"))
    url = GEMINI_API_URL.format(model=model)
    try:
        response = requests.post(
            url,
            json={
                "contents": [{"parts": [{"text": prompt}]}],
                "generationConfig": {"responseMimeType": "application/json"},
            },
            headers={"x-goog-api-key": str(api_key)},
            timeout=float(current_app.config.get("GEMINI_REQUEST_TIMEOUT", 25)),
        )
    except requests.RequestException:
        current_app.logger.exception("Gemini request failed")
        raise APIError("SERVICE_UNAVAILABLE", "AI service is unavailable", 503)
    if response.status_code in {401, 403}:
        current_app.logger.error(
            "Gemini rejected the configured API key with HTTP %s",
            response.status_code,
        )
        raise APIError("SERVICE_UNAVAILABLE", "AI service authentication failed", 503)
    if response.status_code == 429 or response.status_code >= 500:
        current_app.logger.error("Gemini API returned HTTP %s", response.status_code)
        raise APIError("SERVICE_UNAVAILABLE", "AI service is temporarily unavailable", 503)
    if not response.ok:
        current_app.logger.error("Gemini API returned HTTP %s", response.status_code)
        raise APIError("BAD_GATEWAY", "AI service rejected the request", 502)
    try:
        envelope = response.json()
        text = envelope["candidates"][0]["content"]["parts"][0]["text"]
        return json.loads(text)
    except (ValueError, KeyError, IndexError, TypeError):
        current_app.logger.exception("Gemini returned a response that was not valid JSON")
        raise APIError("BAD_GATEWAY", "AI service returned an invalid response", 502)
