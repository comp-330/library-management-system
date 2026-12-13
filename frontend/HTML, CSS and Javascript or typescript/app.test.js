/*
 * Frontend/API contract tests for app.js.
 *
 * These tests do not start a real browser or Library API. Instead, they run the
 * real app.js source inside Node's isolated VM and provide small stand-ins for
 * browser features (HTML elements, storage, FormData, and fetch). The fake API
 * returns predictable contract-shaped responses, allowing the tests to check
 * which URL/method/body/headers the frontend sends and how it updates the page.
 * This verifies frontend behavior, not backend authentication, persistence, or
 * library business rules.
 */
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const test = require('node:test');
const vm = require('node:vm');

// Load the actual application source so each test exercises the same handlers the
// website runs, rather than a separate reimplementation of those handlers.
const appSource = fs.readFileSync(path.join(__dirname, 'app.js'), 'utf8');

// Minimal stand-in for an HTML element. It records event handlers and child nodes
// so tests can trigger clicks/submits and inspect what the app rendered.
class FakeElement {
  constructor(id) {
    this.id = id;
    this.value = id === 'sort-order' ? 'title' : '';
    this.className = '';
    this.textContent = '';
    this.disabled = false;
    this.children = [];
    this.handlers = {};
    this.classList = {
      add: (name) => this.toggleClass(name, true),
      remove: (name) => this.toggleClass(name, false),
      toggle: (name, force) => this.toggleClass(name, force)
    };
  }

  addEventListener(type, handler) {
    this.handlers[type] = handler;
  }

  append(...nodes) {
    this.children.push(...nodes);
  }

  appendChild(node) {
    this.children.push(node);
  }

  replaceChildren(...nodes) {
    this.children = nodes;
  }

  querySelector() {
    return { disabled: false };
  }

  reset() {}

  // Mimic the classList add/remove/toggle methods used by app.js. Rebuild the class
  // string from a Set so adding the same class twice does not create duplicates.
  toggleClass(name, force) {
    const classes = new Set(this.className.split(/\s+/).filter(Boolean));
    if (force) classes.add(name);
    else classes.delete(name);
    this.className = Array.from(classes).join(' ');
  }
}

// In-memory replacement for browser localStorage/sessionStorage. Browser storage
// stores strings, so setItem converts values to strings just like the real API.
class FakeStorage {
  constructor(initialValues) {
    this.values = new Map(Object.entries(initialValues || {}));
  }

  getItem(key) {
    return this.values.has(key) ? this.values.get(key) : null;
  }

  setItem(key, value) {
    this.values.set(key, String(value));
  }

  removeItem(key) {
    this.values.delete(key);
  }
}

// FormData reads values preloaded onto our fake form elements. This lets tests
// exercise the same form-handling code used by the real registration/login forms.
class FakeFormData {
  constructor(form) {
    this.values = form.values;
  }

  get(name) {
    return this.values[name];
  }
}

// Create a real Fetch Response object containing JSON, which lets apiRequest parse
// fake server responses using the normal response.text() and status properties.
function jsonResponse(body, status) {
  return new Response(JSON.stringify(body), {
    status: status || 200,
    headers: { 'Content-Type': 'application/json' }
  });
}

// Consistent book fixture used in fake API responses. Individual tests can adjust
// fields such as authorIds or availableCopies to cover special response cases.
function book(id) {
  return {
    id: id,
    title: 'Book ' + id,
    description: 'A test book',
    isbn: '9780000000001',
    publisher: 'Test Press',
    publishedYear: 2020,
    categoryId: 3,
    authorIds: [5],
    availableCopies: 2
  };
}

// Build a small simulated browser, run app.js in it, and intercept every fetch.
// `overrides` lets one test supply a custom server behavior; otherwise defaultFetch
// returns the normal successful responses below. The returned request log is how
// tests verify the API contract, while `elements` lets them inspect visible results.
function createHarness(overrides) {
  const ids = [
    'api-settings-form',
    'api-base-url',
    'login-form',
    'register-form',
    'signed-in-panel',
    'signed-in-message',
    'sign-out',
    'status-banner',
    'search-form',
    'search-query',
    'category-filter',
    'sort-order',
    'books-container',
    'results-summary',
    'pagination',
    'previous-page',
    'next-page',
    'page-indicator',
    'my-library',
    'loans-list',
    'reservations-list',
    'fines-list',
    'refresh-account',
    'chat-form',
    'chat-message',
    'chat-answer',
    'smart-search-form',
    'smart-query',
    'smart-results',
    'load-recommendations',
    'recommendations-list',
    'librarian-tools',
    'load-report',
    'report-summary',
    'add-book-form',
    'new-book-title',
    'new-book-category',
    'suggest-category',
    'category-suggestions',
    'load-forecast',
    'forecast-days',
    'forecast-list'
  ];
  const elements = Object.fromEntries(ids.map((id) => [id, new FakeElement(id)]));
  elements['login-form'].values = {
    email: 'student@example.com',
    password: 'test-password'
  };
  elements['login-form'].querySelector = () => ({ disabled: false });
  elements['register-form'].querySelector = () => ({ disabled: false });

  const requests = [];
  const localStorage = new FakeStorage();
  const sessionStorage = new FakeStorage();
  const fetcher = overrides || defaultFetch;
  const fetch = async (url, options) => {
    const request = { url: String(url), options: options || {} };
    requests.push(request);
    return fetcher(request);
  };

  // The VM globals are the browser APIs app.js expects. Keeping them isolated
  // prevents test storage and fake DOM state from leaking into Node or other tests.
  vm.runInNewContext(appSource, {
    document: {
      getElementById: (id) => elements[id],
      createElement: () => new FakeElement('')
    },
    window: { LIBRARY_API_CONFIG: { baseUrl: 'http://localhost:4010' } },
    localStorage,
    sessionStorage,
    fetch,
    FormData: FakeFormData,
    URL,
    URLSearchParams
  });

  return { elements, localStorage, requests, sessionStorage };
}

// Simulated Library API used by most tests. It matches endpoint paths and returns
// representative data in the shapes expected by the frontend. Tests that need an
// error or special role provide their own fetch override instead.
function defaultFetch(request) {
  const url = new URL(request.url);
  if (url.pathname === '/auth/login') {
    return jsonResponse({ token: 'test-token', memberId: 7 });
  }
  if (url.pathname === '/categories') {
    return jsonResponse([{ id: 3, name: 'History' }]);
  }
  if (url.pathname === '/authors') {
    return jsonResponse({
      data: [{ id: 5, name: 'Test Author' }],
      meta: { page: 1, limit: 100, total: 1 }
    });
  }
  if (url.pathname === '/books') {
    if (request.options.method === 'POST') return jsonResponse(Object.assign(book(99), JSON.parse(request.options.body)), 201);
    const page = Number(url.searchParams.get('page'));
    return jsonResponse({
      data: page === 1 ? Array.from({ length: 12 }, (_, index) => book(index + 1)) : [book(13)],
      meta: { page: page, limit: 12, total: 13 }
    });
  }
  if (url.pathname === '/reservations') {
    if (request.options.method === 'GET') {
      return jsonResponse({ data: [], meta: { page: 1, limit: 100, total: 0 } });
    }
    return jsonResponse({ id: 1, bookId: 1, memberId: 7 }, 201);
  }
  if (url.pathname === '/loans' || url.pathname === '/fines') {
    return jsonResponse({ data: [], meta: { page: 1, limit: 100, total: 0 } });
  }
  if (url.pathname === '/ai/chat') return jsonResponse({ message: 'Use My library to renew a loan.' });
  if (url.pathname === '/ai/search') return jsonResponse([book(20)]);
  if (url.pathname === '/ai/recommendations/7') return jsonResponse([book(21)]);
  if (url.pathname === '/ai/forecast/demand') return jsonResponse([{ bookId: 1, estimatedLoans: 4, forecastPeriod: '2026-12-31' }]);
  if (url.pathname === '/ai/categorize') return jsonResponse({ suggestions: [{ categoryId: 3, name: 'History', confidence: 0.92 }] });
  throw new Error('Unexpected API request: ' + request.url);
}

// Trigger the actual sign-in submit handler using the harness's sample credentials.
async function signIn(harness) {
  await harness.elements['login-form'].handlers.submit({ preventDefault() {} });
}

// End-to-end frontend flow: login response supplies a token; catalog calls use it;
// search controls become query parameters; pagination advances; reservation sends
// the selected book ID and logged-in member ID.
test('sign-in, catalog search/pagination, and reservation follow the API contract', async () => {
  const harness = createHarness();
  harness.elements['search-query'].value = 'history';
  harness.elements['category-filter'].value = '3';
  harness.elements['sort-order'].value = '-title';

  await signIn(harness);

  const login = harness.requests.find((request) => new URL(request.url).pathname === '/auth/login');
  assert.equal(login.options.method, 'POST');
  assert.deepEqual(JSON.parse(login.options.body), {
    email: 'student@example.com',
    password: 'test-password'
  });
  assert.equal(login.options.headers.Authorization, undefined);

  const booksRequest = harness.requests.find((request) => new URL(request.url).pathname === '/books');
  const booksUrl = new URL(booksRequest.url);
  assert.equal(booksUrl.searchParams.get('q'), 'history');
  assert.equal(booksUrl.searchParams.get('categoryId'), '3');
  assert.equal(booksUrl.searchParams.get('page'), '1');
  assert.equal(booksUrl.searchParams.get('limit'), '12');
  assert.equal(booksUrl.searchParams.get('sort'), '-title');
  assert.equal(booksRequest.options.headers.Authorization, 'Bearer test-token');

  const card = harness.elements['books-container'].children[0];
  assert.equal(card.children[0].textContent, 'History');
  assert.equal(card.children[4].children[0].textContent, 'By Test Author');
  assert.equal(harness.elements['next-page'].disabled, false);

  await harness.elements['next-page'].handlers.click();
  const pageTwo = harness.requests
    .filter((request) => new URL(request.url).pathname === '/books')
    .at(-1);
  assert.equal(new URL(pageTwo.url).searchParams.get('page'), '2');

  const nextCard = harness.elements['books-container'].children[0];
  const reserveButton = nextCard.children.find((element) => element.textContent === 'Reserve');
  await reserveButton.handlers.click();
  const reservation = harness.requests.find((request) =>
    new URL(request.url).pathname === '/reservations' && request.options.method === 'POST');
  assert.equal(reservation.options.method, 'POST');
  assert.deepEqual(JSON.parse(reservation.options.body), { bookId: 13, memberId: 7 });
  assert.equal(reservation.options.headers.Authorization, 'Bearer test-token');
});

// A rejected login should show the server's useful message and must not leave a
// token in storage or continue into authenticated catalog requests.
test('login failure shows the API message and does not store a session', async () => {
  const harness = createHarness((request) => {
    if (new URL(request.url).pathname === '/auth/login') {
      return jsonResponse({ code: 'UNAUTHORIZED', message: 'Invalid email or password.' }, 401);
    }
    throw new Error('No catalog request should follow a failed login.');
  });

  await signIn(harness);

  assert.equal(harness.sessionStorage.getItem('libraryApiToken'), null);
  assert.match(harness.elements['status-banner'].textContent, /Invalid email or password/);
  assert.match(harness.elements['status-banner'].textContent, /Sign in again/);
});

// Exercise common HTTP failure statuses. Each child test confirms both the
// human-readable banner and the catalog's visible error state; 401 also clears login.
test('catalog failures explain validation, authorization, missing, conflict, and server errors', async (t) => {
  const cases = [
    [400, 'Check the request details'],
    [401, 'Your session is invalid or expired'],
    [403, 'You do not have permission'],
    [404, 'The requested library resource was not found'],
    [409, 'conflicts with the current library state'],
    [500, 'unavailable']
  ];

  for (const [status, explanation] of cases) {
    await t.test('HTTP ' + status, async () => {
      const harness = createHarness((request) => {
        const pathName = new URL(request.url).pathname;
        if (pathName === '/auth/login') return jsonResponse({ token: 'test-token', memberId: 7 });
        if (pathName === '/categories') return jsonResponse([]);
        if (pathName === '/authors') {
          return jsonResponse({ data: [], meta: { page: 1, limit: 100, total: 0 } });
        }
        if (pathName === '/books') return jsonResponse({ code: 'TEST_ERROR', message: 'Test API error.' }, status);
        throw new Error('Unexpected request: ' + request.url);
      });

      await signIn(harness);
      assert.match(harness.elements['status-banner'].textContent, new RegExp(explanation, 'i'));
      assert.match(harness.elements['books-container'].children[0].className, /is-error/);
      if (status === 401) {
        assert.equal(harness.sessionStorage.getItem('libraryApiToken'), null);
        assert.equal(harness.elements['login-form'].className.includes('hidden'), false);
      }
    });
  }
});

// A 409 means the reservation conflicts with current server state. Check the UI
// explains that result and allows another attempt instead of leaving the button stuck.
test('reservation conflict restores the button and explains the failure', async () => {
  const harness = createHarness((request) => {
    const pathName = new URL(request.url).pathname;
    if (pathName === '/auth/login') return jsonResponse({ token: 'test-token', memberId: 7 });
    if (pathName === '/categories') return jsonResponse([{ id: 3, name: 'History' }]);
    if (pathName === '/authors') {
      return jsonResponse({ data: [], meta: { page: 1, limit: 100, total: 0 } });
    }
    if (pathName === '/books') {
      return jsonResponse({ data: [book(13)], meta: { page: 1, limit: 12, total: 1 } });
    }
    if (pathName === '/reservations') {
      return jsonResponse({ code: 'CONFLICT', message: 'The book cannot be reserved.' }, 409);
    }
    throw new Error('Unexpected request: ' + request.url);
  });

  await signIn(harness);
  const reserveButton = harness.elements['books-container'].children[0].children
    .find((element) => element.textContent === 'Reserve');
  await reserveButton.handlers.click();

  assert.equal(reserveButton.disabled, false);
  assert.match(harness.elements['status-banner'].textContent, /conflicts with the current library state/);
  assert.match(harness.elements['status-banner'].textContent, /cannot be reserved/);
});

// If an author ID is absent from the authors lookup response, omit the author line
// instead of rendering a confusing blank "By" label.
test('books with unresolved author IDs do not show an empty author label', async () => {
  const harness = createHarness((request) => {
    const pathName = new URL(request.url).pathname;
    if (pathName === '/auth/login') return jsonResponse({ token: 'test-token', memberId: 7 });
    if (pathName === '/categories') return jsonResponse([]);
    if (pathName === '/authors') {
      return jsonResponse({ data: [], meta: { page: 1, limit: 100, total: 0 } });
    }
    if (pathName === '/books') {
      return jsonResponse({
        data: [Object.assign(book(13), { authorIds: [999] })],
        meta: { page: 1, limit: 12, total: 1 }
      });
    }
    throw new Error('Unexpected request: ' + request.url);
  });

  await signIn(harness);

  const metadata = harness.elements['books-container'].children[0].children[4];
  assert.equal(metadata.children.some((element) => element.textContent === 'By '), false);
});

// Confirm AI features call their documented endpoints, send the expected input,
// and render the response returned by the simulated API.
test('AI chat, smart search, and recommendations use the documented endpoints', async () => {
  const harness = createHarness();
  await signIn(harness);

  harness.elements['chat-message'].value = 'How do I renew?';
  await harness.elements['chat-form'].handlers.submit({ preventDefault() {} });
  assert.equal(harness.elements['chat-answer'].textContent, 'Use My library to renew a loan.');
  const chat = harness.requests.find((request) => new URL(request.url).pathname === '/ai/chat');
  assert.deepEqual(JSON.parse(chat.options.body), { message: 'How do I renew?' });

  harness.elements['smart-query'].value = 'East African history';
  await harness.elements['smart-search-form'].handlers.submit({ preventDefault() {} });
  const smartSearch = harness.requests.find((request) => new URL(request.url).pathname === '/ai/search');
  assert.equal(new URL(smartSearch.url).searchParams.get('q'), 'East African history');
  assert.equal(harness.elements['smart-results'].children[0].children[0].textContent, 'Book 20');

  await harness.elements['load-recommendations'].handlers.click();
  assert.ok(harness.requests.some((request) => new URL(request.url).pathname === '/ai/recommendations/7'));
  assert.equal(harness.elements['recommendations-list'].children[0].children[0].textContent, 'Book 21');
});

// Check the librarian role from login affects the view, and verify report, forecast,
// and add-book actions use API responses and request bodies as expected.
test('librarian tools show catalog totals and demand forecasts only for librarian sign-ins', async () => {
  const harness = createHarness((request) => {
    const url = new URL(request.url);
    if (url.pathname === '/auth/login') return jsonResponse({ token: 'librarian-token', memberId: 7, role: 'librarian' });
    return defaultFetch(request);
  });
  await signIn(harness);
  assert.equal(harness.elements['librarian-tools'].className.includes('hidden'), false);
  await harness.elements['load-report'].handlers.click();
  assert.match(harness.elements['report-summary'].textContent, /13/);
  await harness.elements['load-forecast'].handlers.click();
  assert.equal(harness.elements['forecast-list'].children[0].children[0].textContent, 'Book #1');

  harness.elements['add-book-form'].values = { title: 'New title', isbn: '', totalCopies: '2' };
  await harness.elements['add-book-form'].handlers.submit({ preventDefault() {} });
  const createBook = harness.requests.find((request) => new URL(request.url).pathname === '/books' && request.options.method === 'POST');
  assert.deepEqual(JSON.parse(createBook.options.body), { title: 'New title', totalCopies: 2 });
});

// A category suggestion is only a recommendation. Verify it does not change the
// selected category until a user clicks “Use suggestion.”
test('AI category suggestions require librarian confirmation before adding a category to a book', async () => {
  const harness = createHarness((request) => {
    const url = new URL(request.url);
    if (url.pathname === '/auth/login') return jsonResponse({ token: 'librarian-token', memberId: 7, role: 'librarian' });
    return defaultFetch(request);
  });
  await signIn(harness);
  harness.elements['new-book-title'].value = 'Things Fall Apart';
  await harness.elements['suggest-category'].handlers.click();
  const categorize = harness.requests.find((request) => new URL(request.url).pathname === '/ai/categorize');
  assert.deepEqual(JSON.parse(categorize.options.body), { title: 'Things Fall Apart' });
  assert.equal(harness.elements['new-book-category'].value, '');
  const suggestionCard = harness.elements['category-suggestions'].children[0];
  await suggestionCard.children[2].handlers.click();
  assert.equal(harness.elements['new-book-category'].value, '3');
});
