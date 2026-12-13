const giteaWebhookService = require('../services/giteaWebhookService');

async function receive(req, res, next) {
  try {
    const result = await giteaWebhookService.processWebhook({
      event: req.get('X-Gitea-Event'),
      signature: req.get('X-Gitea-Signature') || req.get('X-Hub-Signature-256')?.replace(/^sha256=/, ''),
      rawBody: req.rawBody,
      payload: req.body,
    });
    return res.status(result.statusCode).json(result.body);
  } catch (error) {
    return next(error);
  }
}

module.exports = { receive };
