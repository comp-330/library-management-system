const router = require('express').Router();
const c = require('../controllers/books.controller');
const { requireAuth, requireLibrarian } = require('../middleware/auth');

router.use(requireAuth);
router.get('/', c.listBooks);
router.post('/', requireLibrarian, c.createBook);
router.get('/:bookId', c.getBook);
router.put('/:bookId', requireLibrarian, c.replaceBook);
router.patch('/:bookId', requireLibrarian, c.updateBook);
router.delete('/:bookId', requireLibrarian, c.deleteBook);

module.exports = router;