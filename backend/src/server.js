const app = require('./app');
const config = require('./config/env');
const { connectDatabase } = require('./config/database');

async function startServer() {
  try {
    await connectDatabase();
    app.listen(config.port, () => {
      console.log(`Backend listening on http://localhost:${config.port}`);
      console.log('MongoDB connected.');
    });
  } catch (error) {
    console.error('Failed to start backend:', error.message);
    process.exit(1);
  }
}

startServer();
