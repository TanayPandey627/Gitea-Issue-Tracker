# Issue Tracker Backend

A small Express and MongoDB backend foundation for the Gitea Issue Tracker.

## Requirements

- Node.js 18 or newer
- npm
- A local MongoDB server or MongoDB Atlas connection string

## Install and configure

```powershell
cd backend
npm install
Copy-Item .env.example .env
```

Edit `.env` with your MongoDB connection string:

```env
PORT=3000
MONGODB_URI=mongodb://127.0.0.1:27017/issue_tracker
```

For Atlas, replace the local URI with the connection string provided by your cluster. Keep credentials private in `.env` and do not commit that file. Mongoose creates collections as documents are first saved.

## Start

```powershell
npm run dev
```

Use `npm start` for a regular Node.js start. The server waits for MongoDB to connect before listening for requests. The health endpoint reports the database connection state.

## API

All endpoints use JSON.

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/api/health` | Server and database connection status |
| GET | `/api/projects` | List projects |
| GET | `/api/projects/:id` | Get one project |
| POST | `/api/projects` | Create a project (`name` required, `description` optional) |
| PUT | `/api/projects/:id` | Replace a project's name and description |
| DELETE | `/api/projects/:id` | Delete a project |
| POST | `/api/webhooks/gitea` | Receive Gitea pull request webhooks |

### Gitea webhook receiver

Configure a Gitea webhook with the target URL `http://localhost:3000/api/webhooks/gitea`, content type `application/json`, and the Pull Request event. The receiver validates the payload and logs details for `opened` and `synchronized` actions. Other pull request actions are acknowledged and ignored. This starter endpoint does not authenticate webhook signatures.

Run the sample payload tests with `npm test`.

Example:

```json
{ "name": "Website refresh", "description": "Track the redesign issues" }
```

Project documents and issue documents use MongoDB collections. Issue endpoints are intentionally not implemented yet.

## Structure

```text
src/
  app.js                 Express app and route mounting
  server.js              Database startup and HTTP listener
  config/                Environment and MongoDB configuration
  controllers/           HTTP request and response handling
  middleware/            Centralized 404 and error handling
  models/                Mongoose schemas and database operations
  routes/                API route definitions
  services/              Basic project validation and business logic
```

The initial models include users, projects, and issues. Authentication and user management are not implemented.
