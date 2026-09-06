# AI Workspace

![CI](https://github.com/A-shlesh/ai-workspace/actions/workflows/ci.yml/badge.svg)

An AI-powered document workspace with RAG capabilities: Spring Boot backend, FastAPI AI service, React frontend, backed by PostgreSQL, Redis, MinIO, and Qdrant.

## Prerequisites

- Docker + Docker Compose
- Node.js 18+ (for the frontend, which runs outside Docker)
- Java 21 and Maven only needed if building the backend outside Docker for local dev — not required for `docker compose up`

## 1. Clone the repo

```bash
git clone https://github.com/A-shlesh/ai-workspace.git
cd ai-workspace
```

## 2. Set up environment files

Three `.env` files are required and are all gitignored — copy the examples and fill in real values:

```bash
cp .env.example .env
cp aiworkspace/.env.example aiworkspace/.env
cp ai-service/.env.example ai-service/.env
```

- **`.env`** (repo root) — Postgres and MinIO root credentials. Read directly by Docker Compose to fill in the `${...}` placeholders inside `docker-compose.yml` itself (postgres/minio service config, backend's datasource URL). This is separate from the two files below and is required even though the backend and ai-service don't read it directly.
- **`aiworkspace/.env`** — backend-only secrets: `JWT_SECRET`, `MINIO_BUCKET_NAME`. Injected into the backend container via `env_file`.
- **`ai-service/.env`** — Qdrant URL, MinIO access keys, your Gemini API key (get one at https://aistudio.google.com/apikey).

Generate a real `JWT_SECRET` rather than using the placeholder:

```bash
openssl rand -base64 32
```

## 3. Start all containerized services

From the repo root:

```bash
docker compose up --build
```

This brings up, in dependency order gated by health checks: Postgres, Redis, MinIO, Qdrant, the Spring Boot backend (waits for Postgres/Redis/MinIO to be healthy), and the ai-service (waits for Qdrant to be healthy).

No manual migration step is needed — Flyway runs automatically on backend startup and brings the schema to the latest version (currently `V9`).

Verify everything is up:

- Backend: http://localhost:8080
- AI service: http://localhost:8000/docs (FastAPI Swagger UI)
- MinIO console: http://localhost:9001
- Qdrant dashboard: http://localhost:6333/dashboard

## 4. Start the frontend (outside Docker)

```bash
cd frontend
npm install
npm run dev
```

Frontend runs at http://localhost:5173 and talks to the backend at http://localhost:8080.

## Ports

| Service     | Port(s)     |
|-------------|-------------|
| Frontend    | 5173        |
| Backend     | 8080        |
| AI service  | 8000        |
| Postgres    | 5432        |
| Redis       | 6379        |
| MinIO       | 9000 / 9001 |
| Qdrant      | 6333 / 6334 |

## Troubleshooting

- **Backend crash-loops on startup** — check `docker compose logs postgres` and confirm the healthcheck is passing; the backend won't start until Postgres, Redis, and MinIO all report healthy.
- **ai-service can't reach Qdrant** — Qdrant now has a healthcheck; if it never turns healthy, check `docker compose logs qdrant`.
- **401s on streaming endpoints** — confirm your JWT token is valid; this is unrelated to Docker setup.
- If you ever paste a real API key into a chat, issue, or PR, rotate it immediately.