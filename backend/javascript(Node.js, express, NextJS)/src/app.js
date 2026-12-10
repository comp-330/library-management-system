const express = require('express');
const cors = require('cors');
const helmet = require('helmet');
const errorMiddleware = require('./middlewares/error.middleware');
const notFoundMiddleware = require('./middlewares/not-found.middleware');

// Configures middleware and exposes the Express application.
const app = express();

app.use(helmet());
app.use(cors());
app.use(express.json());
app.use(express.urlencoded({ extended: true }));

app.get('/health', (_request, response) => {
  response.status(200).json({ status: 'ok' });
});

app.use(notFoundMiddleware);
app.use(errorMiddleware);

module.exports = app;
