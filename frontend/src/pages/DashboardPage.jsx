import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import AppLayout from '../components/AppLayout';
import { dashboardApi } from '../api/api';
import { format } from 'date-fns';
import {
  FolderKanban,
  CheckSquare,
  Clock,
  AlertCircle,
  Users,
  ChevronRight,
  TrendingUp,
  Activity,
} from 'lucide-react';

const PRIORITY_COLORS = {
  LOW: 'badge-low', MEDIUM: 'badge-medium', HIGH: 'badge-high', URGENT: 'badge-urgent',
};

const STATUS_META = [
  { key: 'TODO', label: 'To Do', color: '#64748b' },
  { key: 'IN_PROGRESS', label: 'In Progress', color: '#2563eb' },
  { key: 'IN_REVIEW', label: 'In Review', color: '#f59e0b' },
  { key: 'DONE', label: 'Done', color: '#10b981' },
];

function StatCard({ icon, label, value, sub, color, bgColor }) {
  return (
    <div className="stat-card" style={{ '--stat-color': color, '--stat-color-bg': bgColor }}>
      <div className="stat-icon" style={{ color }}>{icon}</div>
      <div className="stat-number">{value}</div>
      <div>
        <div className="stat-label">{label}</div>
        {sub && <div className="stat-sub">{sub}</div>}
      </div>
    </div>
  );
}

export default function DashboardPage() {
  const navigate = useNavigate();
  const [stats, setStats] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    dashboardApi.getStats()
      .then((r) => setStats(r.data))
      .catch(console.error)
      .finally(() => setLoading(false));
  }, []);

  if (loading) {
    return (
      <AppLayout title="Dashboard">
        <div className="loading-container"><div className="spinner" /></div>
      </AppLayout>
    );
  }

  const totalTasks = stats?.totalTasks ?? 0;

  return (
    <AppLayout title="Dashboard">
      <div className="page-header">
        <div>
          <h1 className="page-title">Workspace <span className="text-gradient">Overview</span></h1>
          <p className="page-subtitle">Track, manage and optimize your team&apos;s velocity</p>
        </div>
        <button className="btn btn-primary" onClick={() => navigate('/tasks')}>
          <TrendingUp size={17} /> View My Tasks
        </button>
      </div>

      {/* Stat Grid */}
      <div className="stat-grid mb-3">
        <StatCard
          icon={<FolderKanban size={22} />}
          label="Active Projects"
          value={stats?.activeProjects ?? stats?.totalProjects ?? 0}
          sub={`${stats?.totalProjects ?? 0} total projects`}
          color="#2563eb"
          bgColor="#eff6ff"
        />
        <StatCard
          icon={<CheckSquare size={22} />}
          label="Tasks Completed"
          value={stats?.completedTasks ?? 0}
          sub={`of ${totalTasks} assigned tasks`}
          color="#10b981"
          bgColor="#ecfdf5"
        />
        <StatCard
          icon={<Clock size={22} />}
          label="In Progress"
          value={stats?.inProgressTasks ?? 0}
          sub="actively moving"
          color="#8b5cf6"
          bgColor="#f5f3ff"
        />
        <StatCard
          icon={<AlertCircle size={22} />}
          label="Overdue"
          value={stats?.overdueTasks ?? 0}
          sub="needs attention"
          color="#f43f5e"
          bgColor="#fff1f2"
        />
        {stats?.totalMembers !== undefined && stats?.totalMembers !== null && (
          <StatCard
            icon={<Users size={22} />}
            label="Contributors"
            value={stats.totalMembers}
            sub="workspace users"
            color="#f59e0b"
            bgColor="#fffbeb"
          />
        )}
      </div>

      <div className="grid-dashboard mb-3">
        {/* Project Progress */}
        <div className="card card-static">
          <div className="flex-between mb-2">
            <h3 style={{ fontSize: '1.05rem', fontWeight: 800 }}>Velocity Insights</h3>
            <button className="btn btn-ghost btn-sm" onClick={() => navigate('/projects')}>
              All Projects <ChevronRight size={14} />
            </button>
          </div>
          {stats?.projectProgress?.length > 0 ? (
            <div style={{ display: 'flex', flexDirection: 'column', gap: '1.15rem' }}>
              {stats.projectProgress.map((p) => (
                <div
                  key={p.projectId}
                  onClick={() => navigate(`/projects/${p.projectId}`)}
                  style={{ cursor: 'pointer', padding: '0.5rem', borderRadius: '8px' }}
                >
                  <div className="flex-between mb-1">
                    <span style={{ fontSize: '0.9rem', fontWeight: 700 }}>{p.projectName}</span>
                    <span style={{ fontSize: '0.8rem', color: 'var(--text-secondary)', fontWeight: 600 }}>
                      {p.completedTasks}/{p.totalTasks} Tasks ({p.progress}%)
                    </span>
                  </div>
                  <div className="progress-bar">
                    <div className="progress-fill" style={{ width: `${p.progress}%` }} />
                  </div>
                </div>
              ))}
            </div>
          ) : (
            <div className="empty-state">
              <FolderKanban size={40} style={{ opacity: 0.25, marginBottom: '0.5rem' }} />
              <div className="empty-title">No Projects Yet</div>
              <p className="empty-desc">Create your first project to begin tracking progress</p>
            </div>
          )}

          {/* Task Status Distribution */}
          {stats?.tasksByStatus && (
            <div style={{ marginTop: '1.75rem', paddingTop: '1.25rem', borderTop: '1px solid var(--border)' }}>
              <h4 style={{ fontSize: '0.85rem', fontWeight: 700, color: 'var(--text-secondary)', marginBottom: '0.85rem' }}>
                Task Breakdown
              </h4>
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(2, 1fr)', gap: '0.75rem' }}>
                {STATUS_META.map((s) => {
                  const count = stats.tasksByStatus[s.key] ?? 0;
                  return (
                    <div key={s.key} style={{
                      display: 'flex', alignItems: 'center', justifyContent: 'space-between',
                      padding: '0.6rem 0.85rem', borderRadius: '8px', background: 'var(--bg-primary)',
                      border: '1px solid var(--border)',
                    }}>
                      <span style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', fontSize: '0.82rem', fontWeight: 600 }}>
                        <span style={{ width: 8, height: 8, borderRadius: '50%', background: s.color }} />
                        {s.label}
                      </span>
                      <span style={{ fontWeight: 800, fontSize: '0.9rem' }}>{count}</span>
                    </div>
                  );
                })}
              </div>
            </div>
          )}
        </div>

        {/* Recent Tasks */}
        <div className="card card-static">
          <div className="flex-between mb-2">
            <h3 style={{ fontSize: '1.05rem', fontWeight: 800 }}>Priority Stream</h3>
            <button className="btn btn-ghost btn-sm" onClick={() => navigate('/tasks')}>
              Expand <ChevronRight size={14} />
            </button>
          </div>
          {stats?.recentTasks?.length > 0 ? (
            <div style={{ display: 'flex', flexDirection: 'column', gap: '0.75rem' }}>
              {stats.recentTasks.slice(0, 6).map((task) => (
                <div
                  key={task.id}
                  onClick={() => navigate(`/projects/${task.projectId}`)}
                  style={{
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'space-between',
                    gap: '0.75rem',
                    padding: '0.85rem 1rem',
                    background: '#fff',
                    borderRadius: '10px',
                    border: task.overdue ? '1.5px solid #f43f5e' : '1px solid var(--border)',
                    cursor: 'pointer',
                  }}
                >
                  <div style={{ flex: 1, minWidth: 0 }}>
                    <div style={{ fontSize: '0.9rem', fontWeight: 700, color: 'var(--text-primary)' }} className="truncate">
                      {task.title}
                    </div>
                    <div style={{ fontSize: '0.78rem', color: 'var(--text-secondary)', marginTop: '0.15rem' }}>
                      {task.projectName} · {task.dueDate ? format(new Date(task.dueDate), 'MMM d') : 'No due date'}
                      {task.overdue && <span style={{ color: '#e11d48', marginLeft: '0.45rem', fontWeight: 700 }}>OVERDUE</span>}
                    </div>
                  </div>
                  <span className={`badge ${PRIORITY_COLORS[task.priority]}`}>{task.priority}</span>
                </div>
              ))}
            </div>
          ) : (
            <div className="empty-state">
              <CheckSquare size={40} style={{ opacity: 0.25, marginBottom: '0.5rem' }} />
              <div className="empty-title">All Clear</div>
              <p className="empty-desc">No tasks requiring your attention right now</p>
            </div>
          )}
        </div>
      </div>

      {/* Recent Activity Feed */}
      {stats?.recentActivities?.length > 0 && (
        <div className="card card-static">
          <div className="flex-between mb-2">
            <h3 style={{ fontSize: '1.05rem', fontWeight: 800, display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
              <Activity size={18} style={{ color: 'var(--accent)' }} /> Recent Activity
            </h3>
          </div>
          <div style={{ display: 'flex', flexDirection: 'column', gap: '0.65rem' }}>
            {stats.recentActivities.slice(0, 6).map((act) => (
              <div key={act.id} style={{
                display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: '0.75rem',
                padding: '0.65rem 0.85rem', borderRadius: '8px', background: 'var(--bg-primary)',
              }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: '0.65rem', minWidth: 0 }}>
                  <div className="avatar avatar-sm" style={{ background: act.actorAvatarColor || '#2563eb' }}>
                    {act.actorName?.[0] || '?'}
                  </div>
                  <div className="truncate" style={{ fontSize: '0.85rem' }}>
                    <strong>{act.actorName || 'User'}</strong> {act.summary}
                  </div>
                </div>
                <span className="text-xs text-muted" style={{ flexShrink: 0 }}>
                  {act.createdAt ? format(new Date(act.createdAt), 'MMM d, HH:mm') : ''}
                </span>
              </div>
            ))}
          </div>
        </div>
      )}
    </AppLayout>
  );
}
