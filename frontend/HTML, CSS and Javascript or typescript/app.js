/*
 * CONTRIBUTOR GUIDE — 12 replaceable work areas
 * Replace “Contributor 01” … “Contributor 12” with the actual contributors’ names.
 * These labels identify code areas for explanation and review; they are not a claim
 * that a particular person authored code before the group has agreed on attribution.
 * 01 API settings and saved connection     07 Catalog data and API queries
 * 02 Page element references and state     08 Login, logout, and visible account state
 * 03 User messages and API errors          09 Member registration
 * 04 Shared HTTP/API transport             10 AI discovery features
 * 05 Catalog item rendering                11 Librarian API features
 * 06 Member loans/reservations/fines       12 Page events and startup
 * Each section below explains its purpose and, where applicable, its API data flow.
 */

// CONTRIBUTOR 01 — API settings and saved connection
// These keys give the browser storage slots stable names. The API token and member
// identity live only for the current tab session; the chosen API URL persists longer.
const TOKEN_STORAGE_KEY = 'libraryApiToken';
const MEMBER_ID_STORAGE_KEY = 'libraryMemberId';
const ROLE_STORAGE_KEY = 'libraryUserRole';
const BASE_URL_STORAGE_KEY = 'libraryApiBaseUrl';
const PAGE_SIZE = 12;
const savedApiBaseUrl = localStorage.getItem(BASE_URL_STORAGE_KEY);

// Remove a URL left over from an older version so the app uses the current
// configured default instead of repeatedly calling an obsolete backend address.
if (savedApiBaseUrl === 'http://localhost:5000/api/v1') {
  localStorage.removeItem(BASE_URL_STORAGE_KEY);
}

// CONTRIBUTOR 02 — Page element references and application state
// Cache the HTML controls once. Functions below use these references to update the
// page and attach event handlers without repeatedly searching the entire document.
const elements = {
  apiSettingsForm: document.getElementById('api-settings-form'),
  apiBaseUrl: document.getElementById('api-base-url'),
  loginForm: document.getElementById('login-form'),
  registerForm: document.getElementById('register-form'),
  signedInPanel: document.getElementById('signed-in-panel'),
  signedInMessage: document.getElementById('signed-in-message'),
  signOut: document.getElementById('sign-out'),
  statusBanner: document.getElementById('status-banner'),
  searchForm: document.getElementById('search-form'),
  searchQuery: document.getElementById('search-query'),
  categoryFilter: document.getElementById('category-filter'),
  sortOrder: document.getElementById('sort-order'),
  booksContainer: document.getElementById('books-container'),
  resultsSummary: document.getElementById('results-summary'),
  pagination: document.getElementById('pagination'),
  previousPage: document.getElementById('previous-page'),
  nextPage: document.getElementById('next-page'),
  pageIndicator: document.getElementById('page-indicator'),
  accountSection: document.getElementById('my-library'),
  loansList: document.getElementById('loans-list'),
  reservationsList: document.getElementById('reservations-list'),
  finesList: document.getElementById('fines-list'),
  refreshAccount: document.getElementById('refresh-account'),
  chatForm: document.getElementById('chat-form'),
  chatMessage: document.getElementById('chat-message'),
  chatHistory: document.getElementById('chat-history'),
  chatAnswer: document.getElementById('chat-answer'),
  chatSubmit: document.getElementById('chat-submit'),
  clearChat: document.getElementById('clear-chat'),
  smartSearchForm: document.getElementById('smart-search-form'),
  smartQuery: document.getElementById('smart-query'),
  smartResults: document.getElementById('smart-results'),
  loadRecommendations: document.getElementById('load-recommendations'),
  recommendationsList: document.getElementById('recommendations-list'),
  recommendationHint: document.getElementById('recommendation-hint'),
  smartSearchSubmit: document.getElementById('smart-search-submit'),
  librarianTools: document.getElementById('librarian-tools'),
  loadReport: document.getElementById('load-report'),
  reportSummary: document.getElementById('report-summary'),
  addBookForm: document.getElementById('add-book-form'),
  newBookTitle: document.getElementById('new-book-title'),
  newBookCategory: document.getElementById('new-book-category'),
  suggestCategory: document.getElementById('suggest-category'),
  categorySuggestions: document.getElementById('category-suggestions'),
  loadForecast: document.getElementById('load-forecast'),
  forecastDays: document.getElementById('forecast-days'),
  forecastList: document.getElementById('forecast-list')
};

// Keep values shared by multiple features in one place: current API URL, catalog
// paging, lookup tables, and the AI chat's saved conversation information. The IDs
// in `elements` must exist in index.html; `state` values are updated as requests
// complete so event handlers can use the newest page, labels, and API address.
const state = {
  apiBaseUrl: (savedApiBaseUrl === 'http://localhost:5000/api/v1' ? null : savedApiBaseUrl)
    || window.LIBRARY_API_CONFIG.baseUrl,
  page: 1,
  total: null,
  hasMore: false,
  categories: new Map(),
  authors: new Map(),
  chatTurns: readChatTurns(),
  chatConversationId: sessionStorage.getItem('libraryChatConversationId') || ''
};

// Recover earlier chat turns from this tab when possible. Bad or outdated stored
// JSON should not stop the rest of the library page from starting.
function readChatTurns() {
  try {
    const turns = JSON.parse(sessionStorage.getItem('libraryChatTurns') || '[]');
    return Array.isArray(turns) ? turns : [];
  } catch (error) { return []; }
}

// CONTRIBUTOR 03 — User messages and API errors
// ApiError carries the HTTP status along with the server's message, so the UI can
// distinguish an expired login (401) from validation errors or server outages.
class ApiError extends Error {
  constructor(status, message) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
  }
}

// Display one short status message (success, error, or informational) in the
// accessible live region defined in index.html.
function showBanner(message, type) {
  elements.statusBanner.textContent = message;
  elements.statusBanner.className = 'status-banner ' + type;
}

// Hide the status region after a successful operation or when its message is stale.
function hideBanner() {
  elements.statusBanner.className = 'status-banner hidden';
}

// Translate common HTTP statuses into language a library user can act on, while
// preserving the useful detail returned by the API.
function getErrorMessage(error) {
  if (!(error instanceof ApiError)) {
    return error.message || 'An unexpected error occurred.';
  }

  const message = error.message || 'The Library API rejected the request.';
  if (error.status === 400) return 'Check the request details and try again. ' + message;
  if (error.status === 401) return 'Your session is invalid or expired. Sign in again. ' + message;
  if (error.status === 403) return 'You do not have permission to perform this action. ' + message;
  if (error.status === 404) return 'The requested library resource was not found. ' + message;
  if (error.status === 409) return 'This action conflicts with the current library state. ' + message;
  if (error.status >= 500) return 'The Library API or one of its services is unavailable. ' + message;
  return message;
}

// A 401 means the saved session is no longer accepted. Clear its identity and
// refresh the signed-in controls before returning a readable message to the caller.
function handleApiError(error) {
  if (error instanceof ApiError && error.status === 401) {
    sessionStorage.removeItem(TOKEN_STORAGE_KEY);
    sessionStorage.removeItem(MEMBER_ID_STORAGE_KEY);
    updateSignedInView();
  }
  return getErrorMessage(error);
}

// CONTRIBUTOR 04 — Shared HTTP/API transport
// All website-to-backend communication passes through this function. Callers give
// it an endpoint path and optional method/body; it adds JSON headers and (unless
// disabled) the current bearer token, sends the fetch, parses the response, and
// either returns parsed data or throws an error for the feature to display.
async function apiRequest(path, options) {
  const requestOptions = options || {};
  // Ask the server for JSON. A JSON body is only declared when a caller supplied one.
  const headers = { Accept: 'application/json' };
  const token = sessionStorage.getItem(TOKEN_STORAGE_KEY);

  // JSON.stringify below serializes this body; this header tells the server how to
  // interpret those bytes. GET requests without a body do not need this header.
  if (requestOptions.body !== undefined) {
    headers['Content-Type'] = 'application/json';
  }
  // Login and public registration/catalog lookups can opt out of authentication.
  // Protected operations send the token as a standard Bearer authorization header.
  if (token && requestOptions.auth !== false && path !== '/auth/login') {
    headers.Authorization = 'Bearer ' + token;
  }

  let response;
  // fetch rejects on network failures, but not on HTTP 4xx/5xx statuses. Convert
  // network rejection to a message that explains how to check local setup.
  try {
    // Remove trailing slashes from the base URL so joining it with `/books` does
    // not accidentally create a double slash in the request address.
    response = await fetch(state.apiBaseUrl.replace(/\/+$/, '') + path, {
      method: requestOptions.method || 'GET',
      headers: headers,
      body: requestOptions.body === undefined ? undefined : JSON.stringify(requestOptions.body)
    });
  } catch (error) {
    throw new Error('Could not reach the Library API. Check that the server is running and the API URL is correct.');
  }

  // 204 means “success, no content.” For other responses, parse the response text
  // as JSON while still preserving a useful message from non-JSON error responses.
  let data = null;
  if (response.status !== 204) {
    const responseText = await response.text();
    if (responseText) {
      try {
        data = JSON.parse(responseText);
      } catch (error) {
        if (response.ok) {
          throw new Error('The Library API returned an invalid JSON response.');
        }
        data = { message: responseText };
      }
    }
  }

  // fetch considers an HTTP error a completed request; check `ok` explicitly so
  // feature code does not mistake a server error body for successful data.
  if (!response.ok) {
    const message = data && typeof data.message === 'string'
      ? data.message
      : 'The Library API returned HTTP ' + response.status + '.';
    throw new ApiError(response.status, message);
  }

  return data;
}

// Replace the book grid with a consistent loading/empty/error explanation and hide
// paging controls, which would not make sense when there are no displayed results.
function setCatalogMessage(title, message, kind) {
  const wrapper = document.createElement('div');
  wrapper.className = 'empty-state' + (kind ? ' ' + kind : '');

  const heading = document.createElement('h3');
  heading.textContent = title;
  const description = document.createElement('p');
  description.textContent = message;
  wrapper.append(heading, description);
  elements.booksContainer.replaceChildren(wrapper);
  elements.resultsSummary.textContent = '';
  elements.pagination.classList.add('hidden');
}

// Build the short publisher/year line shown on a book card, omitting absent values.
function formatPublication(book) {
  const details = [];
  if (book.publisher) details.push(book.publisher);
  if (book.publicationYear) details.push(String(book.publicationYear));
  return details.join(' · ');
}

// CONTRIBUTOR 05 — Catalog item rendering
// Turn one book object returned by GET /books into a safe, readable card. Text is
// assigned with textContent (rather than HTML strings) so API text is not executed
// as markup. Lookup maps turn category and author IDs into human-readable labels.
function createBookCard(book) {
  const card = document.createElement('article');
  card.className = 'book-card';

  const category = document.createElement('span');
  category.className = 'book-category';
  category.textContent = state.categories.get(book.categoryId) || 'Library book';

  const title = document.createElement('h3');
  title.textContent = book.title || 'Untitled book';

  const id = document.createElement('p');
  id.className = 'book-id';
  id.textContent = 'Catalog ID ' + (book.id === undefined ? 'Unavailable' : book.id);

  const description = document.createElement('p');
  description.className = 'book-description';
  description.textContent = book.description || 'No description is available for this title.';

  const metadata = document.createElement('div');
  metadata.className = 'book-metadata';
  if (Array.isArray(book.authorIds) && book.authorIds.length) {
    const authorNames = book.authorIds
      .map(function (authorId) { return state.authors.get(authorId); })
      .filter(Boolean);
    if (authorNames.length) {
      const authors = document.createElement('span');
      authors.textContent = 'By ' + authorNames.join(', ');
      metadata.append(authors);
    }
  }
  if (book.isbn) {
    const isbn = document.createElement('span');
    isbn.textContent = 'ISBN ' + book.isbn;
    metadata.append(isbn);
  }
  const publication = formatPublication(book);
  if (publication) {
    const publisher = document.createElement('span');
    publisher.textContent = publication;
    metadata.append(publisher);
  }

  const availability = document.createElement('span');
  availability.className = 'availability';
  if (typeof book.availableCopies === 'number') {
    availability.textContent = book.availableCopies > 0
      ? book.availableCopies + ' available'
      : 'Currently unavailable';
    availability.classList.add(book.availableCopies > 0 ? 'is-available' : 'is-unavailable');
  } else {
    availability.textContent = 'Availability not listed';
  }

  const reserveButton = document.createElement('button');
  reserveButton.className = 'button button-secondary reserve-button';
  reserveButton.type = 'button';
  reserveButton.textContent = 'Reserve';
  reserveButton.addEventListener('click', function () {
    return reserveBook(book, reserveButton);
  });

  const borrowButton = document.createElement('button');
  borrowButton.className = 'button button-primary reserve-button';
  borrowButton.type = 'button';
  borrowButton.textContent = 'Borrow';
  borrowButton.disabled = typeof book.availableCopies === 'number' && book.availableCopies < 1;
  borrowButton.addEventListener('click', function () {
    return borrowBook(book, borrowButton);
  });

  card.append(category, title, id, description, metadata, availability, borrowButton, reserveButton);
  return card;
}

// CONTRIBUTOR 06 — Member transactions and account records
// Ask the API to create a loan for this book and signed-in member. The API remains
// responsible for availability/permission rules; on success reload the catalog so
// the shown available-copy count can reflect the server's latest response.
async function borrowBook(book, button) {
  const memberId = Number(sessionStorage.getItem(MEMBER_ID_STORAGE_KEY));
  if (!Number.isInteger(memberId) || memberId <= 0) {
    showBanner('Your login response did not include a valid member ID, so borrowing is unavailable.', 'error');
    return;
  }
  button.disabled = true;
  try {
    await apiRequest('/loans', { method: 'POST', body: { bookId: book.id, memberId: memberId } });
    showBanner('You borrowed "' + (book.title || 'this book') + '".', 'success');
    await loadAuthenticatedCatalog();
  } catch (error) {
    button.disabled = false;
    showBanner(handleApiError(error), 'error');
  }
}

// Build the reusable title/detail/action row used for loans, reservations, fines,
// AI results, and forecast entries.
function recordItem(title, detail, actions) {
  const item = document.createElement('article');
  item.className = 'record-item';
  const heading = document.createElement('strong');
  heading.textContent = title;
  const copy = document.createElement('p');
  copy.textContent = detail;
  item.append(heading, copy);
  (actions || []).forEach(function (action) { item.append(action); });
  return item;
}

// Create an account-row button and connect it to its feature-specific action.
function recordButton(label, onClick) {
  const button = document.createElement('button');
  button.type = 'button';
  button.className = 'button button-secondary record-action';
  button.textContent = label;
  button.addEventListener('click', function () { return onClick(button); });
  return button;
}

// Load the signed-in member's account. Three API requests are independent, so they
// run together; a further book request maps book IDs to titles for clearer records.
// The returned records are rendered with actions only when their status permits it.
async function loadAccount() {
  const memberId = Number(sessionStorage.getItem(MEMBER_ID_STORAGE_KEY));
  elements.accountSection.classList.toggle('hidden', !sessionStorage.getItem(TOKEN_STORAGE_KEY));
  if (!Number.isInteger(memberId) || memberId <= 0) {
    [elements.loansList, elements.reservationsList, elements.finesList].forEach(function (list) {
      list.textContent = 'Your sign-in response did not include a member ID.';
    });
    return;
  }
  [elements.loansList, elements.reservationsList, elements.finesList].forEach(function (list) { list.textContent = 'Loading…'; });
  try {
    // These endpoints provide separate account collections. Promise.all requests
    // them concurrently; the reservations endpoint can return multiple members,
    // so the frontend filters that collection to the currently signed-in member.
    const results = await Promise.all([
      apiRequest('/loans?memberId=' + memberId + '&page=1&limit=100'),
      apiRequest('/reservations?page=1&limit=100'),
      apiRequest('/fines?page=1&limit=100')
    ]);
    const booksResult = await apiRequest('/books?page=1&limit=100');
    const bookNames = new Map((booksResult.data || []).map(function (book) { return [book.id, book.title]; }));
    const loans = results[0] && Array.isArray(results[0].data) ? results[0].data : [];
    const reservations = results[1] && Array.isArray(results[1].data) ? results[1].data.filter(function (item) { return item.memberId === memberId; }) : [];
    const fines = results[2] && Array.isArray(results[2].data) ? results[2].data : [];

    elements.loansList.replaceChildren();
    if (!loans.length) elements.loansList.textContent = 'No loans yet.';
    loans.forEach(function (loan) {
      const actions = [];
      if (loan.status === 'active' || loan.status === 'overdue') {
        actions.push(recordButton('Renew', async function (button) {
          button.disabled = true;
          try { await apiRequest('/loans/' + loan.id + '/renew', { method: 'POST' }); showBanner('Loan renewed.', 'success'); await loadAccount(); }
          catch (error) { button.disabled = false; showBanner(handleApiError(error), 'error'); }
        }));
        actions.push(recordButton('Return', async function (button) {
          button.disabled = true;
          try { await apiRequest('/loans/' + loan.id + '/return', { method: 'POST' }); showBanner('Book returned.', 'success'); await loadAuthenticatedCatalog(); }
          catch (error) { button.disabled = false; showBanner(handleApiError(error), 'error'); }
        }));
      }
      elements.loansList.append(recordItem(bookNames.get(loan.bookId) || ('Book #' + loan.bookId), 'Due ' + (loan.dueDate || 'date unavailable') + ' · ' + loan.status, actions));
    });

    elements.reservationsList.replaceChildren();
    if (!reservations.length) elements.reservationsList.textContent = 'No reservations yet.';
    reservations.forEach(function (reservation) {
      const actions = reservation.status === 'cancelled' || reservation.status === 'fulfilled' ? [] : [recordButton('Cancel', async function (button) {
        button.disabled = true;
        try { await apiRequest('/reservations/' + reservation.id, { method: 'DELETE' }); showBanner('Reservation cancelled.', 'success'); await loadAccount(); }
        catch (error) { button.disabled = false; showBanner(handleApiError(error), 'error'); }
      })];
      elements.reservationsList.append(recordItem(bookNames.get(reservation.bookId) || ('Book #' + reservation.bookId), 'Status: ' + reservation.status, actions));
    });

    elements.finesList.replaceChildren();
    if (!fines.length) elements.finesList.textContent = 'No fines.';
    fines.forEach(function (fine) {
      const actions = fine.status === 'unpaid' ? [recordButton('Mark paid', async function (button) {
        const receipt = window.prompt('Enter your M-Pesa receipt number (leave blank if not available):');
        if (receipt === null) return;
        button.disabled = true;
        try {
          await apiRequest('/fines/' + fine.id + '/pay', { method: 'POST', body: receipt.trim() ? { mpesaReceipt: receipt.trim() } : {} });
          showBanner('Fine payment recorded.', 'success'); await loadAccount();
        } catch (error) { button.disabled = false; showBanner(handleApiError(error), 'error'); }
      })] : [];
      elements.finesList.append(recordItem('Fine #' + fine.id, (fine.amount === undefined ? '' : 'Amount: ' + fine.amount + ' · ') + fine.status, actions));
    });
  } catch (error) {
    const message = handleApiError(error);
    [elements.loansList, elements.reservationsList, elements.finesList].forEach(function (list) { list.textContent = message; });
  }
}

// Create a reservation through POST /reservations. The backend decides whether it
// is valid; success changes the button, while failure re-enables it for a retry.
async function reserveBook(book, button) {
  const memberId = Number(sessionStorage.getItem(MEMBER_ID_STORAGE_KEY));
  if (!Number.isInteger(memberId) || memberId <= 0) {
    showBanner('Your login response did not include a valid member ID, so a reservation cannot be created.', 'error');
    return;
  }

  button.disabled = true;
  try {
    await apiRequest('/reservations', {
      method: 'POST',
      body: { bookId: book.id, memberId: memberId }
    });
    button.textContent = 'Reserved';
    showBanner('Reservation requested for "' + (book.title || 'this book') + '".', 'success');
  } catch (error) {
    button.disabled = false;
    showBanner(handleApiError(error), 'error');
  }
}

// Display one page of API book results and update summary/pagination from response
// metadata. If the API omits a total, infer whether another page may exist from the
// number of returned items.
function renderBooks(books, meta) {
  if (books.length === 0) {
    setCatalogMessage('No books found', 'Try a different title, author, ISBN, or category.', 'is-empty');
    return;
  }

  elements.booksContainer.replaceChildren(...books.map(createBookCard));
  state.total = meta && Number.isFinite(meta.total) ? meta.total : null;
  const pageCount = state.total === null ? null : Math.ceil(state.total / PAGE_SIZE);
  state.hasMore = state.total === null
    ? books.length === PAGE_SIZE
    : state.page < pageCount;

  elements.resultsSummary.textContent = state.total === null
    ? books.length + (books.length === 1 ? ' book' : ' books')
    : state.total + (state.total === 1 ? ' result' : ' results');

  elements.pageIndicator.textContent = pageCount
    ? 'Page ' + state.page + ' of ' + pageCount
    : 'Page ' + state.page;
  elements.previousPage.disabled = state.page <= 1;
  elements.nextPage.disabled = !state.hasMore;
  elements.pagination.classList.toggle('hidden', state.page === 1 && !state.hasMore);
}

// CONTRIBUTOR 07 — Catalog data and API queries
// Construct GET /books with page, page size, and sort; add search/category filters
// only when selected. Render the returned `data` array and `meta` paging information.
async function loadBooks() {
  const token = sessionStorage.getItem(TOKEN_STORAGE_KEY);
  if (!token) {
    setCatalogMessage('Sign in to browse the catalog', 'Use your library account above to access the protected book catalog.', 'is-empty');
    return;
  }

  elements.booksContainer.replaceChildren();
  const loading = document.createElement('p');
  loading.className = 'loading-state';
  loading.textContent = 'Loading books...';
  elements.booksContainer.append(loading);
  elements.resultsSummary.textContent = '';
  elements.pagination.classList.add('hidden');

  // URLSearchParams safely encodes values and keeps each filter as a distinct
  // query parameter. The API contract defines `q`, `categoryId`, `page`, `limit`,
  // and `sort`; empty search/category values are left out below.
  const parameters = new URLSearchParams({
    page: String(state.page),
    limit: String(PAGE_SIZE),
    sort: elements.sortOrder.value
  });
  const query = elements.searchQuery.value.trim();
  const categoryId = elements.categoryFilter.value;
  if (query) parameters.set('q', query);
  if (categoryId) parameters.set('categoryId', categoryId);

  try {
    // The catalog API returns a page in `data` and paging totals in `meta`. Validate
    // `data` before rendering, so an unexpected server shape becomes a clear message.
    const result = await apiRequest('/books?' + parameters.toString());
    if (!result || !Array.isArray(result.data)) {
      throw new Error('The Library API returned an unexpected book list. Expected an object with a data array.');
    }
    renderBooks(result.data, result.meta);
    hideBanner();
  } catch (error) {
    const message = handleApiError(error);
    const title = error instanceof ApiError && error.status === 401
      ? 'Your session has expired'
      : 'Could not load books';
    setCatalogMessage(title, message, 'is-error');
    showBanner(message, 'error');
  }
}

// Fetch public category lookup data and populate both the catalog filter and
// librarian's category selector. Validate response shape before using its values.
async function loadCategories() {
  try {
    const categories = await apiRequest('/categories', { auth: false });
    if (!Array.isArray(categories)) {
      throw new Error('The Library API returned an unexpected category list.');
    }

    state.categories.clear();
    const allCategories = document.createElement('option');
    allCategories.value = '';
    allCategories.textContent = 'All categories';
    elements.categoryFilter.replaceChildren(allCategories);
    const bookCategorySelect = elements.newBookCategory;
    if (bookCategorySelect) {
      const noCategory = document.createElement('option');
      noCategory.value = '';
      noCategory.textContent = 'No category';
      bookCategorySelect.replaceChildren(noCategory);
    }

    const options = categories.map(function (category) {
      if (!Number.isInteger(category.id) || typeof category.name !== 'string') {
        throw new Error('The Library API returned a category without an ID or name.');
      }
      state.categories.set(category.id, category.name);
      const option = document.createElement('option');
      option.value = String(category.id);
      option.textContent = category.name;
      return option;
    });
    elements.categoryFilter.append(...options);
    if (bookCategorySelect) {
      elements.newBookCategory.append(...options.map(function (sourceOption) {
        const option = document.createElement('option');
        option.value = sourceOption.value;
        option.textContent = sourceOption.textContent;
        return option;
      }));
    }
  } catch (error) {
    return handleApiError(error);
  }
  return null;
}

// Fetch all author pages (100 at a time when total metadata is supplied) and build
// an ID-to-name map for book cards. This is reference data, not the book search.
async function loadAuthors() {
  try {
    const authors = [];
    let page = 1;
    let totalPages = 1;
    do {
      const result = await apiRequest('/authors?page=' + page + '&limit=100', { auth: false });
      if (!result || !Array.isArray(result.data)) {
        throw new Error('The Library API returned an unexpected author list.');
      }
      authors.push(...result.data);
      const total = result.meta && Number.isFinite(result.meta.total) ? result.meta.total : null;
      totalPages = total === null ? 1 : Math.ceil(total / 100);
      page += 1;
    } while (page <= totalPages);

    state.authors.clear();
    authors.forEach(function (author) {
      if (!Number.isInteger(author.id) || typeof author.name !== 'string') {
        throw new Error('The Library API returned an author without an ID or name.');
      }
      state.authors.set(author.id, author.name);
    });
  } catch (error) {
    return handleApiError(error);
  }
  return null;
}

// Load category and author labels in parallel, then fetch/render the book page.
// Catalog labels can fail independently, so report those errors after books load.
async function loadAuthenticatedCatalog() {
  const results = await Promise.all([loadCategories(), loadAuthors()]);
  await loadBooks();
  const errors = results.filter(Boolean);
  if (errors.length) {
    showBanner('Some catalog details could not be loaded: ' + errors.join(' '), 'error');
  }
}

// CONTRIBUTOR 08 — Login, logout, and visible account state
// Show the correct set of controls based on the session token and role. The API
// still enforces authorization; hiding librarian controls is only the UI behavior.
function updateSignedInView() {
  const token = sessionStorage.getItem(TOKEN_STORAGE_KEY);
  elements.loginForm.classList.toggle('hidden', Boolean(token));
  elements.signedInPanel.classList.toggle('hidden', !token);
  if (token) {
    elements.signedInMessage.textContent = 'Signed in for this browser session.';
  }
  elements.accountSection.classList.toggle('hidden', !token);
  elements.librarianTools.classList.toggle('hidden', !token || sessionStorage.getItem(ROLE_STORAGE_KEY) !== 'librarian');
}

// CONTRIBUTOR 01 — Initialize and save the API connection
// Put the active URL into the settings form so users can see which server receives
// requests. Saving validates the scheme, persists the URL, and reloads signed-in data.
elements.apiBaseUrl.value = state.apiBaseUrl;
updateSignedInView();

elements.apiSettingsForm.addEventListener('submit', function (event) {
  event.preventDefault();
  const value = elements.apiBaseUrl.value.trim().replace(/\/+$/, '');

  try {
    const parsedUrl = new URL(value);
    if (parsedUrl.protocol !== 'http:' && parsedUrl.protocol !== 'https:') {
      throw new Error('Use an HTTP or HTTPS API URL.');
    }
    state.apiBaseUrl = value;
    localStorage.setItem(BASE_URL_STORAGE_KEY, value);
    showBanner('API URL saved.', 'success');
    if (sessionStorage.getItem(TOKEN_STORAGE_KEY)) {
      loadAuthenticatedCatalog();
    }
  } catch (error) {
    showBanner(error.message || 'Enter a valid API URL.', 'error');
  }
});

// CONTRIBUTOR 08 — Sign in
// Send the entered email/password to POST /auth/login without an existing token.
// A valid response supplies the bearer token and member context used by later calls.
elements.loginForm.addEventListener('submit', async function (event) {
  event.preventDefault();
  const submitButton = elements.loginForm.querySelector('button[type="submit"]');
  submitButton.disabled = true;

  const formData = new FormData(elements.loginForm);
  try {
    // Login is public: auth:false prevents a stale token from being attached. The
    // submitted object follows the API's email/password request contract.
    const result = await apiRequest('/auth/login', {
      method: 'POST',
      body: {
        email: formData.get('email').trim(),
        password: formData.get('password')
      },
      auth: false
    });
    if (!result || typeof result.token !== 'string' || !result.token) {
      throw new Error('The login response did not include a valid token.');
    }

    // Only persist fields the server actually returned and that have the expected
    // type. Later requests need the token; account actions also need a valid member ID.
    sessionStorage.setItem(TOKEN_STORAGE_KEY, result.token);
    if (Number.isInteger(result.memberId) && result.memberId > 0) {
      sessionStorage.setItem(MEMBER_ID_STORAGE_KEY, String(result.memberId));
    } else {
      sessionStorage.removeItem(MEMBER_ID_STORAGE_KEY);
    }
    if (typeof result.role === 'string') sessionStorage.setItem(ROLE_STORAGE_KEY, result.role);
    else sessionStorage.removeItem(ROLE_STORAGE_KEY);
    elements.loginForm.reset();
    updateSignedInView();
    showBanner('Signed in successfully.', 'success');
    await loadAuthenticatedCatalog();
    await loadAccount();
  } catch (error) {
    showBanner(getErrorMessage(error), 'error');
  } finally {
    submitButton.disabled = false;
  }
});

// CONTRIBUTOR 09 — Member registration
// Convert form fields to the API's member object, omit optional blank fields, and
// send POST /members without authentication. Registration does not sign the member
// in; after success, the email is copied into the login form for the next step.
elements.registerForm.addEventListener('submit', async function (event) {
  event.preventDefault();
  const button = elements.registerForm.querySelector('button[type="submit"]');
  button.disabled = true;
  const formData = new FormData(elements.registerForm);
  const member = {
    regNo: formData.get('regNo').trim(),
    fullName: formData.get('fullName').trim(),
    email: formData.get('email').trim(),
    memberType: formData.get('memberType')
  };
  if (formData.get('phone').trim()) member.phone = formData.get('phone').trim();
  if (formData.get('password')) member.password = formData.get('password');
  try {
    await apiRequest('/members', { method: 'POST', body: member, auth: false });
    elements.registerForm.reset();
    showBanner('Account created. Sign in with the email and password you registered.', 'success');
    document.getElementById('login-email').value = member.email;
    document.getElementById('login-password').focus();
  } catch (error) {
    showBanner(getErrorMessage(error), 'error');
  } finally {
    button.disabled = false;
  }
});

// Clear credentials and member/role context, then return the page to its signed-out
// state. This clears local browser state; it is not a server-side revocation request.
elements.signOut.addEventListener('click', function () {
  sessionStorage.removeItem(TOKEN_STORAGE_KEY);
  sessionStorage.removeItem(MEMBER_ID_STORAGE_KEY);
  sessionStorage.removeItem(ROLE_STORAGE_KEY);
  updateSignedInView();
  setCatalogMessage('You are signed out', 'Sign in with your library account to browse the protected book catalog.', 'is-empty');
  elements.accountSection.classList.add('hidden');
  showBanner('You have been signed out.', 'info');
});

elements.refreshAccount.addEventListener('click', loadAccount);

// CONTRIBUTOR 10 — AI discovery requests
// Send a question to POST /ai/chat and show the response message. The API performs
// the assistant work; this handler manages the web form and result/error display.
elements.chatForm.addEventListener('submit', async function (event) {
  event.preventDefault();
  elements.chatAnswer.textContent = 'Thinking…';
  try {
    const result = await apiRequest('/ai/chat', { method: 'POST', body: { message: elements.chatMessage.value.trim() } });
    elements.chatAnswer.textContent = result && result.message ? result.message : 'The assistant returned no answer.';
  } catch (error) { elements.chatAnswer.textContent = handleApiError(error); }
});

// Reuse a simple record layout for arrays of AI book matches/recommendations.
function renderAiBooks(container, books) {
  container.replaceChildren();
  if (!Array.isArray(books) || !books.length) { container.textContent = 'No matching books found.'; return; }
  books.forEach(function (book) { container.append(recordItem(book.title || 'Untitled book', book.description || ('Book #' + book.id))); });
}

// Send a natural-language catalog query to GET /ai/search. encodeURIComponent
// protects spaces and punctuation when the user query is placed in the URL.
elements.smartSearchForm.addEventListener('submit', async function (event) {
  event.preventDefault();
  elements.smartResults.textContent = 'Searching…';
  try {
    const result = await apiRequest('/ai/search?q=' + encodeURIComponent(elements.smartQuery.value.trim()));
    renderAiBooks(elements.smartResults, result);
  } catch (error) { elements.smartResults.textContent = handleApiError(error); }
});

// Request member-specific suggestions. The member ID comes from the login response;
// without one, the page explains why it cannot make this personalized request.
elements.loadRecommendations.addEventListener('click', async function () {
  const memberId = Number(sessionStorage.getItem(MEMBER_ID_STORAGE_KEY));
  if (!memberId) { elements.recommendationsList.textContent = 'Sign in with a member account to get recommendations.'; return; }
  elements.recommendationsList.textContent = 'Loading recommendations…';
  try { renderAiBooks(elements.recommendationsList, await apiRequest('/ai/recommendations/' + memberId)); }
  catch (error) { elements.recommendationsList.textContent = handleApiError(error); }
});

// CONTRIBUTOR 11 — Librarian API features
// Request one book with metadata so the API can return the complete catalog total.
// The small page size avoids downloading the full catalog just to show its count.
elements.loadReport.addEventListener('click', async function () {
  elements.reportSummary.textContent = 'Loading catalog report…';
  try {
    const result = await apiRequest('/books?page=1&limit=1');
    const total = result && result.meta && Number.isFinite(result.meta.total) ? result.meta.total : 'Unavailable';
    elements.reportSummary.textContent = 'Books in catalog: ' + total;
  } catch (error) { elements.reportSummary.textContent = handleApiError(error); }
});

// Send a librarian's new book fields to POST /books. Convert numeric input to a
// number and omit optional blank ISBN/category values from the JSON body.
elements.addBookForm.addEventListener('submit', async function (event) {
  event.preventDefault();
  const form = new FormData(elements.addBookForm);
  const body = { title: form.get('title').trim(), totalCopies: Number(form.get('totalCopies')) };
  if (form.get('isbn').trim()) body.isbn = form.get('isbn').trim();
  if (form.get('categoryId')) body.categoryId = Number(form.get('categoryId'));
  try {
    await apiRequest('/books', { method: 'POST', body: body });
    showBanner('Book added to the catalog.', 'success');
    elements.addBookForm.reset();
    await loadAuthenticatedCatalog();
  } catch (error) { showBanner(handleApiError(error), 'error'); }
});

// Ask POST /ai/categorize for suggestions based on the typed title. Suggestions
// only populate the select after the user chooses one; the AI does not create a
// category or silently change the book's selected category.
elements.suggestCategory.addEventListener('click', async function () {
  const title = elements.newBookTitle.value.trim();
  if (!title) { elements.categorySuggestions.textContent = 'Enter a book title first.'; return; }
  elements.categorySuggestions.textContent = 'Getting category suggestions…';
  try {
    const result = await apiRequest('/ai/categorize', { method: 'POST', body: { title: title } });
    const suggestions = result && Array.isArray(result.suggestions) ? result.suggestions : [];
    elements.categorySuggestions.replaceChildren();
    if (!suggestions.length) { elements.categorySuggestions.textContent = 'No category suggestions available.'; return; }
    suggestions.forEach(function (suggestion) {
      const name = suggestion.name || state.categories.get(suggestion.categoryId) || ('Category #' + suggestion.categoryId);
      const confidence = Number.isFinite(suggestion.confidence) ? ' · ' + Math.round(suggestion.confidence * 100) + '% match' : '';
      const item = recordItem(name, 'AI suggestion' + confidence, [recordButton('Use suggestion', function () {
        const existing = Array.from(elements.newBookCategory.options || []).some(function (option) { return option.value === String(suggestion.categoryId); });
        if (!existing) {
          const option = document.createElement('option');
          option.value = String(suggestion.categoryId);
          option.textContent = name;
          elements.newBookCategory.append(option);
        }
        elements.newBookCategory.value = String(suggestion.categoryId);
        showBanner('Suggested category selected. Review it before adding the book.', 'info');
      })]);
      elements.categorySuggestions.append(item);
    });
  } catch (error) { elements.categorySuggestions.textContent = handleApiError(error); }
});

// Request a demand estimate for the chosen number of days. These estimates come
// from the API; the frontend only formats each returned row for display.
elements.loadForecast.addEventListener('click', async function () {
  const days = Number(elements.forecastDays.value) || 30;
  elements.forecastList.textContent = 'Loading forecast…';
  try {
    const result = await apiRequest('/ai/forecast/demand?horizonDays=' + encodeURIComponent(days));
    elements.forecastList.replaceChildren();
    if (!Array.isArray(result) || !result.length) { elements.forecastList.textContent = 'No forecast data available.'; return; }
    result.forEach(function (row) { elements.forecastList.append(recordItem('Book #' + row.bookId, 'Estimated loans: ' + row.estimatedLoans + ' by ' + row.forecastPeriod)); });
  } catch (error) { elements.forecastList.textContent = handleApiError(error); }
});

// CONTRIBUTOR 12 — Catalog events and page startup
// Search/filter/sort changes restart at page one because the prior page number may
// not exist in the newly narrowed result set. Pagination buttons move one page.
elements.searchForm.addEventListener('submit', function (event) {
  event.preventDefault();
  state.page = 1;
  return loadBooks();
});

elements.categoryFilter.addEventListener('change', function () {
  state.page = 1;
  return loadBooks();
});

elements.sortOrder.addEventListener('change', function () {
  state.page = 1;
  return loadBooks();
});

elements.previousPage.addEventListener('click', function () {
  if (state.page > 1) {
    state.page -= 1;
    return loadBooks();
  }
  return Promise.resolve();
});

elements.nextPage.addEventListener('click', function () {
  if (state.hasMore) {
    state.page += 1;
    return loadBooks();
  }
  return Promise.resolve();
});

// On refresh, reuse this tab's session and restore its data. Without a token, show
// the signed-out prompt; the user can still configure the API connection above.
if (sessionStorage.getItem(TOKEN_STORAGE_KEY)) {
  loadAuthenticatedCatalog();
  loadAccount();
} else {
  setCatalogMessage('Sign in to browse the catalog', 'Use your library account above to access the protected book catalog.', 'is-empty');
}
