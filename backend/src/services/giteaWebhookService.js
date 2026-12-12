const SUPPORTED_ACTIONS = new Set(['opened', 'synchronized']);

function badRequest(message) {
  const error = new Error(message);
  error.status = 400;
  return error;
}

function processPullRequestEvent(eventHeader, payload) {
  if (!payload || typeof payload !== 'object' || Array.isArray(payload)) {
    throw badRequest('Webhook payload must be a JSON object.');
  }

  const event = eventHeader || payload.event;
  if (event !== 'pull_request') {
    throw badRequest('Expected a Gitea pull_request event.');
  }

  const { repository, pull_request: pullRequest, action } = payload;
  if (!repository || !pullRequest || !action) {
    throw badRequest('Payload must include repository, pull_request, and action.');
  }

  const repositoryName = repository.name;
  const repositoryOwner = repository.owner?.login || repository.owner?.username;
  const pullRequestNumber = pullRequest.number;
  const pullRequestTitle = pullRequest.title;
  const pullRequestAuthor = pullRequest.user?.login || pullRequest.user?.username;

  if (
    typeof repositoryName !== 'string' || !repositoryName.trim() ||
    typeof repositoryOwner !== 'string' || !repositoryOwner.trim() ||
    !Number.isInteger(pullRequestNumber) || pullRequestNumber < 1 ||
    typeof pullRequestTitle !== 'string' || !pullRequestTitle.trim() ||
    typeof pullRequestAuthor !== 'string' || !pullRequestAuthor.trim() ||
    typeof action !== 'string' || !action.trim()
  ) {
    throw badRequest('Pull request payload is missing valid repository or pull request details.');
  }

  const details = {
    repositoryName,
    repositoryOwner,
    pullRequestNumber,
    pullRequestTitle,
    pullRequestAuthor,
    action,
  };

  if (!SUPPORTED_ACTIONS.has(action)) {
    return {
      statusCode: 200,
      body: { received: true, processed: false, message: `Pull request action '${action}' is ignored.` },
    };
  }

  console.log('Gitea pull request webhook received:', details);
  return {
    statusCode: 200,
    body: { received: true, processed: true, pullRequest: details },
  };
}

module.exports = { processPullRequestEvent };
