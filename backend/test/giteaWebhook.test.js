const test = require('node:test');
const assert = require('node:assert/strict');
const { processPullRequestEvent } = require('../src/services/giteaWebhookService');

function samplePayload(action = 'opened') {
  return {
    action,
    number: 42,
    repository: {
      name: 'demo-project',
      owner: { login: 'octocat' },
    },
    pull_request: {
      number: 42,
      title: 'Add sample feature',
      user: { login: 'contributor' },
    },
  };
}

test('processes an opened pull request and extracts expected details', () => {
  const result = processPullRequestEvent('pull_request', samplePayload('opened'));

  assert.equal(result.statusCode, 200);
  assert.equal(result.body.received, true);
  assert.equal(result.body.processed, true);
  assert.deepEqual(result.body.pullRequest, {
    repositoryName: 'demo-project',
    repositoryOwner: 'octocat',
    pullRequestNumber: 42,
    pullRequestTitle: 'Add sample feature',
    pullRequestAuthor: 'contributor',
    action: 'opened',
  });
});

test('processes synchronized pull request events', () => {
  const result = processPullRequestEvent('pull_request', samplePayload('synchronized'));
  assert.equal(result.body.processed, true);
});

test('acknowledges but ignores unsupported pull request actions', () => {
  const result = processPullRequestEvent('pull_request', samplePayload('closed'));
  assert.equal(result.statusCode, 200);
  assert.equal(result.body.received, true);
  assert.equal(result.body.processed, false);
});

test('rejects non pull request events', () => {
  assert.throws(
    () => processPullRequestEvent('push', samplePayload()),
    { status: 400, message: 'Expected a Gitea pull_request event.' },
  );
});

test('rejects incomplete pull request payloads', () => {
  const payload = samplePayload();
  delete payload.pull_request.user;
  assert.throws(
    () => processPullRequestEvent('pull_request', payload),
    { status: 400, message: 'Pull request payload is missing valid repository or pull request details.' },
  );
});

test('rejects a payload that is not an object', () => {
  assert.throws(
    () => processPullRequestEvent('pull_request', null),
    { status: 400, message: 'Webhook payload must be a JSON object.' },
  );
});
