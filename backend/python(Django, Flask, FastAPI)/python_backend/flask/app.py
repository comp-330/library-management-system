"""Flask application factory and process entry point."""

from __future__ import annotations

import os
from pathlib import Path

from dotenv import load_dotenv
from flask import Flask

from features.api_gateway.gateway import initialize_gateway
from features.api_gateway.gateway_services import (
    get_openapi_contract,
    register_feature_provider,
)
from features.auth.authentication import login, validate_bearer_token
from features.core_library import library_services as core_library
from features.database import repository as database
from features.database.mock_repository import OpenAPIMockRepository
from features.external_integrations import open_library, student_registry
from features.ai_features import gemini_ai as ai_features
from features.notifications import gmail_smtp as notifications
from features.payments.daraja_payments import initiate_mpesa_payment, register_mpesa_callback


FLASK_DIRECTORY = Path(__file__).resolve().parent
PROJECT_ROOT = Path(__file__).resolve().parents[4]


def _load_dotenv(path: Path = FLASK_DIRECTORY / ".env") -> None:
    """Load local settings without overriding explicitly set environment values."""

    load_dotenv(path, override=False)


_load_dotenv()


def _environment_flag(name: str, default: bool = False) -> bool:
    """Read a conventional true/false environment setting."""

    value = os.getenv(name)
    if value is None:
        return default
    return value.strip().casefold() in {"1", "true", "yes", "on"}


def create_app(test_config: dict | None = None) -> Flask:
    app = Flask(__name__)
    app.config.from_mapping(
        TESTING=False,
        LOG_LEVEL=os.getenv("LOG_LEVEL", "INFO"),
        OPENAPI_SPEC_PATH=str(PROJECT_ROOT / "library-openapi-spec.yaml"),
        MOCK_DATABASE_ENABLED=_environment_flag("MOCK_DATABASE_ENABLED"),
        JWT_SECRET_KEY=os.getenv("JWT_SECRET_KEY"),
        JWT_ACCESS_TOKEN_MINUTES=int(os.getenv("JWT_ACCESS_TOKEN_MINUTES", "60")),
        LOAN_PERIOD_DAYS=int(os.getenv("LOAN_PERIOD_DAYS", "14")),
        MAX_LOAN_RENEWALS=int(os.getenv("MAX_LOAN_RENEWALS", "2")),
        FINE_PER_DAY=float(os.getenv("FINE_PER_DAY", "10")),
        DUE_DATE_REMINDER_DAYS=int(os.getenv("DUE_DATE_REMINDER_DAYS", "2")),
        STUDENT_REGISTRY_MOCK_RECORDS_JSON=os.getenv("STUDENT_REGISTRY_MOCK_RECORDS_JSON"),
        OPEN_LIBRARY_BOOKS_URL=os.getenv(
            "OPEN_LIBRARY_BOOKS_URL",
            "https://openlibrary.org/isbn/{isbn}.json",
        ),
        GEMINI_API_KEY=os.getenv("GEMINI_API_KEY"),
        GEMINI_MODEL=os.getenv("GEMINI_MODEL", "gemini-3.5-flash-lite"),
        GEMINI_REQUEST_TIMEOUT=float(os.getenv("GEMINI_REQUEST_TIMEOUT", "25")),
        GMAIL_SMTP_HOST=os.getenv("GMAIL_SMTP_HOST", "smtp.gmail.com"),
        GMAIL_SMTP_PORT=int(os.getenv("GMAIL_SMTP_PORT", "587")),
        GMAIL_SMTP_USERNAME=os.getenv("GMAIL_SMTP_USERNAME"),
        GMAIL_SMTP_PASSWORD=os.getenv("GMAIL_SMTP_PASSWORD"),
        GMAIL_FROM_EMAIL=os.getenv("GMAIL_FROM_EMAIL"),
        GMAIL_SMTP_TIMEOUT=float(os.getenv("GMAIL_SMTP_TIMEOUT", "15")),
        MPESA_BASE_URL=os.getenv("MPESA_BASE_URL", "https://sandbox.safaricom.co.ke"),
        MPESA_CONSUMER_KEY=os.getenv("MPESA_CONSUMER_KEY"),
        MPESA_CONSUMER_SECRET=os.getenv("MPESA_CONSUMER_SECRET"),
        MPESA_SHORTCODE=os.getenv("MPESA_SHORTCODE"),
        MPESA_PASSKEY=os.getenv("MPESA_PASSKEY"),
        MPESA_CALLBACK_URL=os.getenv("MPESA_CALLBACK_URL"),
        MPESA_CALLBACK_TOKEN=os.getenv("MPESA_CALLBACK_TOKEN"),
        MPESA_TRANSACTION_TYPE=os.getenv("MPESA_TRANSACTION_TYPE", "CustomerPayBillOnline"),
        EXTERNAL_REQUEST_TIMEOUT=float(os.getenv("EXTERNAL_REQUEST_TIMEOUT", "8")),
    )
    if test_config:
        app.config.update(test_config)

    initialize_gateway(app)
    app.extensions["database_health"] = database.check_database_health
    app.extensions["openapi_contract"] = get_openapi_contract(app.config["OPENAPI_SPEC_PATH"])
    if app.config["MOCK_DATABASE_ENABLED"]:
        mock_repository = OpenAPIMockRepository(app.config["OPENAPI_SPEC_PATH"])
        app.extensions["library_repository"] = mock_repository
        if (
            not app.config.get("STUDENT_REGISTRY_MOCK_RECORDS")
            and not app.config.get("STUDENT_REGISTRY_MOCK_RECORDS_JSON")
        ):
            app.config["STUDENT_REGISTRY_MOCK_RECORDS"] = {
                member["regNo"]: True
                for member in mock_repository.list_records("members")
                if member.get("memberType") == "student"
            }
            app.config["STUDENT_REGISTRY_MOCK_RECORDS"]["CS/0002/2022"] = True
    register_mpesa_callback(app)

    providers = {
        "auth.validate_bearer_token": validate_bearer_token,
        "login": login,
        "listBooks": core_library.list_books,
        "createBook": core_library.create_book,
        "getBook": core_library.get_book,
        "replaceBook": core_library.replace_book,
        "updateBook": core_library.update_book,
        "deleteBook": core_library.delete_book,
        "listMembers": core_library.list_members,
        "registerMember": core_library.register_member,
        "getMember": core_library.get_member,
        "updateMember": core_library.update_member,
        "deactivateMember": core_library.deactivate_member,
        "listLoans": core_library.list_loans,
        "borrowBook": core_library.borrow_book,
        "getLoan": core_library.get_loan,
        "returnLoan": core_library.return_loan,
        "renewLoan": core_library.renew_loan,
        "listReservations": core_library.list_reservations,
        "createReservation": core_library.create_reservation,
        "getReservation": core_library.get_reservation,
        "cancelReservation": core_library.cancel_reservation,
        "listFines": core_library.list_fines,
        "getFine": core_library.get_fine,
        "calculateFine": core_library.calculate_fine,
        "payFine": core_library.pay_fine,
        "listCategories": core_library.list_categories,
        "createCategory": core_library.create_category,
        "getCategory": core_library.get_category,
        "listAuthors": core_library.list_authors,
        "createAuthor": core_library.create_author,
        "getAuthor": core_library.get_author,
        "listNotifications": notifications.list_notifications,
        "sendNotification": notifications.send_notification,
        "sendEmailNotification": notifications.send_email_notification,
        "sendSmsNotification": notifications.send_sms_notification,
        "lookupBookByIsbn": open_library.lookup_book_by_isbn,
        "verifyStudentEnrollment": lambda payload: student_registry.verify_student_enrollment(
            str(payload["regNo"])
        ),
        "initiateMpesaPayment": initiate_mpesa_payment,
        "getBookRecommendations": ai_features.get_book_recommendations,
        "searchBooks": ai_features.search_books,
        "forecastBookDemand": ai_features.forecast_book_demand,
        "suggestBookCategories": ai_features.suggest_book_categories,
        "chatWithLibraryAssistant": ai_features.chat_with_library_assistant,
    }
    for operation_id, provider in providers.items():
        register_feature_provider(operation_id, provider, app)

    return app


app = create_app()


if __name__ == "__main__":
    app.run(
        host=os.getenv("HOST", "127.0.0.1"),
        port=int(os.getenv("PORT", "3000")),
        debug=os.getenv("FLASK_DEBUG", "0") == "1",
    )
