# Team Task Manager — Frontend

React + Vite client application for Team Task Manager (TTM), built with the **Solaris Light** design system, JWT + refresh-token authentication, and an interactive Kanban workspace.

## Structure

```text
frontend/src/
├── api/api.js                 # Axios client with Bearer JWT + transparent refresh-token retry
├── context/AuthContext.jsx    # Auth state, login/logout, profile updates
├── components/
│   ├── AppLayout.jsx          # Sticky topbar, mobile menu trigger, main page shell
│   ├── Sidebar.jsx            # Right-side navigation + responsive mobile slide-in drawer
│   └── ProfileModal.jsx       # Account & Security modal (profile, avatar color, password, revoke sessions)
├── pages/
│   ├── LoginPage.jsx          # Sign in with password visibility toggle
│   ├── SignupPage.jsx         # Sign up with live password-rule checks & optional admin invite code
│   ├── DashboardPage.jsx      # Workspace stats, velocity insights, task breakdown & activity feed
│   ├── ProjectsPage.jsx       # Responsive project grid, search, status filters, member invite/delete
│   ├── ProjectDetailPage.jsx  # Drag-and-drop Kanban board, subtasks, comments & project activity
│   ├── TasksPage.jsx          # Assigned tasks table with status/priority/overdue filters
│   └── TeamPage.jsx           # Admin team directory with role & account enable/disable controls
└── index.css                  # Solaris Light theme, modal/table/Kanban styles & responsive breakpoints
```

## Key UI & Auth Updates

- **Authentication & Session Handling**:
  - `api.js` stores both access and refresh tokens, transparently calls `POST /api/auth/refresh` on `401` responses, and revokes the refresh token on logout.
  - `SignupPage.jsx` enforces 8+ character passwords with at least one letter and one number (with live requirement indicators) and provides an optional collapsible **Admin Invite Code** field.
  - `LoginPage.jsx` and `SignupPage.jsx` include accessible password show/hide toggles.
- **Account & Security Modal (`ProfileModal.jsx`)**:
  - Accessible from the sidebar user card to update display name and avatar color (`PUT /api/users/me`), change password (`POST /api/auth/change-password`), or revoke all active sessions across devices (`POST /api/auth/logout-all`).
- **Interactive Kanban & Task Details (`ProjectDetailPage.jsx`)**:
  - HTML5 drag-and-drop across `To Do`, `In Progress`, `In Review`, and `Done` columns with drop-zone highlighting.
  - Task detail modal with subtask checklists (add, toggle, delete), comment threads (post, delete), and a toggleable project activity feed.
- **Dashboard, Projects, Tasks & Team**:
  - `DashboardPage.jsx`: Shows completed/total tasks, clickable velocity insights and priority stream cards, status breakdown, and recent workspace activity.
  - `ProjectsPage.jsx`: Responsive card grid with search, status filter pills, and owner/admin controls.
  - `TasksPage.jsx`: Filter by status, priority, search query, or overdue-only, with quick links to each task's project board.
  - `TeamPage.jsx`: Admin controls to update user roles and enable/disable accounts (`PATCH /api/users/:id/status`).
- **Responsive Design & Accessibility (`index.css`)**:
  - Full modal overlay/dialog styles, responsive grids, horizontally scrollable tables, `focus-visible` rings, `prefers-reduced-motion` support, and a mobile slide-in navigation drawer for `<= 1024px` viewports.

## Scripts & Configuration

```bash
cd frontend
npm ci          # Install dependencies
npm run dev     # Start Vite dev server (proxies /api -> http://localhost:8080)
npm run build   # Build production bundle to dist/
npm run lint    # Run ESLint
```

Set `VITE_API_URL` (e.g. `https://your-backend-domain.up.railway.app/api`) when deploying the frontend separately from the backend.
