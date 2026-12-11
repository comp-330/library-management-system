// In-memory store with synthetic data. Replace with the database group's
// interface later; keep these function signatures so controllers don't change.
const { notFound, conflict, badRequest } = require('../errors');

let books, nextId;

function reset() {
  books = [
    { id: 1, isbn: '9780000000001', title: 'Things Fall Apart', publisher: 'Heinemann', publishedYear: 1958, categoryId: 1, authorIds: [], totalCopies: 3, availableCopies: 3 },
    { id: 2, isbn: '9780000000002', title: 'Weep Not, Child', publisher: 'Heinemann', publishedYear: 1964, categoryId: 1, authorIds: [], totalCopies: 2, availableCopies: 1 },
  ];
  nextId = 3;
}
reset();

const SORTABLE = ['id', 'title', 'publishedYear', 'publisher', 'isbn'];

function list({ q, categoryId, sort, page, limit }) {
  let rows = books.slice();
  if (q) {
    const needle = q.toLowerCase();
    rows = rows.filter((b) =>
      (b.title || '').toLowerCase().includes(needle) ||
      (b.isbn || '').toLowerCase().includes(needle));
    // Author-name search needs the authors data; add when that module exists.
  }
  if (categoryId !== undefined) rows = rows.filter((b) => b.categoryId === categoryId);

  let field = 'id', dir = 1;
  if (sort) {
    const desc = sort.startsWith('-');
    const f = desc ? sort.slice(1) : sort;
    if (SORTABLE.includes(f)) { field = f; dir = desc ? -1 : 1; }
  }
  rows.sort((a, b) => (a[field] > b[field] ? 1 : a[field] < b[field] ? -1 : 0) * dir);

  const total = rows.length;
  const start = (page - 1) * limit;
  return { data: rows.slice(start, start + limit), meta: { page, limit, total } };
}

const find = (id) => books.find((b) => b.id === id);

function get(id) {
  const b = find(id);
  if (!b) throw notFound(`Book ${id} was not found`);
  return b;
}

function assertIsbnFree(isbn, exceptId) {
  if (isbn && books.some((b) => b.isbn === isbn && b.id !== exceptId)) {
    throw conflict(`A book with ISBN ${isbn} already exists`);
  }
}

function create(input) {
  assertIsbnFree(input.isbn);
  const totalCopies = input.totalCopies ?? 1;
  const book = { ...input, totalCopies, authorIds: input.authorIds ?? [], id: nextId++, availableCopies: totalCopies };
  books.push(book);
  return book;
}

function applyCopies(book, newTotal) {
  const onLoan = book.totalCopies - book.availableCopies;
  if (newTotal < onLoan) throw badRequest(`totalCopies cannot be below the ${onLoan} copies currently on loan`);
  book.totalCopies = newTotal;
  book.availableCopies = newTotal - onLoan;
}

function replace(id, input) {
  const book = get(id);
  assertIsbnFree(input.isbn, id);
  const newTotal = input.totalCopies ?? 1;
  applyCopies(book, newTotal);
  // PUT replaces the whole resource: omitted optional fields are cleared.
  const { id: keepId, availableCopies, totalCopies } = book;
  for (const k of Object.keys(book)) delete book[k];
  Object.assign(book, input, { id: keepId, availableCopies, totalCopies, authorIds: input.authorIds ?? [] });
  return book;
}

function update(id, patch) {
  const book = get(id);
  const { totalCopies, ...rest } = patch;
  if (totalCopies !== undefined) applyCopies(book, totalCopies);
  Object.assign(book, rest);
  return book;
}

function remove(id) {
  const book = get(id);
  if (book.availableCopies < book.totalCopies) {
    throw conflict('Book has copies on loan and cannot be removed');
  }
  books = books.filter((b) => b.id !== id);
}

module.exports = { list, get, create, replace, update, remove, reset };