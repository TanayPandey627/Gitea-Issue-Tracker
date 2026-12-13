const dotenv = require('dotenv');

dotenv.config();

module.exports = {
  port: Number(process.env.PORT) || 3001,
  mongoUri: process.env.MONGODB_URI || 'mongodb://127.0.0.1:27017/issue_tracker',
  giteaBaseUrl: (process.env.GITEA_BASE_URL || 'http://localhost:3000').replace(/\/$/, ''),
  giteaToken: process.env.GITEA_TOKEN || '',
  giteaWebhookSecret: process.env.GITEA_WEBHOOK_SECRET || '',
  aiProvider: (process.env.AI_PROVIDER || 'ollama').toLowerCase(),
  ollamaBaseUrl: (process.env.OLLAMA_BASE_URL || 'http://localhost:11434').replace(/\/$/, ''),
  ollamaModel: process.env.OLLAMA_MODEL || 'gemma4:e2b',
  openaiApiKey: process.env.OPENAI_API_KEY || '',
  openaiModel: process.env.OPENAI_MODEL || 'gpt-4o-mini',
};
