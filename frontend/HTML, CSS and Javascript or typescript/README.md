# Kisii University Library frontend

This plain HTML, CSS, and JavaScript frontend uses the canonical contract in
the [comp-330/library-management-system repository](https://github.com/comp-330/library-management-system).
Use the repository root `library-openapi-spec.yaml` as the source of truth; do
not use the older `library-api-sv.yaml` or a separate API specification.

## Run with the contract mock

1. Clone the repository and start the mock from its root:

   ```sh
   npx --yes @stoplight/prism-cli mock library-openapi-spec.yaml --port 4010
   ```

2. In another terminal, from this frontend folder, start a static server:

   ```sh
   python -m http.server 8000 --bind 127.0.0.1
   ```

3. Open `http://localhost:8000`.

`config.js` defaults to the Prism URL, `http://localhost:4010`. Prism serves
contract paths directly, so requests do not include `/v1`. The spec's local
backend URL is `http://localhost:3000/v1`; change the URL in the Connection
panel when connecting to a real backend. The backend must allow browser CORS
requests from the frontend origin.

## API operations used

- `POST /auth/login` with `email` and `password`; the returned `token` is sent
  as a bearer token.
- `GET /categories` and paginated `GET /authors` populate catalog labels.
- `GET /books` uses the contract's `q`, `categoryId`, `page`, `limit`, and
  `sort` query parameters.
- `POST /reservations` sends the selected `bookId` and logged-in `memberId`.
- `POST /loans`, member account endpoints, and fines power the My Library panel.
- AI discovery uses `/ai/search`, `/ai/recommendations/{memberId}`, `/ai/chat`,
  and librarian-only `/ai/forecast/demand`.
- Librarians can add books and view the catalog count; the API remains
  responsible for checking the signed-in user's permissions.

## 12-person code walkthrough

The numbered `CONTRIBUTOR` comments in `app.js`, `index.html`, and `style.css`
divide the frontend into 12 presentation areas. Replace the labels with your
group's real names only after agreeing who is responsible for each area. The
labels are learning/presentation ownership markers; do not use them to claim
work someone did not perform.

| Area | Code to explain | Main responsibility |
| --- | --- | --- |
| 01 | `config.js`, API URL form in `index.html`, URL handler in `app.js` | Choose, validate, and save the API base URL. |
| 02 | `elements` and `state` in `app.js` | Keep references to page controls and shared browser-side values. |
| 03 | `ApiError`, `showBanner()`, `getErrorMessage()` | Convert technical errors into understandable page messages. |
| 04 | `apiRequest()` in `app.js` | Send HTTP requests, attach JSON and bearer-token headers, parse responses. |
| 05 | `createBookCard()`, `renderBooks()` | Turn returned book data into catalog cards and availability details. |
| 06 | `loadAccount()`, `borrowBook()`, `reserveBook()` | Load member records and send loan/reservation actions. |
| 07 | `loadBooks()`, `loadCategories()`, `loadAuthors()` | Query catalog endpoints and prepare IDs, labels, filters, and paging. |
| 08 | login, sign-out, `updateSignedInView()` | Manage the browser session and reflect its state in the page. |
| 09 | registration handler in `app.js` | Prepare and send a new member registration. |
| 10 | AI handlers and `renderAiBooks()` | Send discovery/chat requests and display AI responses. |
| 11 | librarian handlers in `app.js` | Request catalog totals, create books, request category suggestions/forecasts. |
| 12 | event handlers/startup in `app.js`; responsive rules in `style.css` | Connect page actions and adapt layout to screen size. |

### How to explain an API request

For a request, point to the page control that starts it, the handler that reads
the user's input, and the `apiRequest()` call. Explain the endpoint and method,
any query parameters or JSON body, and whether the token is included. Then show
how the response is checked and what the page displays for success, empty data,
or an error. For example, catalog search reads the search/filter controls,
builds `GET /books` query parameters, renders the returned `data`, and uses
`meta` to decide whether to show another page.

## Tests

Run the frontend request and UI-state tests from this folder:

```sh
node --test app.test.js
```

The tests cover successful login/catalog/reservation flows and representative
authentication, validation, conflict, and server failures. For a manual mock
check, run Prism and the static server as described above, then sign in and
exercise search, filters, pagination, and Reserve.

The Prism mock exercises request/response shapes, not real authentication,
database persistence, or reservation business rules. No automated frontend
test against a live backend has been done.

## Current scope and handoff

Implemented member screens/flows: register, sign in, browse/search/filter/sort
books, paginate, borrow an available book, reserve a book, and review personal
loans, reservations, and fines. Members can renew or return an active loan,
cancel a reservation, and record a fine payment with an optional M-Pesa
receipt. The API's fine-pay operation records the payment; it does not provide
a payment gateway.

Category/author maintenance, member administration, notification management,
and external service setup remain outside this frontend scope. AI and librarian
screens depend on those endpoints being implemented by the backend. The API
enforces account permissions. Backend availability and real-service credentials
are not assumed here.
