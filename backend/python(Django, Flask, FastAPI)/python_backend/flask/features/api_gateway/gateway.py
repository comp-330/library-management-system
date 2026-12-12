"""Explicit Flask routes for the Library API gateway.

The OpenAPI file is documentation and the contract. These route definitions
are deliberately written directly in Flask so the gateway is easy to explain
and debug. Feature contracts live in interface.py; app.py registers their
separate implementation modules.
"""

from __future__ import annotations

from typing import Any

from flask import Blueprint, current_app, jsonify, request
from werkzeug.exceptions import BadRequest

from .gateway_services import (
    APIError,
    invoke_feature,
    normalize_pagination,
    register_error_handlers,
)


gateway_blueprint = Blueprint("api_gateway", __name__)


def _json_body(required_fields: tuple[str, ...] = ()) -> dict[str, Any]:
    """Read a JSON object and reject a non-object body or missing required fields."""
    if not request.get_data(cache=True):
        body = {}
    elif not request.is_json:
        raise APIError("BAD_REQUEST", "Content-Type must be application/json", 400)
    else:
        try:
            body = request.get_json()
        except BadRequest:
            raise APIError("BAD_REQUEST", "Request body contains invalid JSON", 400)
    if not isinstance(body, dict):
        raise APIError("BAD_REQUEST", "The request body must be a JSON object", 400)
    for field in required_fields:
        if field not in body:
            raise APIError("BAD_REQUEST", f"Missing required body field: {field}", 400)
    return body


def _pagination() -> dict[str, int]:
    """Read page and limit query values and return page, limit, and row offset."""
    page, limit, offset = normalize_pagination(
        request.args.get("page"),
        request.args.get("limit"),
    )
    return {"page": page, "limit": limit, "offset": offset}


def _query_payload() -> dict[str, Any]:
    """Copy query-string values into a feature payload and add pagination values."""
    payload = dict(request.args)
    payload["_pagination"] = _pagination()
    return payload


def _require_auth(payload: dict[str, Any] | None = None) -> dict[str, Any]:
    """Require a bearer token and attach its validated identity when available."""
    payload = payload or {}
    authorization = request.headers.get("Authorization", "")
    if not authorization.startswith("Bearer ") or not authorization[7:].strip():
        raise APIError("UNAUTHORIZED", "Missing or invalid bearer token", 401)

    providers = current_app.extensions.get("lbms_feature_providers", {})
    validator = providers.get("auth.validate_bearer_token")
    if not callable(validator):
        raise APIError("SERVICE_UNAVAILABLE", "Authentication is not configured", 503)
    identity = validator(authorization[7:].strip())
    if not isinstance(identity, dict):
        raise APIError("UNAUTHORIZED", "Bearer token is invalid or expired", 401)
    payload["_identity"] = identity
    return payload


def _dispatch(operation_id: str, payload: dict[str, Any], status: int = 200):
    """Call the registered feature provider and convert its result to a Flask response."""
    result = invoke_feature(operation_id, payload)
    if isinstance(result, tuple) and len(result) == 2:
        body, result_status = result
        if isinstance(result_status, int):
            if result_status == 204:
                return "", 204
            return jsonify(body), result_status
    if status == 204:
        return "", 204
    return jsonify(result), status


# System

@gateway_blueprint.get("/health")
def checkHealth():
    """Return API and database health; this public endpoint does not require a token."""
    database_health = current_app.extensions.get("database_health")
    try:
        database_status = (
            database_health().get("status", "disconnected")
            if callable(database_health)
            else "unavailable"
        )
    except APIError as error:
        if error.code != "SERVICE_UNAVAILABLE":
            raise
        database_status = "unavailable"
    status = 200 if database_status == "connected" else 503
    if status != 200:
        return jsonify(
            code="SERVICE_UNAVAILABLE",
            message="The database repository is unavailable",
        ), status
    return jsonify(
        status="ok",
        database=database_status,
    ), status


# Authentication

@gateway_blueprint.post("/auth/login")
def login():
    """Validate login credentials and pass them to the authentication feature."""
    return _dispatch("login", _json_body(("email", "password")), 200)


# Books

@gateway_blueprint.get("/books")
def listBooks():
    """List or search books using query filters and pagination; requires authentication."""
    payload = _require_auth(_query_payload())
    return _dispatch("listBooks", payload, 200)


@gateway_blueprint.post("/books")
def createBook():
    """Validate a new book's required title and delegate creation; requires authentication."""
    payload = _require_auth(_json_body(("title",)))
    return _dispatch("createBook", payload, 201)


@gateway_blueprint.get("/books/<int:bookId>")
def getBook(bookId):
    """Fetch one book by its integer ID; requires authentication."""
    payload = _require_auth({"bookId": bookId})
    return _dispatch("getBook", payload, 200)


@gateway_blueprint.put("/books/<int:bookId>")
def replaceBook(bookId):
    """Replace a book using its ID and a complete book body; requires authentication."""
    payload = _require_auth({"bookId": bookId, **_json_body(("title",))})
    return _dispatch("replaceBook", payload, 200)


@gateway_blueprint.patch("/books/<int:bookId>")
def updateBook(bookId):
    """Apply a partial book update using its ID and supplied fields; requires authentication."""
    payload = _require_auth({"bookId": bookId, **_json_body()})
    return _dispatch("updateBook", payload, 200)


@gateway_blueprint.delete("/books/<int:bookId>")
def deleteBook(bookId):
    """Delete a book by ID and return the contract's empty 204 response."""
    payload = _require_auth({"bookId": bookId})
    return _dispatch("deleteBook", payload, 204)


# Members

@gateway_blueprint.get("/members")
def listMembers():
    """List members with pagination; requires authentication and feature authorization."""
    payload = _require_auth(_query_payload())
    return _dispatch("listMembers", payload, 200)


@gateway_blueprint.post("/members")
def registerMember():
    """Register a member from the required profile fields without bearer authentication."""
    return _dispatch("registerMember", _json_body(("regNo", "fullName", "email")), 201)


@gateway_blueprint.get("/members/<int:memberId>")
def getMember(memberId):
    """Fetch a member by ID; requires authentication and ownership authorization."""
    payload = _require_auth({"memberId": memberId})
    return _dispatch("getMember", payload, 200)


@gateway_blueprint.patch("/members/<int:memberId>")
def updateMember(memberId):
    """Update supplied member fields by ID; requires authentication."""
    payload = _require_auth({"memberId": memberId, **_json_body()})
    return _dispatch("updateMember", payload, 200)


@gateway_blueprint.post("/members/<int:memberId>/deactivate")
def deactivateMember(memberId):
    """Request member deactivation by ID; requires authentication."""
    payload = _require_auth({"memberId": memberId})
    return _dispatch("deactivateMember", payload, 200)


# Loans

@gateway_blueprint.get("/loans")
def listLoans():
    """List loans with query filters and pagination; requires authentication."""
    payload = _require_auth(_query_payload())
    return _dispatch("listLoans", payload, 200)


@gateway_blueprint.post("/loans")
def borrowBook():
    """Request a loan for the supplied book and member IDs; requires authentication."""
    payload = _require_auth(_json_body(("bookId", "memberId")))
    return _dispatch("borrowBook", payload, 201)


@gateway_blueprint.get("/loans/<int:loanId>")
def getLoan(loanId):
    """Fetch one loan by ID; requires authentication."""
    payload = _require_auth({"loanId": loanId})
    return _dispatch("getLoan", payload, 200)


@gateway_blueprint.post("/loans/<int:loanId>/return")
def returnLoan(loanId):
    """Request return of the specified loan; requires authentication."""
    payload = _require_auth({"loanId": loanId, **_json_body()})
    return _dispatch("returnLoan", payload, 200)


@gateway_blueprint.post("/loans/<int:loanId>/renew")
def renewLoan(loanId):
    """Request renewal of the specified loan; requires authentication."""
    payload = _require_auth({"loanId": loanId})
    return _dispatch("renewLoan", payload, 200)


# Reservations

@gateway_blueprint.get("/reservations")
def listReservations():
    """List reservations with query filters and pagination; requires authentication."""
    payload = _require_auth(_query_payload())
    return _dispatch("listReservations", payload, 200)


@gateway_blueprint.post("/reservations")
def createReservation():
    """Reserve a book for a member using the supplied IDs; requires authentication."""
    payload = _require_auth(_json_body(("bookId", "memberId")))
    return _dispatch("createReservation", payload, 201)


@gateway_blueprint.get("/reservations/<int:reservationId>")
def getReservation(reservationId):
    """Fetch one reservation by ID; requires authentication."""
    payload = _require_auth({"reservationId": reservationId})
    return _dispatch("getReservation", payload, 200)


@gateway_blueprint.delete("/reservations/<int:reservationId>")
def cancelReservation(reservationId):
    """Cancel a reservation by ID and return an empty 204 response."""
    payload = _require_auth({"reservationId": reservationId})
    return _dispatch("cancelReservation", payload, 204)


# Fines

@gateway_blueprint.get("/fines")
def listFines():
    """List fines with query filters and pagination; requires authentication."""
    payload = _require_auth(_query_payload())
    return _dispatch("listFines", payload, 200)


@gateway_blueprint.get("/fines/<int:fineId>")
def getFine(fineId):
    """Fetch one fine by ID; requires authentication."""
    payload = _require_auth({"fineId": fineId})
    return _dispatch("getFine", payload, 200)


@gateway_blueprint.post("/fines/calculate")
def calculateFine():
    """Ask the core-library feature to calculate a fine for a loan."""
    payload = _require_auth(_json_body(("loanId",)))
    return _dispatch("calculateFine", payload, 200)


@gateway_blueprint.post("/fines/<int:fineId>/pay")
def payFine(fineId):
    """Record a fine payment using its ID and optional M-Pesa receipt."""
    payload = _require_auth({"fineId": fineId, **_json_body()})
    return _dispatch("payFine", payload, 200)


# Categories

@gateway_blueprint.get("/categories")
def listCategories():
    """List all public categories."""
    return _dispatch("listCategories", {}, 200)


@gateway_blueprint.post("/categories")
def createCategory():
    """Create a category from its required name; requires authentication."""
    payload = _require_auth(_json_body(("name",)))
    return _dispatch("createCategory", payload, 201)


@gateway_blueprint.get("/categories/<int:categoryId>")
def getCategory(categoryId):
    """Fetch one category by ID without bearer authentication."""
    return _dispatch("getCategory", {"categoryId": categoryId}, 200)


# Authors

@gateway_blueprint.get("/authors")
def listAuthors():
    """List authors with pagination without bearer authentication."""
    return _dispatch("listAuthors", _query_payload(), 200)


@gateway_blueprint.post("/authors")
def createAuthor():
    """Create an author from the required name; requires authentication."""
    payload = _require_auth(_json_body(("name",)))
    return _dispatch("createAuthor", payload, 201)


@gateway_blueprint.get("/authors/<int:authorId>")
def getAuthor(authorId):
    """Fetch one author by ID without bearer authentication."""
    return _dispatch("getAuthor", {"authorId": authorId}, 200)


# Notifications

@gateway_blueprint.get("/notifications")
def listNotifications():
    """List notifications with query filters and pagination; requires authentication."""
    payload = _require_auth(_query_payload())
    return _dispatch("listNotifications", payload, 200)


@gateway_blueprint.post("/notifications")
def sendNotification():
    """Send an email or SMS notification; requires librarian authentication."""
    payload = _require_auth(_json_body(("memberId", "channel", "message")))
    return _dispatch("sendNotification", payload, 201)


@gateway_blueprint.post("/notifications/email")
def sendEmailNotification():
    """Queue an email notification for a member; requires authentication."""
    payload = _require_auth(_json_body(("memberId", "subject", "message")))
    return _dispatch("sendEmailNotification", payload, 202)


@gateway_blueprint.post("/notifications/sms")
def sendSmsNotification():
    """Queue an SMS notification for a member; requires authentication."""
    payload = _require_auth(_json_body(("memberId", "message")))
    return _dispatch("sendSmsNotification", payload, 202)


# External integrations

@gateway_blueprint.get("/external/isbn/<isbn>")
def lookupBookByIsbn(isbn):
    """Look up metadata for the path ISBN through the external-integrations feature."""
    payload = _require_auth({"isbn": isbn})
    return _dispatch("lookupBookByIsbn", payload, 200)


@gateway_blueprint.get("/external/students/verify")
def verifyStudentEnrollment():
    """Verify the required regNo query value through the student-registry feature."""
    reg_no = request.args.get("regNo")
    if not reg_no:
        raise APIError("BAD_REQUEST", "Missing required query parameter: regNo", 400)
    return _dispatch("verifyStudentEnrollment", {"regNo": reg_no}, 200)


# Payments

@gateway_blueprint.post("/payments/mpesa/initiate")
def initiateMpesaPayment():
    """Start an M-Pesa request using fineId and phone; requires authentication."""
    payload = _require_auth(_json_body(("fineId", "phone")))
    return _dispatch("initiateMpesaPayment", payload, 202)


# AI

@gateway_blueprint.get("/ai/recommendations/<int:memberId>")
def getBookRecommendations(memberId):
    """Request book recommendations for the path member ID; requires authentication."""
    payload = _require_auth({"memberId": memberId})
    return _dispatch("getBookRecommendations", payload, 200)


@gateway_blueprint.get("/ai/search")
def searchBooks():
    """Search books using the required natural-language q value; requires authentication."""
    q = request.args.get("q")
    if not q:
        raise APIError("BAD_REQUEST", "Missing required query parameter: q", 400)
    payload = _require_auth({"q": q})
    return _dispatch("searchBooks", payload, 200)


@gateway_blueprint.get("/ai/forecast/demand")
def forecastBookDemand():
    """Request a demand forecast and validate supported category and horizon values."""
    payload = _require_auth(dict(request.args))
    horizon = payload.get("horizonDays")
    if horizon is not None:
        try:
            horizon = int(horizon)
        except (TypeError, ValueError):
            raise APIError("BAD_REQUEST", "horizonDays must be an integer", 400)
        if horizon < 1 or horizon > 365:
            raise APIError("BAD_REQUEST", "horizonDays must be between 1 and 365", 400)
        payload["horizonDays"] = horizon
    category_id = payload.get("categoryId")
    if category_id is not None:
        try:
            payload["categoryId"] = int(category_id)
        except (TypeError, ValueError):
            raise APIError("BAD_REQUEST", "categoryId must be an integer", 400)
        if payload["categoryId"] < 1:
            raise APIError("BAD_REQUEST", "categoryId must be at least 1", 400)
    return _dispatch("forecastBookDemand", payload, 200)


@gateway_blueprint.post("/ai/categorize")
def suggestBookCategories():
    """Request category suggestions for supplied book details; requires authentication."""
    payload = _require_auth(_json_body(("title",)))
    return _dispatch("suggestBookCategories", payload, 200)


@gateway_blueprint.post("/ai/chat")
def chatWithLibraryAssistant():
    """Send a member question to the library assistant feature; requires authentication."""
    payload = _require_auth(_json_body(("message",)))
    return _dispatch("chatWithLibraryAssistant", payload, 200)


def initialize_gateway(app) -> dict:
    """Attach gateway routes and error handlers, then register their /v1 aliases."""

    register_error_handlers(app)
    app.register_blueprint(gateway_blueprint)

    for rule in list(app.url_map.iter_rules()):
        if not rule.endpoint.startswith("api_gateway.") or rule.rule == "/static/<path:filename>":
            continue
        view = app.view_functions[rule.endpoint]
        methods = [method for method in rule.methods if method not in {"HEAD", "OPTIONS"}]
        app.add_url_rule(
            "/v1" + rule.rule,
            endpoint="v1_" + rule.endpoint.split(".", 1)[1],
            view_func=view,
            methods=methods,
        )

    app.extensions["openapi_operation_count"] = sum(
        1
        for rule in app.url_map.iter_rules()
        if rule.endpoint.startswith(("api_gateway.", "v1_"))
        and rule.rule not in {"/static/<path:filename>"}
    ) // 2
    return {}
