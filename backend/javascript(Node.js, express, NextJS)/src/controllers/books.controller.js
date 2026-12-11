const service = require('../services/books.service');
const { validateInput, validatePatch } = require('../validation/books.validation');
const { badRequest, notFound } = require('../errors');

// The spec documents 400 only on PUT/PATCH, so a malformed id is a 404 elsewhere.
function parseId(raw, invalid) {
  if (!/^\d+$/.test(raw)) {
    throw invalid === 400 ? badRequest('bookId must be an integer') : notFound(`Book ${raw} was not found`);
  }
  return Number(raw);
}

const wrap = (fn) => (req, res, next) => {
  try { fn(req, res); } catch (e) { next(e); }
};

exports.listBooks = wrap((req, res) => {
  const page = Math.max(parseInt(req.query.page, 10) || 1, 1);
  const limit = Math.min(Math.max(parseInt(req.query.limit, 10) || 20, 1), 100);
  const cat = parseInt(req.query.categoryId, 10);
  res.status(200).json(service.list({
    q: typeof req.query.q === 'string' ? req.query.q : undefined,
    categoryId: Number.isNaN(cat) ? undefined : cat,
    sort: typeof req.query.sort === 'string' ? req.query.sort : undefined,
    page,
    limit,
  }));
});

exports.createBook = wrap((req, res) => {
  res.status(201).json(service.create(validateInput(req.body)));
});

exports.getBook = wrap((req, res) => {
  res.status(200).json(service.get(parseId(req.params.bookId, 404)));
});

exports.replaceBook = wrap((req, res) => {
  const id = parseId(req.params.bookId, 400);
  res.status(200).json(service.replace(id, validateInput(req.body)));
});

exports.updateBook = wrap((req, res) => {
  const id = parseId(req.params.bookId, 400);
  res.status(200).json(service.update(id, validatePatch(req.body)));
});

exports.deleteBook = wrap((req, res) => {
  service.remove(parseId(req.params.bookId, 404));
  res.status(204).send();
});