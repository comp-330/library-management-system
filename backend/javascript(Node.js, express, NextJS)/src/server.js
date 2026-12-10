const app = require('./app');
const environment = require('./config/environment');
const logger = require('./config/logger');
const pool = require('./config/database');

// Starts the HTTP server and owns application lifecycle cleanup.
const server = app.listen(environment.port, () => {
  logger.info(`Server listening on port ${environment.port}`);
});

async function shutdown(signal) {
  logger.info(`${signal} received; shutting down`);

  server.close(async (error) => {
    if (error) {
      logger.error('HTTP server shutdown failed', error);
      process.exitCode = 1;
    }

    await pool.end();
    process.exit();
  });
}

process.once('SIGINT', () => shutdown('SIGINT'));
process.once('SIGTERM', () => shutdown('SIGTERM'));
