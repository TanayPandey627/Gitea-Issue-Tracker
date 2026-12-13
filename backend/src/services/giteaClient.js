const config = require('../config/env');

function repoPath(owner, repo) {
  return `/api/v1/repos/${encodeURIComponent(owner)}/${encodeURIComponent(repo)}`;
}

async function request(path, options = {}) {
  if (!config.giteaToken) throw new Error('GITEA_TOKEN is not configured.');
  const response = await fetch(`${config.giteaBaseUrl}${path}`, {
    ...options,
    headers: {
      Authorization: `token ${config.giteaToken}`,
      Accept: 'application/json',
      'Content-Type': 'application/json',
      ...options.headers,
    },
  });
  if (!response.ok) {
    const detail = await response.text();
    throw new Error(`Gitea API ${response.status}: ${detail.slice(0, 400)}`);
  }
  if (response.status === 204) return null;
  return response.json();
}

async function getIssueOptions(owner, repo) {
  const base = repoPath(owner, repo);
  const [labels, milestones] = await Promise.all([
    request(`${base}/labels?limit=50`),
    request(`${base}/milestones?state=open&limit=50`),
  ]);
  return { labels, milestones };
}

async function updateIssue(owner, repo, number, labels, milestone) {
  const base = `${repoPath(owner, repo)}/issues/${number}`;
  if (labels.length) {
    await request(`${base}/labels`, {
      method: 'POST',
      body: JSON.stringify({ labels: labels.map((label) => label.id) }),
    });
  }
  if (milestone) {
    await request(base, {
      method: 'PATCH',
      body: JSON.stringify({ milestone: milestone.id }),
    });
  }
}

module.exports = { getIssueOptions, updateIssue };
