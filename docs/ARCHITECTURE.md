# TeXleaf — Architecture

TeXleaf is a self-hosted, Overleaf-style collaborative LaTeX editor: write LaTeX in the
browser, compile to PDF, collaborate in real time, and version every project with a real
Git repository.

- **Backend** — Java 21, Spring Boot 3.4 (Gradle), PostgreSQL + Flyway, JGit, Spring
  WebSocket/STOMP, JWT security. Package root `com.tesseract.texleaf`.
- **Frontend** — Next.js 15 (App Router, JavaScript), CodeMirror 6, `@stomp/stompjs`.
- **Compiler** — [Tectonic](https://tectonic-typesetting.github.io/) (bundled binary), which
  auto-downloads CTAN packages on first use.
- **Runtime** — Docker Compose: `postgres` + `texleaf-backend` + `texleaf-frontend`.

---

## 1. System overview

```
                        Browser (Next.js SPA :3000)
                        │            │            │
                   REST │       WebSocket/STOMP   │ browser downloads
                  (JWT   │        (JWT in         │ (?access_token=…)
                 bearer) │      CONNECT frame)    │
                        ▼            ▼            ▼
        ┌───────────────────────────────────────────────────┐
        │            texleaf-backend (Spring Boot :8095)      │
        │                                                     │
        │  Controllers ─▶ Services ─▶ Repositories ─▶  JPA    │
        │       │             │                               │
        │       │             ├─▶ StorageService ─▶ disk      │
        │       │             ├─▶ GitService (JGit) ─▶ disk   │
        │       │             └─▶ CompileService ─▶ Tectonic  │
        │                                                     │
        └───────────┬───────────────────────────┬───────────┘
                    │                           │
              JDBC  ▼                    filesystem ▼
        ┌───────────────────┐        ┌─────────────────────────────┐
        │ PostgreSQL :5443  │        │ /data/projects/<id>/         │
        │ users, projects,  │        │   ├── main.tex, …  (git tree)│
        │ project_members,  │        │   ├── .git/                  │
        │ chat_messages     │        │   └── .texleaf/  (build out) │
        └───────────────────┘        └─────────────────────────────┘
```

Two sources of truth per project:

- **PostgreSQL** — identity, membership/roles, chat history, encrypted Git credentials,
  and project metadata (name, owner, root file).
- **The filesystem** — each project is a directory that is *also* a Git working tree; file
  contents and version history live here, not in the database.

---

## 2. Deployment (Docker Compose)

| Service | Image / build | Host port | Notes |
|---|---|---|---|
| `postgres` | `postgres:16-alpine` | `5443→5432` | volume `texleaf_postgres_data` |
| `texleaf-backend` | multi-stage Gradle → `temurin:21-jre-alpine` | `8095→8080` | bundles `tools/tectonic`; volumes `texleaf_projects` (`/data/projects`), `tectonic_cache` (`/data/cache`) |
| `texleaf-frontend` | multi-stage Node → Next standalone | `3000` | `NEXT_PUBLIC_API_BASE` baked at build time |

Key environment variables (see `compose.yml` / `application.yml`):

- `DB_HOST/PORT/NAME/USERNAME/PASSWORD` — datasource
- `JWT_SECRET`, `JWT_TTL_HOURS` — auth token signing
- `CRYPTO_SECRET` — AES key material for encrypting Git tokens at rest
- `CORS_ALLOWED_ORIGINS` — allowed browser origins
- `LATEX_ENGINE`, `LATEX_TIMEOUT_SECONDS` — compiler path & timeout
- `APP_STORAGE_ROOT` — project working-tree root
- `NEXT_PUBLIC_API_BASE` (frontend build arg) — backend URL as seen by the browser

The backend runtime image ships the Tectonic binary but **no `git` binary** — all Git
operations go through the JGit library.

---

## 3. Backend layering

The package layout mirrors the `kc-mis-*` service conventions.

```
com.tesseract.texleaf
├── controller/     REST endpoints (thin; validation + delegate + ResponseBuilder)
├── ws/             STOMP controller + WebSocket lifecycle listener
├── service/        business logic, transactions, disk/Git/compiler orchestration
├── repository/     Spring Data JPA repositories
├── model/
│   ├── entity/     JPA entities (User, Project, ProjectMember, ChatMessage)
│   └── enums/      ProjectRole
├── payload/
│   ├── common/     ApiResponse, ResponseBuilder, ErrorResponse, Pagination, metadata
│   ├── request/    inbound DTOs (records, Jakarta validation)
│   └── response/   outbound DTOs (records, mapped from entities)
├── security/       JwtService, JwtAuthFilter, WsAuthChannelInterceptor
├── constant/       ErrorCodes, SuccessCodes
├── config/         SecurityConfig, WebSocketConfig
└── exception/      AppException, TexleafException, GlobalExceptionHandler
```

### Unified response envelope

Every REST endpoint returns `ResponseEntity<ApiResponse<T>>`, built via `ResponseBuilder`:

```json
{
  "success": true,
  "code": "PROJECT_CREATED",
  "message": "Project created",
  "data": { "...": "..." },
  "pagination": null,
  "metadata": { "timestamp": "2026-07-06T10:00:00Z", "requestId": "uuid" },
  "error": null
}
```

Failures carry `success:false` and a populated `error: { code, message, details }`.
Machine-readable codes live in `constant/ErrorCodes` (errors) and `constant/SuccessCodes`
(success).

### Exception handling

- Domain code throws `TexleafException` (a subclass of `AppException` carrying an
  `HttpStatus` + machine code), via factory helpers (`TexleafException.notFound(...)`,
  `accessDenied(...)`, `gitError(...)`, …).
- `GlobalExceptionHandler` (`@RestControllerAdvice`) maps `AppException`, Spring validation
  errors, auth/authorization failures, upload-size limits, and any uncaught `Exception`
  onto the standard envelope through `ResponseBuilder`.

---

## 4. Data model

```
users ──1:N── projects ──1:N── project_members ──N:1── users
                 │
                 └──1:N── chat_messages

users            (id, username unique, email unique, password_hash, created_at)
projects         (id, name, owner_id→users, root_file,
                  git_username, git_token_enc,           ← encrypted PAT
                  created_at, updated_at)
project_members  (id, project_id→projects, user_id→users, role)   unique(project_id,user_id)
chat_messages    (id, project_id→projects, user_id→users, username, text, created_at)
```

Schema is versioned with Flyway (`ddl-auto: validate`, never `update`):

- `V1__init.sql` — users, projects, project_members
- `V2__chat.sql` — chat_messages
- `V3__git_credentials.sql` — `git_username`, `git_token_enc` on projects

### Roles / RBAC

`ProjectRole` is a ranked enum: `OWNER (3) > EDITOR (2) > VIEWER (1)`.
`AccessService.require(projectId, user, atLeast)` resolves the caller's membership and
enforces the minimum role on every project-scoped operation. Typical mapping:

- **VIEWER** — read files, view git history, compile, view/read PDF, chat
- **EDITOR** — all of the above + write/create/rename/delete files, commit, branch,
  push/pull, save Git credentials
- **OWNER** — all of the above + rename/delete project, manage members, set remote

---

## 5. Storage & file model

`StorageService` owns the on-disk layout under `APP_STORAGE_ROOT` (default `/data/projects`):

```
<root>/<projectId>/            ← the Git working tree
   ├── main.tex, chapters/…    ← user files
   ├── .git/                   ← real Git repository (managed by JGit)
   ├── .gitignore              ← ignores .texleaf/
   └── .texleaf/               ← compiler output (PDF, logs); git-ignored
```

`StorageService.resolve(projectId, relativePath)` is the security boundary for all file
access: it normalizes the path, rejects traversal outside the project dir, and refuses the
reserved `.git` and `.texleaf` prefixes. `FileService` builds the tree, and reads/writes
text and binary files through this resolver. Binary assets (images, PDFs) are served raw;
text files flow through the editor.

---

## 6. Git integration (JGit)

`GitService` performs every Git operation via JGit (no shell). Each project directory is
`git init`-ed at creation and gets an initial commit from the chosen template.

Supported operations: `status`, `log`, `commitAll`, working-tree diff, per-commit diff,
file-at-revision, revert (hard reset or per-file checkout), branch list/create/checkout,
set remote, push, pull, and clone-into (create a project from an existing repo).

Notable design points learned/encoded here:

- **Fetch refspec** — `setRemote` writes `+refs/heads/*:refs/remotes/origin/*` (and
  push/pull ensure it), otherwise JGit fetch/pull fail with *"Nothing to fetch"*.
- **Push integrates first** — a normal push runs a `pull --rebase` against the tracked
  branch so it fast-forwards even when the remote was created with a README; a **force**
  push (`setForce`) is offered for "make my project the source of truth".
- **Credential redaction** — credentials embedded in the transport URL are stripped from
  any error surfaced to the client.
- **Commit author** — commits are authored with the acting user's `username` + `email`
  (this is what GitHub uses to attribute contributors).

### Credential storage

`GitCredentialService` + `CryptoService` persist per-project Git credentials so the user
enters them once:

- Username stored in `projects.git_username`; PAT encrypted with **AES-GCM**
  (`CryptoService`, key = SHA-256 of `CRYPTO_SECRET`) into `projects.git_token_enc`.
- The token is **never returned to the browser** — `GET /remote` exposes only the username
  and a `hasCredentials` flag.
- `resolve(project, requestUser, requestToken)` prefers a one-off request override,
  otherwise decrypts and uses the stored credentials for push/pull.

---

## 7. LaTeX compilation

`CompileService` compiles a project's `rootFile` with the configured engine (Tectonic).

- Output goes to `<project>/.texleaf/` (`--outdir`), keeping the working tree clean.
- **One compile at a time per project** via a per-project `ReentrantLock`; a concurrent
  attempt returns `409 COMPILE_IN_PROGRESS`.
- The process is run with a timeout; stdout/stderr are drained on a separate thread to
  avoid pipe-buffer deadlocks.
- The result (`CompileResponse`) carries `compiled`, the full `log`, parsed `file:line`
  `errors`, and `pdfAvailable`. On failure the previous PDF is left in place, and the UI
  shows a "last successful build" banner.
- The compiled PDF is served inline via `GET /api/projects/{id}/pdf`.

First compile downloads TeX packages from CTAN into the `tectonic_cache` volume; later
compiles are fast.

---

## 8. Real-time collaboration (WebSocket / STOMP)

Endpoint `/ws` (SockJS-free STOMP). The JWT is sent in the STOMP `CONNECT` frame and
validated by `WsAuthChannelInterceptor`, which attaches the `Principal` to the session.

- Clients **subscribe** to `/topic/project/{id}` and **send** to `/app/project/{id}/{edit|cursor|chat|presence}`.
- `CollabController` handles inbound messages (role-checked via `AccessService`):
  - **edit** — persists the file (shared code path with autosave), assigns a per-file
    version, and broadcasts the new content (last-writer-wins).
  - **cursor** — broadcasts cursor position.
  - **chat** — persisted through `ChatService` (`chat_messages`) then broadcast; history is
    fetched on load via `GET /api/projects/{id}/chat`.
  - **presence** — registers the session in `PresenceService`.
- **Authoritative presence** — `PresenceService` tracks connected users per project keyed by
  STOMP session id. `WebSocketEventListener` removes a user on the real `SessionDisconnectEvent`
  (tab close, refresh, crash) and rebroadcasts the roster, so presence self-corrects without
  timeouts or client "leave" messages.

Collaborative editing is **last-writer-wins** per file (no OT/CRDT) — adequate for light
concurrent use.

---

## 9. Frontend

Next.js App Router, plain JavaScript, client-rendered editor.

```
frontend/
├── lib/api.js            fetch wrapper: attaches JWT, unwraps ApiResponse envelope,
│                          401 → redirect to login; apiBlob() + downloadUrl() for binaries
├── app/
│   ├── page.js           login / register
│   ├── projects/page.js  dashboard: list/create/clone/delete, ZIP download
│   └── editor/[id]/page.js  the editor shell (state, WebSocket, compile, file ops)
└── components/
    ├── FileTree.js       recursive tree, collapse carets, hover row actions
    ├── GitDrawer.js      changes / history / branches / remote+credentials
    ├── ChatDrawer.js     chat history + live messages
    ├── ShareModal.js     collaborator management
    ├── PromptModal.js    in-app text prompt (replaces window.prompt)
    └── ConfirmModal.js   in-app confirm (replaces window.confirm)
```

- **Auth** — JWT stored in `localStorage`; sent as `Authorization: Bearer` on REST and in
  the STOMP CONNECT frame. Browser-initiated downloads (PDF/ZIP/raw) pass the token as an
  `access_token` query param.
- **Editor** — CodeMirror 6 with the legacy `stex` mode; autosave debounced ~1.2 s (routed
  through the WebSocket edit channel when connected, else REST); `Ctrl+S` save,
  `Ctrl+Enter` compile.
- **Three-pane layout** — Files │ Editor │ PDF/Log, with **draggable splitters**; widths are
  clamped and persisted to `localStorage`. Stacks vertically on narrow screens.
- **UX** — modern CSS tooltips (no native `title`), hover-revealed file actions, toast
  notifications, and a compile-failure banner over a stale PDF.

---

## 10. API surface

```
POST /api/auth/register|login            GET /api/auth/me
GET/POST /api/projects                   POST /api/projects/clone
GET/PUT/DELETE /api/projects/{id}        GET /api/projects/{id}/zip
GET/POST /api/projects/{id}/members      DELETE /api/projects/{id}/members/{userId}
GET /api/projects/{id}/files             GET/PUT /api/projects/{id}/files/content
POST /api/projects/{id}/files[/rename|/upload]   DELETE /api/projects/{id}/files
GET /api/projects/{id}/files/raw         (binary assets)
POST /api/projects/{id}/compile          GET /api/projects/{id}/pdf
GET /api/projects/{id}/chat              (chat history)
GET  /api/projects/{id}/git/{status|log|diff|branches|remote}
POST /api/projects/{id}/git/{commit|revert|branches|remote|push|pull}
PUT/DELETE /api/projects/{id}/git/credentials
GET /api/projects/{id}/git/commits/{sha}/{diff|file}
WS  /ws → subscribe /topic/project/{id}, send /app/project/{id}/{edit|cursor|chat|presence}
```

---

## 11. Key flows

**Auth** → register/login returns a signed JWT; `JwtAuthFilter` validates it on each request
and sets a stateless `SecurityContext` (no server session).

**Create project** → insert `projects` + owner `project_members` row → create dir →
`git init` → write template files → initial commit.

**Edit** → keystroke → debounced autosave → WebSocket `edit` (or REST) → `FileService.write`
to disk → broadcast to collaborators; the file is a plain file in the Git working tree.

**Compile** → save → `POST /compile` → `CompileService` runs Tectonic into `.texleaf/` →
returns log/errors → UI fetches `GET /pdf`.

**Push** → resolve stored (encrypted) credentials → ensure fetch refspec →
`pull --rebase` (unless force) → push → redacted status returned.

---

## 12. Design decisions & trade-offs

- **Filesystem as the file store** lets Git operate natively (real history, diffs, remotes)
  and keeps large text out of the database — at the cost of node-local storage (single
  backend instance; scale-out needs shared/replicated storage).
- **Last-writer-wins editing** keeps the collaboration path simple; a future OT/CRDT layer
  could add conflict-free concurrent editing.
- **Stateless JWT** simplifies horizontal scaling of the API; there is no server-side
  session or token revocation list.
- **Per-project encrypted credentials** trade a little key-management responsibility
  (`CRYPTO_SECRET`) for the convenience of entering a PAT once.
- **Tectonic** avoids shipping a multi-GB TeX Live install; the first compile pays a
  one-time package-download cost that is then cached.
