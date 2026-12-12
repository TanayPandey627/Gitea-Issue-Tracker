const giteaWebhookService = require('../services/giteaWebhookService');

function receive(req, res, next) {
  try {
    const result = giteaWebhookService.processPullRequestEvent(
      req.get('X-Gitea-Event'),
      req.body,
    );
    return res.status(result.statusCode).json(result.body);
  } catch (error) {
    return next(error);
  }
}

module.exports = { receive };
