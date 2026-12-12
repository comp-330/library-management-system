import re

from app import create_app


def test_health_endpoint():
    app = create_app({"TESTING": True})
    app.extensions["database_health"] = lambda: {"status": "connected"}
    client = app.test_client()

    response = client.get("/health")
    assert response.status_code == 200
    assert response.get_json() == {"status": "ok", "database": "connected"}

    versioned = client.get("/v1/health")
    assert versioned.status_code == 200


def test_shared_error_payload():
    app = create_app({"TESTING": True})
    response = app.test_client().get("/missing-route")
    assert response.status_code == 404
    payload = response.get_json()
    assert payload["code"] == "NOT_FOUND"
    assert "message" in payload


def test_contract_registers_all_documented_operations():
    app = create_app({"TESTING": True})
    rules = [rule.rule for rule in app.url_map.iter_rules()]

    assert "/health" in rules
    assert "/auth/login" in rules
    assert "/books/<int:bookId>" in rules
    assert "/external/students/verify" in rules
    assert "/payments/mpesa/initiate" in rules
    assert "/ai/recommendations/<int:memberId>" in rules
    assert "/v1/notifications/sms" in rules
    assert app.extensions["openapi_operation_count"] == 44


def test_all_openapi_operations_have_explicit_flask_routes_and_providers(app):
    contract = app.extensions["openapi_contract"]
    routes = {
        (rule.rule, method, rule.endpoint)
        for rule in app.url_map.iter_rules()
        for method in rule.methods
        if method not in {"HEAD", "OPTIONS"}
    }
    provider_ids = set(app.extensions["lbms_feature_providers"])
    operation_count = 0

    for path, path_item in contract["paths"].items():
        for method, operation in path_item.items():
            if method not in {"get", "post", "put", "patch", "delete"}:
                continue
            flask_path = re.sub(
                r"\{([^}]+)\}",
                lambda match: (
                    f"<{match.group(1)}>"
                    if match.group(1) == "isbn"
                    else f"<int:{match.group(1)}>"
                ),
                path,
            )
            operation_id = operation["operationId"]
            endpoint = f"api_gateway.{operation_id}"
            assert (flask_path, method.upper(), endpoint) in routes
            if operation_id != "checkHealth":
                assert operation_id in provider_ids
            operation_count += 1

    assert operation_count == 44


def test_feature_interfaces_list_contracts_without_holding_adapters():
    from features.ai_features import ai_adapter, gemini_ai
    from features.ai_features import interface as ai_contract
    from features.payments import daraja_payments
    from features.payments import interface as payments_contract

    assert "search_books" in ai_contract.PROVIDES
    assert not hasattr(ai_contract, "search_books")
    assert callable(gemini_ai.search_books)
    assert callable(ai_adapter.generate_json)

    assert "initiate_mpesa_payment" in payments_contract.PROVIDES
    assert not hasattr(payments_contract, "initiate_mpesa_payment")
    assert callable(daraja_payments.initiate_mpesa_payment)


def test_public_login_validates_required_contract_fields():
    app = create_app({"TESTING": True})
    response = app.test_client().post("/auth/login", json={})
    assert response.status_code == 400
    assert response.get_json()["code"] == "BAD_REQUEST"


def test_dotenv_settings_load_and_existing_environment_values_take_precedence(
    tmp_path,
    monkeypatch,
):
    from app import _load_dotenv

    dotenv_file = tmp_path / ".env"
    dotenv_file.write_text("JWT_ACCESS_TOKEN_MINUTES=41\n", encoding="utf-8")
    monkeypatch.delenv("JWT_ACCESS_TOKEN_MINUTES", raising=False)

    _load_dotenv(dotenv_file)
    assert create_app({"TESTING": True}).config["JWT_ACCESS_TOKEN_MINUTES"] == 41

    monkeypatch.setenv("JWT_ACCESS_TOKEN_MINUTES", "51")
    _load_dotenv(dotenv_file)
    assert create_app({"TESTING": True}).config["JWT_ACCESS_TOKEN_MINUTES"] == 51


def test_protected_route_requires_bearer_token():
    app = create_app({"TESTING": True})
    response = app.test_client().get("/books")
    assert response.status_code == 401
    assert response.get_json()["code"] == "UNAUTHORIZED"


def test_registered_feature_provider_handles_login(app):
    from features.api_gateway.gateway_services import register_feature_provider

    register_feature_provider("login", lambda _payload: {
        "token": "test-token",
        "memberId": 1,
        "role": "member",
    }, app)

    response = app.test_client().post(
        "/auth/login",
        json={"email": "student1@example.com", "password": "password"},
    )
    assert response.status_code == 200
    assert response.get_json()["token"] == "test-token"


def test_login_issues_token_accepted_by_protected_route(client):
    login_response = client.post(
        "/auth/login",
        json={"email": "student1@example.com", "password": "password"},
    )
    assert login_response.status_code == 200
    credentials = login_response.get_json()
    assert credentials["memberId"] == 1
    assert credentials["role"] == "member"

    books_response = client.get(
        "/books",
        headers={"Authorization": f"Bearer {credentials['token']}"},
    )
    assert books_response.status_code == 200
    assert books_response.get_json()["data"][0]["title"] == "Learning Python"


def test_member_cannot_list_all_member_profiles(client, auth_headers):
    response = client.get("/members", headers=auth_headers)
    assert response.status_code == 403
    assert response.get_json()["code"] == "FORBIDDEN"


def test_ai_inventory_operations_require_librarian_role(client, auth_headers):
    forecast = client.get("/ai/forecast/demand", headers=auth_headers)
    categorize = client.post(
        "/ai/categorize",
        json={"title": "Learning Python"},
        headers=auth_headers,
    )
    assert forecast.status_code == 403
    assert categorize.status_code == 403


def test_ai_search_calls_gemini_adapter_and_returns_catalog_records(
    app,
    client,
    auth_headers,
    monkeypatch,
):
    from features.ai_features import ai_adapter

    app.config["GEMINI_API_KEY"] = "test-gemini-key"

    class MockResponse:
        ok = True
        status_code = 200

        def json(self):
            return {
                "candidates": [
                    {"content": {"parts": [{"text": "[1]"}]}}
                ]
            }

    monkeypatch.setattr(
        ai_adapter.requests,
        "post",
        lambda *args, **kwargs: MockResponse(),
    )
    response = client.get(
        "/ai/search?q=python",
        headers=auth_headers,
    )
    assert response.status_code == 200
    assert response.get_json() == [
        {
            "id": 1,
            "title": "Learning Python",
            "isbn": "9780000000001",
            "description": "A test catalog record",
            "publisher": "Example Press",
            "categoryId": 1,
            "authorIds": [1],
        }
    ]


def test_ai_request_logs_upstream_status_without_exposing_provider_response(
    app,
    client,
    auth_headers,
    monkeypatch,
    caplog,
):
    import logging

    from features.ai_features import ai_adapter

    app.config["GEMINI_API_KEY"] = "test-gemini-key"

    class MockResponse:
        ok = False
        status_code = 400

    monkeypatch.setattr(
        ai_adapter.requests,
        "post",
        lambda *args, **kwargs: MockResponse(),
    )
    with caplog.at_level(logging.ERROR):
        response = client.get("/ai/search?q=python", headers=auth_headers)

    assert response.status_code == 502
    assert "Gemini API returned HTTP 400" in caplog.text


def test_public_catalog_routes_match_openapi_security(client):
    for path in ("/categories", "/categories/1", "/authors", "/authors/1"):
        response = client.get(path)
        assert response.status_code == 200, path


def test_member_registration_uses_registry_mock_and_hashes_password(client, app):
    response = client.post(
        "/members",
        json={
            "regNo": "CS/0001/2022",
            "fullName": "Another Student",
            "email": "another@example.com",
            "password": "secret-password",
        },
    )
    assert response.status_code == 409

    app.config["STUDENT_REGISTRY_MOCK_RECORDS"] = {"CS/0002/2022": True}
    response = client.post(
        "/members",
        json={
            "regNo": "CS/0002/2022",
            "fullName": "Another Student",
            "email": "another@example.com",
            "password": "secret-password",
        },
    )
    assert response.status_code == 201
    member = response.get_json()
    assert member["regNo"] == "CS/0002/2022"
    assert "passwordHash" not in member
    assert "password" not in member


def test_librarian_can_create_book_but_member_cannot(client, auth_headers, librarian_headers):
    data = {"title": "New Book", "totalCopies": 2}
    denied = client.post("/books", json=data, headers=auth_headers)
    assert denied.status_code == 403

    created = client.post("/books", json=data, headers=librarian_headers)
    assert created.status_code == 201
    assert created.get_json()["availableCopies"] == 2


def test_malformed_fine_payment_body_does_not_mark_fine_paid(app, client, auth_headers):
    response = client.post(
        "/fines/1/pay",
        data="{",
        content_type="application/json",
        headers=auth_headers,
    )
    assert response.status_code == 400
    assert app.extensions["library_repository"].get_record("fines", 1)["status"] == "unpaid"


def test_unconfigured_database_is_explicitly_unavailable():
    app = create_app(
        {
            "TESTING": True,
            "JWT_SECRET_KEY": "test",
            "MOCK_DATABASE_ENABLED": False,
        }
    )
    response = app.test_client().get("/health")
    assert response.status_code == 503
    assert response.get_json()["code"] == "SERVICE_UNAVAILABLE"


def test_openapi_mock_database_can_run_api_without_a_real_database():
    app = create_app(
        {
            "TESTING": True,
            "JWT_SECRET_KEY": "test-only-signing-secret",
            "MOCK_DATABASE_ENABLED": True,
        }
    )
    client = app.test_client()

    health = client.get("/health")
    assert health.status_code == 200
    assert health.get_json() == {"status": "ok", "database": "connected"}

    login_response = client.post(
        "/auth/login",
        json={"email": "student1@example.com", "password": "password"},
    )
    assert login_response.status_code == 200
    token = login_response.get_json()["token"]
    catalog = client.get(
        "/books",
        headers={"Authorization": f"Bearer {token}"},
    )
    assert catalog.status_code == 200
    assert len(catalog.get_json()["data"]) == 3

    registration = client.post(
        "/members",
        json={
            "regNo": "CS/0002/2022",
            "fullName": "Another Demo Student",
            "email": "another.student@example.test",
            "password": "password",
        },
    )
    assert registration.status_code == 201

    repository = app.extensions["library_repository"]
    assert repository.get_record("books", 1)["categoryId"] == 1
    assert repository.get_record("loans", 1)["memberId"] == 1
    assert repository.get_record("fines", 1)["loanId"] == 1


def test_mpesa_initiation_uses_sandbox_adapter_and_saves_checkout(
    app,
    client,
    auth_headers,
    monkeypatch,
):
    from features.payments import daraja_payments as payments

    app.config.update(
        MPESA_CONSUMER_KEY="sandbox-key",
        MPESA_CONSUMER_SECRET="sandbox-secret",
        MPESA_SHORTCODE="174379",
        MPESA_PASSKEY="sandbox-passkey",
        MPESA_CALLBACK_URL="https://example.test/internal/payments/mpesa/callback",
        MPESA_CALLBACK_TOKEN="test-callback-token",
    )
    sent_requests = []

    class MockResponse:
        ok = True
        status_code = 200

        def __init__(self, value):
            self.value = value

        def json(self):
            return self.value

    monkeypatch.setattr(
        payments.requests,
        "get",
        lambda *args, **kwargs: MockResponse({"access_token": "sandbox-access"}),
    )
    monkeypatch.setattr(
        payments.requests,
        "post",
        lambda *args, **kwargs: (
            sent_requests.append(kwargs)
            or MockResponse(
                {"CheckoutRequestID": "ws_CO_test", "MerchantRequestID": "merchant_test"}
            )
        ),
    )

    response = client.post(
        "/payments/mpesa/initiate",
        json={"fineId": 1, "phone": "0700000000"},
        headers=auth_headers,
    )
    assert response.status_code == 202
    assert response.get_json() == {"checkoutRequestId": "ws_CO_test"}
    assert sent_requests[0]["json"]["CallBackURL"] == (
        "https://example.test/internal/payments/mpesa/callback"
        "?token=test-callback-token"
    )
    repository = app.extensions["library_repository"]
    assert repository.records["mpesaPayments"][0]["status"] == "pending"


def test_mpesa_stk_rejection_logs_safe_provider_details(
    app,
    client,
    auth_headers,
    monkeypatch,
    caplog,
):
    import logging

    from features.payments import daraja_payments as payments

    app.config.update(
        MPESA_CONSUMER_KEY="sandbox-key",
        MPESA_CONSUMER_SECRET="sandbox-secret",
        MPESA_SHORTCODE="174379",
        MPESA_PASSKEY="sandbox-passkey",
        MPESA_CALLBACK_URL="https://example.test/internal/payments/mpesa/callback",
        MPESA_CALLBACK_TOKEN="test-callback-token",
    )

    class OAuthResponse:
        ok = True
        status_code = 200

        def json(self):
            return {"access_token": "sandbox-access"}

    class RejectedResponse:
        ok = False
        status_code = 404

        def json(self):
            return {
                "errorCode": "404.001",
                "errorMessage": "Rejected sandbox-passkey for 254700000000",
            }

    monkeypatch.setattr(
        payments.requests,
        "get",
        lambda *args, **kwargs: OAuthResponse(),
    )
    monkeypatch.setattr(
        payments.requests,
        "post",
        lambda *args, **kwargs: RejectedResponse(),
    )

    with caplog.at_level(logging.ERROR):
        response = client.post(
            "/payments/mpesa/initiate",
            json={"fineId": 1, "phone": "254700000000"},
            headers=auth_headers,
        )

    assert response.status_code == 503
    assert "Daraja STK Push returned HTTP 404, provider code 404.001" in caplog.text
    assert "Rejected [redacted] for [redacted]" in caplog.text
    assert "sandbox-passkey" not in caplog.text
    assert "254700000000" not in caplog.text


def test_mpesa_callback_confirms_status_and_marks_fine_paid(app, client, monkeypatch):
    from features.payments import daraja_payments as payments

    app.config.update(
        MPESA_CONSUMER_KEY="sandbox-key",
        MPESA_CONSUMER_SECRET="sandbox-secret",
        MPESA_SHORTCODE="174379",
        MPESA_PASSKEY="sandbox-passkey",
        MPESA_CALLBACK_TOKEN="test-callback-token",
    )
    repository = app.extensions["library_repository"]
    repository.create_record(
        "mpesaPayments",
        {
            "fineId": 1,
            "memberId": 1,
            "checkoutRequestId": "ws_CO_test",
            "status": "pending",
        },
    )

    class MockResponse:
        ok = True
        status_code = 200

        def json(self):
            return {"access_token": "sandbox-access"}

    class QueryResponse(MockResponse):
        def json(self):
            return {"ResultCode": 0}

    monkeypatch.setattr(
        payments.requests,
        "get",
        lambda *args, **kwargs: MockResponse(),
    )
    monkeypatch.setattr(
        payments.requests,
        "post",
        lambda *args, **kwargs: QueryResponse(),
    )

    response = client.post(
        "/internal/payments/mpesa/callback?token=test-callback-token",
        json={
            "Body": {
                "stkCallback": {
                    "CheckoutRequestID": "ws_CO_test",
                    "ResultCode": 0,
                    "ResultDesc": "Success",
                    "CallbackMetadata": {
                        "Item": [{"Name": "MpesaReceiptNumber", "Value": "QJK1ABC234"}]
                    },
                }
            }
        },
    )
    assert response.status_code == 200
    assert repository.get_record("fines", 1)["status"] == "paid"
    assert repository.get_record("mpesaPayments", 1)["mpesaReceipt"] == "QJK1ABC234"


def test_daily_job_issues_one_overdue_fine_idempotently(app):
    from datetime import date, timedelta

    from features.background_ops.scheduled_jobs import issue_overdue_fines

    repository = app.extensions["library_repository"]
    repository.create_record(
        "loans",
        {
            "id": 2,
            "bookId": 1,
            "memberId": 1,
            "dueDate": (date(2026, 4, 10) - timedelta(days=3)).isoformat(),
            "status": "active",
        },
    )
    with app.app_context():
        first = issue_overdue_fines(date(2026, 4, 10))
        second = issue_overdue_fines(date(2026, 4, 10))

    assert first == {
        "overdueLoansUpdated": 1,
        "finesCreated": 1,
        "finesUpdated": 0,
    }
    assert second["finesCreated"] == 0
    assert second["finesUpdated"] == 1
    loan = repository.list_records("loans")[0]
    assert loan["status"] == "overdue"
    fine = repository.list_records("fines", {"loanId": loan["id"]})[0]
    assert fine["amount"] == 30


def test_due_date_job_uses_notification_interface_and_avoids_duplicate_sends(
    app,
    monkeypatch,
):
    from datetime import date, timedelta

    from features.background_ops.scheduled_jobs import send_due_date_reminders
    from features.notifications import gmail_smtp as notification_interface

    repository = app.extensions["library_repository"]
    repository.create_record(
        "loans",
        {
            "id": 2,
            "bookId": 1,
            "memberId": 1,
            "dueDate": (date(2026, 4, 10) + timedelta(days=1)).isoformat(),
            "status": "active",
        },
    )

    class MockSMTP:
        def __init__(self, *args, **kwargs):
            pass

        def __enter__(self):
            return self

        def __exit__(self, *_args):
            return False

        def ehlo(self):
            return None

        def starttls(self, **_kwargs):
            return None

        def login(self, *_args):
            return None

        def send_message(self, _message):
            return None

    monkeypatch.setattr(
        notification_interface.smtplib,
        "SMTP",
        MockSMTP,
    )
    app.config.update(
        GMAIL_SMTP_USERNAME="librarian@example.com",
        GMAIL_SMTP_PASSWORD="test-app-password",
        GMAIL_FROM_EMAIL="librarian@example.com",
    )
    with app.app_context():
        first = send_due_date_reminders(date(2026, 4, 10))
        second = send_due_date_reminders(date(2026, 4, 10))

    assert first == {"remindersSent": 1, "skippedWithoutContact": 0}
    assert second == {"remindersSent": 0, "skippedWithoutContact": 0}
    assert len(repository.list_records("notifications")) == 1


def test_email_notification_uses_gmail_smtp_and_sms_returns_503(
    app,
    client,
    librarian_headers,
    monkeypatch,
):
    from features.notifications import gmail_smtp

    sent_messages = []

    class MockSMTP:
        def __init__(self, *args, **kwargs):
            pass

        def __enter__(self):
            return self

        def __exit__(self, *_args):
            return False

        def ehlo(self):
            return None

        def starttls(self, **_kwargs):
            return None

        def login(self, *_args):
            return None

        def send_message(self, message):
            sent_messages.append(message)

    monkeypatch.setattr(gmail_smtp.smtplib, "SMTP", MockSMTP)
    app.config.update(
        GMAIL_SMTP_USERNAME="librarian@example.com",
        GMAIL_SMTP_PASSWORD="test-app-password",
        GMAIL_FROM_EMAIL="librarian@example.com",
    )

    email_response = client.post(
        "/notifications/email",
        json={
            "memberId": 1,
            "subject": "Library notice",
            "message": "Your reserved book is ready.",
        },
        headers=librarian_headers,
    )
    assert email_response.status_code == 202
    assert sent_messages[0]["To"] == "student1@example.com"
    assert sent_messages[0]["Subject"] == "Library notice"

    sms_response = client.post(
        "/notifications/sms",
        json={"memberId": 1, "message": "Your book is ready."},
        headers=librarian_headers,
    )
    assert sms_response.status_code == 503
    assert sms_response.get_json()["code"] == "SERVICE_UNAVAILABLE"
