# Flask backend

This Flask application implements the 44 operations in the repository's
`library-openapi-spec.yaml`. Routes are written explicitly in
`features/api_gateway/gateway.py`; feature providers are registered in
`app.py`. Each feature's `interface.py` lists its public functions and
dependencies, while implementation is kept in separate modules:

| Feature | Contract | Implementation |
| --- | --- | --- |
| API gateway | `features/api_gateway/interface.py` | `gateway.py`, `gateway_services.py` |
| Authentication | `features/auth/interface.py` | `authentication.py` |
| Core library | `features/core_library/interface.py` | `library_services.py` |
| Database boundary | `features/database/interface.py` | `repository.py` (no database connection) |
| External integrations | `features/external_integrations/interface.py` | `open_library.py`, `student_registry.py` |
| AI features | `features/ai_features/interface.py` | `gemini_ai.py`, `ai_adapter.py` |
| Notifications | `features/notifications/interface.py` | `gmail_smtp.py` |
| Payments | `features/payments/interface.py` | `daraja_payments.py` |
| Background operations | `features/background_ops/interface.py` | `scheduled_jobs.py` |

Both the documented `/v1/...` paths and unprefixed local paths are available.

## Run and test

From this directory:

```powershell
python -m pip install -r requirements.txt
Copy-Item .env.example .env
# Edit .env and replace the local JWT_SECRET_KEY placeholder.
python app.py
```

`app.py` loads `.env` from this Flask directory using `python-dotenv`. Existing
environment variables take precedence over values in the file. The repository
root `.gitignore` already excludes `.env` and other `.env.*` files while
allowing the safe `.env.example` template.

Run tests with:

```powershell
python -m pytest -q
```

## Reach Flask through ngrok

Postman Web and Safaricom cannot call `localhost` on your computer. ngrok
provides a public HTTPS reverse tunnel to the locally running Flask server:

```text
Postman Web or Safaricom
        -> https://broiling-carol-repressed.ngrok-free.dev
        -> ngrok tunnel
        -> http://127.0.0.1:3000
        -> Flask
```

Start the services in two PowerShell windows, keeping both open:

1. In the Flask project directory, start the API:

   ```powershell
   python app.py
   ```

   Confirm it responds at `http://127.0.0.1:3000/health`.

2. In a second window, start ngrok and forward public traffic to Flask's port:

   ```powershell
   ngrok http 3000 --url=https://broiling-carol-repressed.ngrok-free.dev
   ```

   If PowerShell says `ngrok` is not recognized, invoke the installed executable
   by its full path. On the current machine it was installed at:

   ```powershell
   & "C:\Program Files\WindowsApps\ngrok.ngrok_3.39.11.0_x64__1g87z0zv29zzc\ngrok.exe" http 3000 --url=https://broiling-carol-repressed.ngrok-free.dev
   ```

   Confirm the public tunnel by opening
   `https://broiling-carol-repressed.ngrok-free.dev/health`; it should return
   the Flask health response. The ngrok domain stays the same, but the tunnel
   only works while ngrok and Flask are running.

Use these different URLs for the two purposes:

```text
Postman collection baseUrl:
https://broiling-carol-repressed.ngrok-free.dev/v1

MPESA_CALLBACK_URL in .env:
https://broiling-carol-repressed.ngrok-free.dev/internal/payments/mpesa/callback
```

Postman calls the public API through `/v1`. Daraja calls the internal callback
route after an STK Push. The Flask app includes the configured callback token
automatically. Requests from Flask out to Gemini, Gmail, and Daraja use their
own service connections; those outbound calls do not pass through ngrok.

## Local API testing without a database

The OpenAPI-schema-backed mock repository is disabled by default. To enable it
for local Postman testing, set `MOCK_DATABASE_ENABLED=1` in `.env`:

```dotenv
MOCK_DATABASE_ENABLED=1
```

Restart Flask after editing `.env` for changes to take effect.

The mock repository generates record fields from `library-openapi-spec.yaml`,
then adds a few linked synthetic members, books, loans, reservations, and fines
for realistic endpoint flows. It exists only in memory and resets whenever the
Flask process restarts. It is not a database implementation and must not be
enabled in production.

Demo sign-in credentials:

| Role | Email | Password |
| --- | --- | --- |
| Member | `student1@example.com` | `password` |
| Librarian | `librarian@example.com` | `password` |

In Postman, sign in with `POST http://127.0.0.1:3000/v1/auth/login`, then use
the returned token as a Bearer token for protected requests. These credentials
and data are synthetic and only available when mock mode is enabled.

Import [LBMS-Flask-API.postman_collection.json](./LBMS-Flask-API.postman_collection.json)
into Postman to test all 44 OpenAPI operations. The collection defaults to the
ngrok URL `https://broiling-carol-repressed.ngrok-free.dev/v1`; keep Flask and
the ngrok tunnel running. Its login requests save member and librarian tokens,
and its create requests save IDs used by later requests. Run requests in order.
The M-Pesa, Gmail, and Gemini requests can call external services; read their
request descriptions before sending them. Restart Flask to reset the
in-memory mock data.

The mock repository covers database reads and writes. Gemini, Gmail SMTP,
Daraja/M-Pesa, and Open Library remain separate integrations and require their
own configuration for successful live calls. SMS operations return `503`
because Gmail SMTP cannot deliver SMS and no SMS provider is configured.
Student enrollment uses a small local mock set in mock mode.

The test suite injects a fake repository and mock service responses from
`tests/`. Production code does not seed data or open a database connection.
Until a database team supplies and injects a `LibraryRepository` implementation,
database-backed operations return `503`, and `/health` reports the database as
unavailable. The repository adapter must implement the `LibraryRepository`
Protocol in `features/database/interface.py`, including transactions,
credential lookup, and health reporting. Repository access helpers live in
`features/database/repository.py`.

## Configuration

Set configuration through environment variables; never commit credential
values.

| Variable | Purpose |
| --- | --- |
| `JWT_SECRET_KEY` | Required to issue or validate bearer tokens. |
| `JWT_ACCESS_TOKEN_MINUTES` | JWT lifetime; defaults to `60`. |
| `LOAN_PERIOD_DAYS` | Loan period; defaults to `14`. |
| `MAX_LOAN_RENEWALS` | Renewal limit; defaults to `2`. |
| `FINE_PER_DAY` | Fine rate in KES; defaults to `10`. |
| `DUE_DATE_REMINDER_DAYS` | Reminder window before a loan is due; defaults to `2` days. |
| `GEMINI_API_KEY` | Gemini API credential. |
| `GEMINI_MODEL` | Gemini model; defaults to `gemini-3.5-flash-lite`. |
| `GEMINI_REQUEST_TIMEOUT` | Gemini request timeout in seconds; defaults to `25`. |
| `GMAIL_SMTP_HOST` | Gmail SMTP host; defaults to `smtp.gmail.com`. |
| `GMAIL_SMTP_PORT` | SMTP submission port; defaults to `587` with STARTTLS. |
| `GMAIL_SMTP_USERNAME` | Gmail account used to authenticate to SMTP. |
| `GMAIL_SMTP_PASSWORD` | Google App Password (not the Gmail account password). |
| `GMAIL_FROM_EMAIL` | Sender address; defaults to `GMAIL_SMTP_USERNAME`. |
| `GMAIL_SMTP_TIMEOUT` | SMTP connection timeout in seconds; defaults to `15`. |
| `MPESA_BASE_URL` | Daraja API base URL; defaults to the sandbox. |
| `MPESA_CONSUMER_KEY` / `MPESA_CONSUMER_SECRET` | Daraja sandbox credentials. |
| `MPESA_SHORTCODE` / `MPESA_PASSKEY` | Daraja STK Push settings. |
| `MPESA_CALLBACK_URL` | Public HTTPS URL ending in `/internal/payments/mpesa/callback`; `localhost` is not reachable by Daraja. |
| `MPESA_CALLBACK_TOKEN` | Optional local shared secret. If set, the app appends it to the Daraja callback URL as a `token` query parameter. |
| `MPESA_TRANSACTION_TYPE` | Daraja transaction type; defaults to `CustomerPayBillOnline`. |
| `EXTERNAL_REQUEST_TIMEOUT` | Open Library/Daraja timeout in seconds; defaults to `8`. |
| `STUDENT_REGISTRY_MOCK_RECORDS_JSON` | Optional local/demo-only JSON map of registration numbers to enrollment results. No real student-registry integration is available. |
| `OPEN_LIBRARY_BOOKS_URL` | Open Library ISBN URL template; normally left at its built-in default. |

### External service contracts

- **Gemini:** the backend sends catalog-only context and receives JSON for
  recommendations, search, forecasting, categorization, and support chat.
  Forecasts and suggestions are advisory; the AI cannot write catalog changes.
- **Gmail SMTP:** email notifications use `smtp.gmail.com:587` with STARTTLS.
  Configure a Google App Password in `GMAIL_SMTP_PASSWORD`; do not use your
  normal Gmail password. Email delivery is live; SMS routes return `503` until
  an SMS provider is selected.
- **M-Pesa:** STK Push uses the Daraja sandbox by default. Configure a public
  HTTPS URL pointing to `POST /internal/payments/mpesa/callback`. For a local
  Flask server, use a tunnel with a stable/reserved hostname; a plain localhost
  URL cannot receive callbacks from Daraja. If the tunnel hostname changes,
  update `MPESA_CALLBACK_URL`. The app adds `MPESA_CALLBACK_TOKEN` to the URL
  when configured. Before
  changing a fine to paid, the callback confirms the checkout result through
  Daraja's STK Query API. The internal callback is not part of the shared
  OpenAPI contract.
- **ISBN metadata:** Open Library's public Books API is queried by ISBN.
- **Student verification:** no Kisii student-registry API was supplied. The
  feature returns `503` unless a test adapter or explicit local mock map is
  provided; it does not invent enrollment results.
- **Scheduled jobs:** an external scheduler should call
  `features.background_ops.scheduled_jobs.run_daily_jobs`. The function contract
  is listed in `features/background_ops/interface.py`. It marks overdue loans,
  creates or updates overdue fines through repository operations, and sends
  idempotent due-date reminders through the notification feature. No scheduler
  process is started by Flask.

## Architecture boundary

Feature services call database operations through `features/database/repository.py`.
The required repository contract is listed in `features/database/interface.py`;
neither module contains an ORM,
connection, schema, or production mock. Tests alone define an in-memory fake.
This keeps feature code runnable against an agreed interface while database
developers can implement persistence independently.
