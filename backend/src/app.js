const express = require('express');
const healthRoutes = require('./routes/healthRoutes');
const projectRoutes = require('./routes/projectRoutes');
const giteaWebhookRoutes = require('./routes/giteaWebhookRoutes');
const { notFound, errorHandler } = require('./middleware/errorHandler');

const app = express();
app.use(express.json({ verify: (req, res, buffer) => { req.rawBody = Buffer.from(buffer); } }));
app.use('/api/health', healthRoutes);
app.use('/api/projects', projectRoutes);
app.use('/api/webhooks/gitea', giteaWebhookRoutes);
app.use(notFound);
app.use(errorHandler);

module.exports = app;
