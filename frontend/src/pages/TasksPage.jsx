import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import AppLayout from '../components/AppLayout';
import { taskApi } from '../api/api';
import { format } from 'date-fns';
import toast from 'react-hot-toast';
import { CheckSquare, Search, AlertTriangle, ExternalLink } from 'lucide-react';

const STATUS_OPTIONS = ['ALL', 'TODO', 'IN_PROGRESS', 'IN_REVIEW', 'DONE'];
const PRIORITY_OPTIONS = ['ALL', 'LOW', 'MEDIUM', 'HIGH', 'URGENT'];

const PRIORITY_COLORS = {
  LOW: 'badge-low', MEDIUM: 'badge-medium', HIGH: 'badge-high', URGENT: 'badge-urgent',
};
const STATUS_COLORS = {
  TODO: 'badge-todo', IN_PROGRESS: 'badge-inprogress', IN_REVIEW: 'badge-inreview', DONE: 'badge-done',
};

export default function TasksPage() {
  const navigate = useNavigate();
  const [tasks, setTasks] = useState([]);
  const [loading, setLoading] = useState(true);
  const [filter, setFilter] = useState('ALL');
  const [priorityFilter, setPriorityFilter] = useState('ALL');
  const [onlyOverdue, setOnlyOverdue] = useState(false);
  const [search, setSearch] = useState('');

  useEffect(() => {
    taskApi.getMy()
      .then((r) => setTasks(r.data))
      .catch(() => toast.error('Failed to load tasks'))
      .finally(() => setLoading(false));
  }, []);

  const handleStatusChange = async (taskId, newStatus) => {
    try {
      const res = await taskApi.update(taskId, { status: newStatus });
      setTasks((prev) => prev.map((t) => (t.id === taskId ? res.data : t)));
      toast.success('Status updated!');
    } catch {
      toast.error('Failed to update status');
    }
  };

  const filtered = tasks.filter((t) => {
    const matchStatus = filter === 'ALL' || t.status === filter;
    const matchPriority = priorityFilter === 'ALL' || t.priority === priorityFilter;
    const matchOverdue = !onlyOverdue || t.overdue;
    const matchSearch = search === ''
      || t.title.toLowerCase().includes(search.toLowerCase())
      || t.projectName?.toLowerCase().includes(search.toLowerCase());
    return matchStatus && matchPriority && matchOverdue && matchSearch;
  });

  const overdue = filtered.filter((t) => t.overdue);
  const nonOverdue = filtered.filter((t) => !t.overdue);

  return (
    <AppLayout title="My Tasks">
      <div className="page-header">
        <div>
          <h1 className="page-title">My Tasks</h1>
          <p className="page-subtitle">
            {tasks.length} assigned · {tasks.filter((t) => t.overdue).length} overdue
          </p>
        </div>
      </div>

      {/* Filters */}
      <div style={{ display: 'flex', gap: '0.85rem', marginBottom: '1.5rem', flexWrap: 'wrap', alignItems: 'center' }}>
        <div className="input-with-icon" style={{ minWidth: '220px', maxWidth: '280px', flex: 1 }}>
          <Search size={16} className="input-icon-left" />
          <input
            className="form-input"
            style={{ paddingLeft: '2.5rem' }}
            placeholder="Search tasks..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
        </div>
        <div style={{ display: 'flex', gap: '0.4rem', flexWrap: 'wrap' }}>
          {STATUS_OPTIONS.map((s) => (
            <button
              key={s}
              onClick={() => setFilter(s)}
              className={`btn btn-sm ${filter === s ? 'btn-primary' : 'btn-ghost'}`}
            >
              {s === 'ALL' ? 'All' : s.replace('_', ' ')}
            </button>
          ))}
        </div>
        <select
          className="form-select"
          value={priorityFilter}
          onChange={(e) => setPriorityFilter(e.target.value)}
          style={{ width: 'auto', padding: '0.45rem 0.75rem', fontSize: '0.82rem' }}
          aria-label="Filter by priority"
        >
          {PRIORITY_OPTIONS.map((p) => (
            <option key={p} value={p}>{p === 'ALL' ? 'All Priorities' : p}</option>
          ))}
        </select>
        <button
          type="button"
          className={`btn btn-sm ${onlyOverdue ? 'btn-danger' : 'btn-ghost'}`}
          onClick={() => setOnlyOverdue((v) => !v)}
        >
          <AlertTriangle size={14} /> Overdue Only
        </button>
      </div>

      {loading ? (
        <div className="loading-container"><div className="spinner" /></div>
      ) : filtered.length === 0 ? (
        <div className="empty-state">
          <CheckSquare size={52} style={{ color: 'var(--text-muted)', marginBottom: '0.75rem', opacity: 0.45 }} />
          <div className="empty-title">{filter === 'DONE' ? 'No completed tasks' : 'No tasks found'}</div>
          <div className="empty-desc">Tasks assigned to you across projects will appear here</div>
        </div>
      ) : (
        <>
          {overdue.length > 0 && (
            <div style={{ marginBottom: '1.75rem' }}>
              <h3 style={{ fontSize: '0.875rem', fontWeight: 700, color: 'var(--red)', marginBottom: '0.75rem', display: 'flex', alignItems: 'center', gap: '0.45rem' }}>
                <AlertTriangle size={15} /> Overdue ({overdue.length})
              </h3>
              <div className="table-container">
                <table className="table">
                  <TaskTableHead />
                  <TaskTableBody tasks={overdue} onStatusChange={handleStatusChange} onOpenProject={(pid) => navigate(`/projects/${pid}`)} />
                </table>
              </div>
            </div>
          )}

          {nonOverdue.length > 0 && (
            <div className="table-container">
              <table className="table">
                <TaskTableHead />
                <TaskTableBody tasks={nonOverdue} onStatusChange={handleStatusChange} onOpenProject={(pid) => navigate(`/projects/${pid}`)} />
              </table>
            </div>
          )}
        </>
      )}
    </AppLayout>
  );
}

function TaskTableHead() {
  return (
    <thead>
      <tr>
        <th>Task</th>
        <th>Project</th>
        <th>Priority</th>
        <th>Status</th>
        <th>Due Date</th>
        <th>Board</th>
      </tr>
    </thead>
  );
}

function TaskTableBody({ tasks, onStatusChange, onOpenProject }) {
  return (
    <tbody>
      {tasks.map((task) => (
        <tr key={task.id}>
          <td>
            <div style={{ fontWeight: 700, fontSize: '0.9rem', color: 'var(--text-primary)' }}>{task.title}</div>
            {task.description && (
              <div style={{ fontSize: '0.75rem', color: 'var(--text-secondary)', marginTop: '0.15rem', maxWidth: '300px' }} className="truncate">
                {task.description}
              </div>
            )}
          </td>
          <td>
            <span style={{ fontSize: '0.82rem', color: 'var(--text-secondary)', fontWeight: 600 }}>
              {task.projectName || '—'}
            </span>
          </td>
          <td>
            <span className={`badge ${PRIORITY_COLORS[task.priority]}`}>{task.priority}</span>
          </td>
          <td>
            <select
              className="form-select"
              value={task.status}
              onChange={(e) => onStatusChange(task.id, e.target.value)}
              style={{ padding: '0.35rem 0.7rem', fontSize: '0.8rem', width: 'auto', fontWeight: 600 }}
            >
              <option value="TODO">To Do</option>
              <option value="IN_PROGRESS">In Progress</option>
              <option value="IN_REVIEW">In Review</option>
              <option value="DONE">Done</option>
            </select>
          </td>
          <td>
            {task.dueDate ? (
              <span style={{ fontSize: '0.82rem', fontWeight: 600, color: task.overdue ? '#e11d48' : 'var(--text-secondary)' }}>
                {format(new Date(task.dueDate), 'MMM d, yyyy')}
              </span>
            ) : (
              <span className="text-muted">—</span>
            )}
          </td>
          <td>
            <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
              <span className={`badge ${STATUS_COLORS[task.status]}`}>{task.status.replace('_', ' ')}</span>
              {task.projectId && (
                <button
                  type="button"
                  className="btn btn-ghost btn-sm"
                  onClick={() => onOpenProject(task.projectId)}
                  title="Open project board"
                >
                  <ExternalLink size={13} />
                </button>
              )}
            </div>
          </td>
        </tr>
      ))}
    </tbody>
  );
}
