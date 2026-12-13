# Gitea Issue Tracker Backend

Express and MongoDB backend that receives signed Gitea issue webhooks, classifies issues with a local Ollama model by default (or OpenAI when selected), and applies existing repository labels and open milestones through the Gitea API.

## Requirements

- Node.js 18 or newer (Node 20+ recommended)
- MongoDB running locally or a MongoDB Atlas URI
- Gitea with repository issue read/write access
- Ollama and a downloaded model for local AI classification; no model API key is needed

## Configure

Create `backend/.env` and set:

```env
PORT=3001
MONGODB_URI=mongodb://127.0.0.1:27017/issue_tracker
GITEA_BASE_URL=http://localhost:3000
GITEA_TOKEN=your_gitea_access_token
GITEA_WEBHOOK_SECRET=your_long_random_webhook_secret
AI_PROVIDER=ollama
OLLAMA_BASE_URL=http://localhost:11434
OLLAMA_MODEL=gemma4:e2b
```

Install Ollama for Windows from [ollama.com/download](https://ollama.com/download), start the Ollama app, then download the configured model from PowerShell:

```powershell
ollama pull gemma4:e2b
ollama list
```

The first model download is several gigabytes. Ollama runs the model on your computer; generation speed depends on available memory and hardware. The local API listens on `http://localhost:11434` by default.

The Gitea token needs permission to read repository labels and milestones and write issue updates. Create it from Gitea **User Settings → Applications**. Choose a long random webhook secret yourself and enter the same value in `.env` and the Gitea webhook form. Never commit `.env` or share its contents.

### Optional OpenAI provider

To use OpenAI instead of Ollama, set `AI_PROVIDER=openai`, then configure `OPENAI_API_KEY` and `OPENAI_MODEL`. OpenAI API usage is billed separately from ChatGPT and requires an active API credit balance.

### Start the backend

```powershell
npm install
npm run dev
```

The server waits for MongoDB before listening. Check `http://localhost:3001/api/health`.

## Configure Gitea webhook

In the target repository, open **Settings → Webhooks → Add Webhook → Gitea** and set:

- Target URL: `http://host.docker.internal:3001/api/webhooks/gitea` when Gitea runs in Docker and the backend runs directly on Windows
- POST Content Type: `application/json`
- Secret: the same value as `GITEA_WEBHOOK_SECRET`
- Trigger: **Issue Events**; enable opened, edited, reopened, and closed
- Active: enabled

The receiver verifies the raw request body using Gitea's HMAC-SHA256 signature header. Opened, edited, and reopened issues are stored/upserted by repository and issue number, then classified. Closed issues are recorded but not reclassified. Unsupported events/actions are acknowledged and ignored.

Gitea restricts webhooks from calling private host addresses. If its delivery log reports an egress-policy denial, add the resolved Docker host IP and backend port to `[security] ALLOWED_HOST_LIST` in Gitea's persistent `app.ini`, then restart Gitea. For this local setup the entry is `192.168.65.254:3001`; it may need updating if Docker assigns a different host IP. See [Gitea's egress allowlist settings](https://docs.gitea.com/administration/config-cheat-sheet/).

## Triage behavior

For an open issue, the backend fetches the repository's existing labels and open milestones, asks the selected AI provider to choose only from those options, validates the returned names against Gitea's options, applies the selected labels/milestone through Gitea's API, then stores the result in MongoDB. Ollama uses its local `/api/chat` endpoint with JSON response mode. If Ollama is not running or the configured model is missing, the issue is stored with triage status `failed` and Gitea can retry the delivery.

The model receives the issue title, description, and available label/milestone names. Configure repository labels and milestones before testing. The model may make imperfect suggestions; review early assignments and tune the prompt/rules before relying on unattended triage.

## Current API

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/api/health` | Backend and MongoDB status |
| GET | `/api/projects` | List projects |
| GET | `/api/projects/:id` | Get a project |
| POST | `/api/projects` | Create a project |
| PUT | `/api/projects/:id` | Update a project |
| DELETE | `/api/projects/:id` | Delete a project |
| POST | `/api/webhooks/gitea` | Receive signed Gitea issue and pull request webhooks |

Issues are stored in the MongoDB `issues` collection with repository, number, text, current status, selected labels/milestone, and triage state. The unique repository/number index makes repeated webhook deliveries idempotent.
