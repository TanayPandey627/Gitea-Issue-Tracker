# Gitea Issue Tracker Backend

Spring Boot and MongoDB backend for project management and signed Gitea issue webhooks. Open issues are classified with Ollama by default or OpenAI when selected, then updated with existing repository labels and open milestones.

## Requirements

- Java 21 or newer
- Maven 3.9 or newer
- MongoDB running locally or a MongoDB Atlas URI
- Gitea with repository issue read/write access
- Ollama and a downloaded model for local AI classification, unless OpenAI is selected

## Configure

Copy `backend/.env.example` to `backend/.env`, then set the Gitea token, repository owner and name, and webhook secret. Keep `backend/.env` private; it is ignored by Git.

```env
PORT=3001
MONGODB_URI=mongodb://127.0.0.1:27017/issue_tracker
GITEA_BASE_URL=http://localhost:3000
GITEA_TOKEN=your_gitea_access_token
GITEA_REPOSITORY_OWNER=your_gitea_username_or_org
GITEA_REPOSITORY_NAME=your_repository_name
GITEA_WEBHOOK_SECRET=your_long_random_webhook_secret
AI_PROVIDER=ollama
OLLAMA_BASE_URL=http://localhost:11434
OLLAMA_MODEL=gemma4:e2b
OPENAI_API_KEY=
OPENAI_MODEL=gpt-4o-mini
```

Install Ollama for Windows from [ollama.com/download](https://ollama.com/download) and run `ollama pull gemma4:e2b` for local classification. For OpenAI, set `AI_PROVIDER=openai` and configure `OPENAI_API_KEY` and `OPENAI_MODEL`.

## Start

From the project root, run:

```powershell
cd backend
.\run.ps1
```

The script uses the project's local Maven cache and loads `backend/.env`. Stop it with `Ctrl+C`.

The app listens on `http://localhost:3001`. Check `http://localhost:3001/api/health`.

## Gitea webhook

In the target repository, open **Settings → Webhooks → Add Webhook → Gitea** and set:

- Target URL: `http://host.docker.internal:3001/api/webhooks/gitea` when Gitea runs in Docker and the backend runs directly on Windows
- POST Content Type: `application/json`
- Secret: the same value as `GITEA_WEBHOOK_SECRET`
- Trigger: **Issue Events**; enable opened, edited, reopened, closed, and deleted. Also enable issue assignment, label, milestone, and comment events so those changes are mirrored too.
- Active: enabled

If Gitea runs in Docker and its delivery log reports an egress-policy denial, allow the host address and backend port in Gitea's persistent `app.ini` under `[security] ALLOWED_HOST_LIST`, then restart Gitea. Use the current Docker host address; it can change between setups. The webhook URL must remain reachable from inside the Gitea container.

The receiver verifies Gitea's HMAC-SHA256 signature on the raw request body. Opened, edited, and reopened issues are upserted by repository and issue number, then classified. Closed issues are recorded but not reclassified. Unsupported events and actions are acknowledged and ignored.

To import existing issues and comments for the configured repository into MongoDB, call `POST /api/sync/gitea` after configuring `GITEA_REPOSITORY_OWNER` and `GITEA_REPOSITORY_NAME`. The import is idempotent and reconciles deleted issues and comments. Webhooks keep later creates, edits, closes, reopens, deletes, assignments, labels, milestones, and issue comments in sync.

## Triage behavior

The backend fetches repository labels and open milestones, asks the selected AI provider to choose only from those options, validates the response, applies the selected labels and milestone through Gitea's API, and stores the result in MongoDB. A failed classification is stored with triage status `failed` and returns an error so Gitea can retry.

## API

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/api/health` | Backend and MongoDB status |
| GET | `/api/issues` | List issues stored from Gitea |
| GET | `/api/issues/{owner}/{repository}/{number}/comments` | List MongoDB-stored comments for an issue |
| POST | `/api/sync/gitea` | Import all existing issues from the configured Gitea repository |
| GET | `/api/projects` | List projects |
| GET | `/api/projects/:id` | Get a project |
| POST | `/api/projects` | Create a project |
| PUT | `/api/projects/:id` | Update a project |
| DELETE | `/api/projects/:id` | Delete a project |
| POST | `/api/webhooks/gitea` | Receive signed Gitea issue and pull request webhooks |

Project and issue data stay in MongoDB's `projects` and `issues` collections. A unique repository and issue number index keeps repeated webhook deliveries idempotent.
