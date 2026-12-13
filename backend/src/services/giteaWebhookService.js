const crypto = require('node:crypto');
const config = require('../config/env');
const Issue = require('../models/issueModel');
const giteaClient = require('./giteaClient');
const issueTriageService = require('./issueTriageService');

const SUPPORTED_ACTIONS = new Set(['opened', 'synchronized']);
const ISSUE_ACTIONS = new Set(['opened', 'edited', 'reopened', 'closed']);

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

function verifySignature(rawBody, signature) {
  if (!config.giteaWebhookSecret) {
    const error = new Error('GITEA_WEBHOOK_SECRET is not configured.');
    error.status = 503;
    throw error;
  }
  if (!Buffer.isBuffer(rawBody) || typeof signature !== 'string' || !/^[a-f0-9]{64}$/i.test(signature)) {
    const error = new Error('Missing or invalid Gitea webhook signature.');
    error.status = 401;
    throw error;
  }
  const expected = crypto.createHmac('sha256', config.giteaWebhookSecret).update(rawBody).digest();
  const received = Buffer.from(signature, 'hex');
  if (received.length !== expected.length || !crypto.timingSafeEqual(received, expected)) {
    const error = new Error('Invalid Gitea webhook signature.');
    error.status = 401;
    throw error;
  }
}

function getIssueDetails(payload) {
  if (!payload || typeof payload !== 'object' || Array.isArray(payload)) {
    const error = new Error('Webhook payload must be a JSON object.');
    error.status = 400;
    throw error;
  }
  const repo = payload.repository;
  const issue = payload.issue;
  const owner = repo?.owner?.login || repo?.owner?.username || repo?.owner?.name;
  const name = repo?.name;
  const number = issue?.number ?? payload.number;
  if (
    typeof owner !== 'string' || !owner.trim() || typeof name !== 'string' || !name.trim() ||
    !Number.isInteger(number) || number < 1 || typeof issue?.title !== 'string' || !issue.title.trim()
  ) {
    const error = new Error('Issue webhook is missing a valid repository, issue number, or title.');
    error.status = 400;
    throw error;
  }
  return { owner: owner.trim(), name: name.trim(), number, issue };
}

async function processIssueEvent(payload) {
  const action = payload.action;
  if (typeof action !== 'string' || !action.trim()) {
    const error = new Error('Issue webhook payload must include an action.');
    error.status = 400;
    throw error;
  }
  if (!ISSUE_ACTIONS.has(action)) {
    return { statusCode: 200, body: { received: true, processed: false, message: `Issue action '${action}' is ignored.` } };
  }
  if (payload.issue?.is_pull === true || payload.issue?.pull_request) {
    return { statusCode: 200, body: { received: true, processed: false, message: 'Pull request issue event ignored.' } };
  }

  const { owner, name, number, issue } = getIssueDetails(payload);
  const status = issue.state === 'closed' || action === 'closed' ? 'closed' : 'open';
  const key = { repositoryOwner: owner, repositoryName: name, issueNumber: number };
  const record = {
    ...key,
    title: issue.title.trim(),
    description: typeof issue.body === 'string' ? issue.body : '',
    status,
    url: issue.html_url || issue.url || '',
    triageStatus: status === 'closed' ? 'skipped' : 'pending',
    triageReason: status === 'closed' ? 'Closed issues are not automatically triaged.' : '',
  };
  await Issue.findOneAndUpdate(key, { $set: record }, { upsert: true, new: true, runValidators: true, setDefaultsOnInsert: true });
  if (status === 'closed') {
    return { statusCode: 200, body: { received: true, processed: true, issue: { ...key, triageStatus: 'skipped' } } };
  }

  try {
    const { labels, milestones } = await giteaClient.getIssueOptions(owner, name);
    const result = await issueTriageService.classify(record, labels, milestones);
    let updatedAt = null;
    if (!result.skipped) {
      const labelsById = new Map(labels.map((label) => [label.id, label]));
      const labelsByName = new Map(labels.map((label) => [label.name.toLowerCase(), label]));
      const existingLabels = (Array.isArray(issue.labels) ? issue.labels : [])
        .map((label) => labelsById.get(label.id) || labelsByName.get(String(label.name || label).toLowerCase()))
        .filter(Boolean);
      const finalLabels = [...new Map([...existingLabels, ...result.labels].map((label) => [label.id, label])).values()];
      await giteaClient.updateIssue(owner, name, number, finalLabels, result.milestone);
      updatedAt = new Date();
      result.labels = finalLabels;
    }
    await Issue.findOneAndUpdate(key, {
      $set: {
        labels: result.skipped
          ? (issue.labels || []).map((label) => label.name || label)
          : result.labels.map((label) => label.name),
        milestone: result.milestone?.title || issue.milestone?.title || '',
        triageStatus: result.skipped ? 'skipped' : 'completed',
        triageReason: result.reason,
        giteaUpdatedAt: updatedAt,
      },
    });
    return {
      statusCode: 200,
      body: {
        received: true,
        processed: true,
        issue: {
          ...key,
          triageStatus: result.skipped ? 'skipped' : 'completed',
          labels: result.skipped ? (issue.labels || []).map((label) => label.name || label) : result.labels.map((label) => label.name),
          milestone: result.milestone?.title || issue.milestone?.title || '',
        },
      },
    };
  } catch (error) {
    await Issue.findOneAndUpdate(key, { $set: { triageStatus: 'failed', triageReason: error.message.slice(0, 500) } });
    throw error;
  }
}

async function processWebhook({ event, signature, rawBody, payload }) {
  verifySignature(rawBody, signature);
  if (event === 'issues') return processIssueEvent(payload);
  if (event === 'pull_request') {
    const result = processPullRequestEvent(event, payload);
    return result;
  }
  return { statusCode: 200, body: { received: true, processed: false, message: `Gitea event '${event || 'unknown'}' is ignored.` } };
}

module.exports = { processPullRequestEvent, processIssueEvent, processWebhook };
