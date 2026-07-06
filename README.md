# TeXleaf — Overleaf-style LaTeX editor

Self-hosted collaborative LaTeX editor: write LaTeX in the browser, compile to PDF,
and version every project with a real Git repository.

| Layer     | Stack |
|-----------|-------|
| Backend   | Java 21, Spring Boot 3.4 (Gradle), Spring Security + JWT, JPA, Flyway, PostgreSQL, JGit, WebSocket/STOMP |
| Frontend  | Next.js 15 (App Router), CodeMirror 6, @stomp/stompjs |
| Compile   | [Tectonic](https://tectonic-typesetting.github.io/) LaTeX engine (bundled) |
| Runtime   | Docker Compose (postgres + backend + frontend) |

## Features

- **Auth** — register / login with JWT (BCrypt-hashed passwords)
- **Projects** — create from templates (article / report / beamer / blank), rename, delete, download as ZIP
- **Sharing** — add collaborators by username or email as `EDITOR` or `VIEWER` (role-checked on every endpoint)
- **Files** — folder tree, create / rename / move / delete, binary upload, path-traversal-safe
- **Editor** — CodeMirror 6 with LaTeX highlighting, autosave (1.2 s debounce), live PDF preview, compile log with parsed `file:line` errors
- **Git** — every project is a real git repo:
  status · working-tree diff · commit · history with per-commit diffs · file content at any revision ·
  revert (hard reset or per-file) · branches (list / create / switch) ·
  remotes (set origin, push / pull with username+token — credentials never stored) ·
  clone an existing repo as a new project
- **Real-time collaboration** — WebSocket/STOMP: shared editing (last-writer-wins), presence avatars, project chat

## API conventions

All REST responses use the common envelope (same structure as kc-mis services):

```json
{
  "success": true,
  "code": "PROJECT_CREATED",
  "message": "Project created",
  "data": { },
  "pagination": null,
  "metadata": { "timestamp": "…", "requestId": "…" },
  "error": null
}
```

Errors flow through `AppException` → `GlobalExceptionHandler` → `ResponseBuilder.error(...)`
with machine-readable codes from `constant/ErrorCodes.java`; success codes live in
`constant/SuccessCodes.java`.

## Run with Docker (recommended)

```bash
docker compose up -d --build
```

- UI: http://localhost:3000
- API: http://localhost:8095 (health: `/actuator/health`)
- PostgreSQL: localhost:5443 (`texleaf_user` / `texleaf_pass` / `texleaf_db`)

First compile downloads the TeX bundle over the network (cached afterwards in the
`texleaf_tectonic_cache` volume, so later compiles are fast).

Configuration via environment (see `compose.yml`): `JWT_SECRET`, `CORS_ALLOWED_ORIGINS`,
`NEXT_PUBLIC_API_BASE` (browser-visible backend URL, build arg), `DB_*`, `LATEX_TIMEOUT_SECONDS`.

## Run locally (dev)

```bash
docker compose up -d postgres          # DB only
./gradlew bootRun                      # backend on :8095
cd frontend && npm install && npm run dev   # UI on :3000
```

The local backend uses `./tools/tectonic` and stores projects under `./data/projects`.

## API sketch

```
POST /api/auth/register|login           GET /api/auth/me
GET/POST /api/projects                  POST /api/projects/clone
GET/PUT/DELETE /api/projects/{id}       GET /api/projects/{id}/zip
GET/POST /api/projects/{id}/members     DELETE /api/projects/{id}/members/{uid}
GET /api/projects/{id}/files            GET/PUT /api/projects/{id}/files/content
POST /api/projects/{id}/files[/rename|/upload]   DELETE /api/projects/{id}/files
GET /api/projects/{id}/files/raw        (binary assets)
POST /api/projects/{id}/compile         GET /api/projects/{id}/pdf
GET /api/projects/{id}/git/{status|log|diff|branches|remote}
POST /api/projects/{id}/git/{commit|revert|branches|remote|push|pull}
GET /api/projects/{id}/git/commits/{sha}/{diff|file}
WS  /ws (JWT in CONNECT header) → subscribe /topic/project/{id},
    send /app/project/{id}/{edit|cursor|chat|presence}
```

## Notes / limitations

- Collaborative editing is last-writer-wins per file (no OT/CRDT); fine for light concurrent use.
- Browser-initiated downloads (ZIP, raw files) pass the JWT as an `access_token` query param.
- Git push/pull credentials are used per-request only and never persisted.
