# 🚀 Team Task Manager (TTM)

A full-stack web application for team collaboration, project management, and task tracking with hardened JWT authentication, role-based access control, and an interactive Kanban workspace.

## 🏗 Project Architecture

```text
ttm/
├── frontend/             # React + Vite
│   ├── Dockerfile        # Multi-stage Nginx build
│   ├── nginx.conf        # SPA fallback routing
│   ├── railway.toml      # Deployment config
│   └── src/
│       ├── api/api.js    # Axios client with JWT + refresh token interceptors
│       ├── components/   # AppLayout, Sidebar (mobile drawer), ProfileModal
│       ├── context/      # Auth state & session management
│       ├── pages/        # Login, Signup, Dashboard, Projects, Kanban, Tasks, Team
│       └── index.css     # Solaris Light design system & responsive styles
└── backend/              # Spring Boot 3.2 + Local MongoDB
    ├── Dockerfile        # Multi-stage Maven + JRE 17 build
    ├── railway.toml      # Deployment config
    └── src/main/java/com/ttm/
        ├── config/       # SecurityConfig (CORS, headers, JSON 401/403 handlers)
        ├── controller/   # Auth, User, Project, Task, Dashboard REST controllers
        ├── dto/          # Validated request/response & ApiError DTOs
        ├── exception/    # Custom exceptions & GlobalExceptionHandler
        ├── model/        # User, RefreshToken, Project, Task, TaskComment, ActivityLog
        ├── repository/   # Spring Data MongoDB repositories
        ├── security/     # JwtUtils, JwtAuthFilter, RateLimitFilter, UserPrincipal
        └── service/      # Auth, User, Project, Task, Comment, Activity, Dashboard
```

## ⚙️ Requirements

- **Java 17+** (Backend)
- **Node.js 20+** (Frontend)
- **MongoDB 7+** (Local offline MongoDB by default; optional MongoDB Atlas / cloud URI)

---

## 🔧 Local Development Setup

### 1. Database Setup (Offline Local MongoDB)
- Install and start MongoDB Community locally (e.g. `brew services start mongodb-community@7.0`).
- By default, the backend connects to `mongodb://localhost:27017/team_task_manager` with no internet required.

### 2. Backend Configuration
The backend uses **environment variables** for production overrides (optional for local development):
- `MONGODB_URI`: Defaults to `mongodb://localhost:27017/team_task_manager`. Override for cloud/production MongoDB.
- `JWT_SECRET`: A long random string (min 32 bytes / 256-bit).
- `JWT_EXPIRATION`: Access token TTL in ms (default `3600000` / 1 hour).
- `JWT_REFRESH_EXPIRATION`: Refresh token TTL in ms (default `604800000` / 7 days).
- `ADMIN_INVITE_CODE`: Optional secret code allowing invited admins on signup.
- `MAX_FAILED_LOGIN_ATTEMPTS` / `ACCOUNT_LOCK_MINUTES`: Brute-force lockout thresholds (defaults: `5` attempts, `15` minutes).
- `RATE_LIMIT_ENABLED` / `RATE_LIMIT_MAX_REQUESTS` / `RATE_LIMIT_WINDOW_SECONDS`: Auth endpoint IP rate limiting (defaults: `true`, `20` req / `60s`).
- `CORS_ORIGINS`: `http://localhost:5173,http://localhost:3000` (comma-separated).

Or edit `backend/src/main/resources/application.properties` directly for local testing.

### 3. Run the App
**Start Backend:**
```bash
cd backend
mvn spring-boot:run
```
**Run Backend Tests:**
```bash
cd backend
mvn test
```
**Start Frontend:**
```bash
cd frontend
npm ci
npm run dev
```

---

## 🚂 Railway Deployment (Production)

This project is **pre-configured** for [Railway.app](https://railway.app).

### Steps to Deploy:
1. **Push to GitHub**: Push this repository to GitHub.
2. **Create Services**:
   - **Backend**: Add a new service from your GitHub repo. Set Root Directory to `backend/`.
   - **Frontend**: Add another service from the same repo. Set Root Directory to `frontend/`.
3. **Configure Variables** (Railway Tab):
   - **Backend Variables**:
     - `MONGODB_URI`: `<your-mongodb-connection-string>`
     - `JWT_SECRET`: `<your-256-bit-random-secret>`
     - `CORS_ORIGINS`: `https://your-frontend-domain.up.railway.app,http://localhost:5173`
   - **Frontend Variables**:
     - `VITE_API_URL`: `https://your-backend-domain.up.railway.app/api`

*Note: After setting `VITE_API_URL`, you must **Redeploy** the frontend for the changes to take effect.*

---

## 🔐 Security & Authentication

- **Privilege Escalation Prevention**: Only the first registered user (`userCount == 0`) or a signup with a valid `ADMIN_INVITE_CODE` receives `ADMIN`; all other public signups are assigned `MEMBER`.
- **Strong Password Policy**: Passwords must be 8–100 characters and include at least one letter and one number, hashed with BCrypt.
- **Refresh Token Rotation & Revocation**: Refresh tokens are stored as SHA-256 hashes in MongoDB with TTL expiry, rotated on every `/api/auth/refresh`, and support reuse detection.
- **Instant Session Invalidation**: `tokenVersion` on `User` is embedded in access JWTs and checked on every request; changing password, revoking all sessions, changing roles, or deactivating an account immediately invalidates existing tokens.
- **Brute-Force & Rate Limiting**: Accounts lock after 5 consecutive failed logins (`423 Locked`), and `/api/auth/login`, `/api/auth/signup`, and `/api/auth/refresh` enforce per-IP sliding-window rate limits (`429 Too Many Requests`).
- **Object-Level Authorization**: Project, task, subtask, comment, and activity endpoints enforce project membership/ownership checks and validate task assignees against project members.

---

## 🌐 REST API Summary

| Category | Endpoint | Method | Access |
|---|---|---|---|
| **Auth** | `/api/auth/health` | GET | Public |
| **Auth** | `/api/auth/signup` | POST | Public (First user = Admin) |
| **Auth** | `/api/auth/login` | POST | Public |
| **Auth** | `/api/auth/refresh` | POST | Public (Valid Refresh Token) |
| **Auth** | `/api/auth/logout` | POST | Authenticated |
| **Auth** | `/api/auth/logout-all` | POST | Authenticated |
| **Auth** | `/api/auth/change-password` | POST | Authenticated |
| **Users** | `/api/users/me` | GET / PUT | Authenticated |
| **Users** | `/api/users/search?q=` | GET | Authenticated |
| **Users** | `/api/users` | GET | **Admin Only** |
| **Users** | `/api/users/:id/role` | PATCH | **Admin Only** |
| **Users** | `/api/users/:id/status` | PATCH | **Admin Only** |
| **Projects** | `/api/projects` | GET / POST | Member / Admin |
| **Projects** | `/api/projects/:id` | GET / PUT / DELETE | Member / Owner / Admin |
| **Projects** | `/api/projects/:id/members` | POST | Owner / Admin |
| **Projects** | `/api/projects/:id/members/:memberId` | DELETE | Owner / Admin |
| **Projects** | `/api/projects/:id/activities` | GET | Project Member / Admin |
| **Tasks** | `/api/tasks` | GET / POST | Filtered Search & Create |
| **Tasks** | `/api/tasks/project/:projectId` | GET | Project Member / Admin |
| **Tasks** | `/api/tasks/my` | GET | Assigned User |
| **Tasks** | `/api/tasks/:id` | GET / PUT / DELETE | Project Member / Owner / Admin |
| **Subtasks** | `/api/tasks/:id/subtasks` | POST / PATCH / DELETE | Project Member / Admin |
| **Comments** | `/api/tasks/:id/comments` | GET / POST / PUT / DELETE | Project Member / Author / Admin |
| **Dashboard** | `/api/dashboard` | GET | Authenticated |
| **Activity** | `/api/activities/my` | GET | Authenticated |

---

## 👑 Role-Based Access Control (RBAC)

- **Admin**: View all projects/tasks, manage any project or task, view team directory, change user roles, and activate/deactivate accounts.
- **Member**: Create projects, manage tasks/subtasks/comments in their projects, and invite/remove members on projects they own.

---

## 🎨 UI & Frontend Features

- **Solaris Light Workspace**: Clean light theme with Blue-to-Orange accents, accessible modals, and `focus-visible` states.
- **Interactive Kanban Board**: Drag-and-drop tasks across `To Do`, `In Progress`, `In Review`, and `Done`, with subtask checklists, comment threads, and a project activity panel.
- **Dynamic Dashboard**: Velocity progress bars, task status breakdown, clickable priority stream, and recent activity feed.
- **Account & Security Modal**: Update profile name/avatar color, change password, or revoke all active sessions from the sidebar user card.
- **Responsive Mobile Drawer**: Adaptive topbar menu button and slide-in navigation drawer for tablet and mobile viewports.
