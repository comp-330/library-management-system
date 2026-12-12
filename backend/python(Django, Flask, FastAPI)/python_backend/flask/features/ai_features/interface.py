"""Function contract for AI operations provided to the API gateway."""

from __future__ import annotations

from typing import Any, Mapping, Protocol


class AIFeaturesInterface(Protocol):
    """Gemini-backed operations exposed to the rest of the application."""

    def get_book_recommendations(self, payload: Mapping[str, Any]) -> list[dict[str, Any]]:
        """Recommend catalog books for a member."""

    def search_books(self, payload: Mapping[str, Any]) -> list[dict[str, Any]]:
        """Search the catalog using a natural-language query."""

    def forecast_book_demand(self, payload: Mapping[str, Any]) -> list[dict[str, Any]]:
        """Return an advisory catalog demand forecast."""

    def suggest_book_categories(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Suggest category IDs without modifying catalog records."""

    def chat_with_library_assistant(self, payload: Mapping[str, Any]) -> dict[str, Any]:
        """Answer a question using approved library information."""


PROVIDES = (
    "get_book_recommendations",
    "search_books",
    "forecast_book_demand",
    "suggest_book_categories",
    "chat_with_library_assistant",
)
REQUIRES = (
    "database.repository.list_records",
    "ai_features.ai_adapter.generate_json",
    "GEMINI_API_KEY configuration",
)
