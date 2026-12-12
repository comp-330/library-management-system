"""Function and operation contract for the API gateway feature."""

from __future__ import annotations


GATEWAY_PROVIDES = (
    "checkHealth", "login", "listBooks", "createBook", "getBook",
    "replaceBook", "updateBook", "deleteBook", "listMembers",
    "registerMember", "getMember", "updateMember", "deactivateMember",
    "listLoans", "borrowBook", "getLoan", "returnLoan", "renewLoan",
    "listReservations", "createReservation", "getReservation",
    "cancelReservation", "listFines", "getFine", "calculateFine",
    "payFine", "listCategories", "createCategory", "getCategory",
    "listAuthors", "createAuthor", "getAuthor", "listNotifications",
    "sendNotification", "lookupBookByIsbn", "verifyStudentEnrollment",
    "initiateMpesaPayment", "getBookRecommendations", "searchBooks",
    "sendEmailNotification", "sendSmsNotification",
    "forecastBookDemand", "suggestBookCategories",
    "chatWithLibraryAssistant",
)

GATEWAY_SUPPORT_PROVIDES = (
    "normalize_pagination",
    "parse_sort",
    "page_meta",
    "register_error_handlers",
    "get_openapi_contract",
    "register_feature_provider",
    "invoke_feature",
)

GATEWAY_CONSUMES = {
    "auth": ("login", "validate_bearer_token"),
    "core_library": (
        "list_books", "create_book", "get_book", "replace_book", "update_book",
        "delete_book", "list_members", "register_member", "get_member",
        "update_member", "deactivate_member", "list_loans", "borrow_book",
        "get_loan", "return_loan", "renew_loan", "list_reservations",
        "create_reservation", "get_reservation", "cancel_reservation",
        "list_fines", "get_fine", "calculate_fine", "pay_fine",
        "list_categories", "create_category", "get_category", "list_authors",
        "create_author", "get_author",
    ),
    "notifications": (
        "list_notifications", "send_notification",
        "send_email_notification", "send_sms_notification",
    ),
    "external_integrations": (
        "lookup_book_by_isbn", "verify_student_enrollment",
    ),
    "payments": ("initiate_mpesa_payment",),
    "ai_features": (
        "get_book_recommendations", "search_books", "forecast_book_demand",
        "suggest_book_categories", "chat_with_library_assistant",
    ),
    "database": ("check_database_health",),
}

REQUIRES = (
    "auth.interface",
    "core_library.interface",
    "notifications.interface",
    "external_integrations.interface",
    "payments.interface",
    "ai_features.interface",
    "database.interface",
    "library-openapi-spec.yaml",
)
