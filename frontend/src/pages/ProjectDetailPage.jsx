import { useEffect, useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import AppLayout from '../components/AppLayout';
import { projectApi, taskApi } from '../api/api';
import { useAuth } from '../context/AuthContext';
import toast from 'react-hot-toast';
import { format } from 'date-fns';
import {
  Plus,
  X,
  MessageSquare,
  CheckSquare,
  Trash2,
  Edit3,
  Activity,
  ArrowLeft,
  Calendar,
} from 'lucide-react';

const COLUMNS = [
  { key: 'TODO',        label: 'To Do',       color: '#64748b' },
  { key: 'IN_PROGRESS', label: 'In Progress', color: '#2563eb' },
  { key: 'IN_REVIEW',   label: 'In Review',   color: '#d97706' },
  { key: 'DONE',        label: 'Done',        color: '#059669' },
];

const PRIORITY_COLORS = {
  LOW: '#10b981', MEDIUM: '#f59e0b', HIGH: '#f97316', URGENT: '#ef4444',
};

function CreateTaskModal({ project, onClose, onCreated }) {
  const [form, setForm] = useState({
    title: '', description: '', projectId: project.id,
    assigneeId: '', priority: 'MEDIUM', dueDate: '',
  });
  const [loading, setLoading] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    try {
      const payload = { ...form };
      if (!payload.assigneeId) delete payload.assigneeId;
      if (!payload.dueDate) delete payload.dueDate;
      const res = await taskApi.create(payload);
      onCreated(res.data);
      toast.success('Task created!');
      onClose();
    } catch (err) {
      toast.error(err.response?.data?.error || 'Failed to create task');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="modal-overlay" onClick={onClose} role="dialog" aria-modal="true" aria-label="New Task">
      <div className="modal" onClick={(e) => e.stopPropagation()} style={{ maxWidth: '560px' }}>
        <div className="modal-header">
          <h2 className="modal-title">New Task</h2>
          <button className="modal-close" onClick={onClose} aria-label="Close"><X size={16} /></button>
        </div>
        <form onSubmit={handleSubmit}>
          <div className="form-group">
            <label className="form-label">Title *</label>
            <input
              className="form-input"
              placeholder="What needs to be done?"
              value={form.title}
              onChange={(e) => setForm({ ...form, title: e.target.value })}
              minLength={2}
              maxLength={200}
              required
            />
          </div>
          <div className="form-group">
            <label className="form-label">Description</label>
            <textarea
              className="form-textarea"
              placeholder="Add details..."
              value={form.description}
              onChange={(e) => setForm({ ...form, description: e.target.value })}
              maxLength={1000}
            />
          </div>
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '1rem' }}>
            <div className="form-group">
              <label className="form-label">Assign To</label>
              <select
                className="form-select"
                value={form.assigneeId}
                onChange={(e) => setForm({ ...form, assigneeId: e.target.value })}
              >
                <option value="">Unassigned</option>
                {project.members?.map((m) => (
                  <option key={m.id} value={m.id}>{m.name}</option>
                ))}
              </select>
            </div>
            <div className="form-group">
              <label className="form-label">Priority</label>
              <select
                className="form-select"
                value={form.priority}
                onChange={(e) => setForm({ ...form, priority: e.target.value })}
              >
                <option value="LOW">Low</option>
                <option value="MEDIUM">Medium</option>
                <option value="HIGH">High</option>
                <option value="URGENT">Urgent</option>
              </select>
            </div>
          </div>
          <div className="form-group">
            <label className="form-label">Due Date</label>
            <input
              type="date"
              className="form-input"
              value={form.dueDate}
              onChange={(e) => setForm({ ...form, dueDate: e.target.value })}
            />
          </div>
          <div style={{ display: 'flex', gap: '0.75rem', justifyContent: 'flex-end' }}>
            <button type="button" className="btn btn-ghost" onClick={onClose}>Cancel</button>
            <button type="submit" className="btn btn-primary" disabled={loading}>
              {loading ? 'Creating...' : 'Create Task'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}

function TaskDetailModal({ task, project, onClose, onUpdated, onDeleted }) {
  const { isAdmin, user } = useAuth();
  const [editing, setEditing] = useState(false);
  const [form, setForm] = useState({
    title: task.title,
    description: task.description || '',
    assigneeId: task.assigneeId || '',
    priority: task.priority,
    status: task.status,
    dueDate: task.dueDate || '',
  });
  const [loading, setLoading] = useState(false);
  const [subtaskTitle, setSubtaskTitle] = useState('');
  const [comments, setComments] = useState([]);
  const [commentText, setCommentText] = useState('');
  const [loadingComments, setLoadingComments] = useState(true);

  const canEdit = isAdmin || task.createdById === user?.id || task.assigneeId === user?.id || project.ownerId === user?.id;
  const canDelete = isAdmin || task.createdById === user?.id || project.ownerId === user?.id;

  useEffect(() => {
    taskApi.getComments(task.id)
      .then((res) => setComments(res.data))
      .catch(() => {})
      .finally(() => setLoadingComments(false));
  }, [task.id]);

  const handleUpdate = async () => {
    setLoading(true);
    try {
      const payload = { ...form };
      if (!payload.dueDate) delete payload.dueDate;
      const res = await taskApi.update(task.id, payload);
      onUpdated(res.data);
      toast.success('Task updated!');
      setEditing(false);
    } catch (err) {
      toast.error(err.response?.data?.error || 'Update failed');
    } finally {
      setLoading(false);
    }
  };

  const handleDelete = async () => {
    if (!confirm('Delete this task?')) return;
    try {
      await taskApi.delete(task.id);
      onDeleted(task.id);
      toast.success('Task deleted');
      onClose();
    } catch (err) {
      toast.error(err.response?.data?.error || 'Cannot delete task');
    }
  };

  const handleAddSubtask = async (e) => {
    e.preventDefault();
    if (!subtaskTitle.trim()) return;
    try {
      const res = await taskApi.addSubtask(task.id, { title: subtaskTitle.trim() });
      onUpdated(res.data);
      setSubtaskTitle('');
    } catch (err) {
      toast.error(err.response?.data?.error || 'Failed to add subtask');
    }
  };

  const handleToggleSubtask = async (sub) => {
    try {
      const res = await taskApi.updateSubtask(task.id, sub.id, { completed: !sub.completed });
      onUpdated(res.data);
    } catch {
      toast.error('Failed to update subtask');
    }
  };

  const handleDeleteSubtask = async (subId) => {
    try {
      const res = await taskApi.deleteSubtask(task.id, subId);
      onUpdated(res.data);
    } catch {
      toast.error('Failed to remove subtask');
    }
  };

  const handleAddComment = async (e) => {
    e.preventDefault();
    if (!commentText.trim()) return;
    try {
      const res = await taskApi.addComment(task.id, { content: commentText.trim() });
      setComments((prev) => [...prev, res.data]);
      setCommentText('');
      onUpdated({ ...task, commentCount: (task.commentCount || 0) + 1 });
    } catch (err) {
      toast.error(err.response?.data?.error || 'Failed to post comment');
    }
  };

  const handleDeleteComment = async (commentId) => {
    try {
      await taskApi.deleteComment(task.id, commentId);
      setComments((prev) => prev.filter((c) => c.id !== commentId));
      onUpdated({ ...task, commentCount: Math.max(0, (task.commentCount || 1) - 1) });
    } catch {
      toast.error('Cannot delete comment');
    }
  };

  return (
    <div className="modal-overlay" onClick={onClose} role="dialog" aria-modal="true" aria-label="Task Details">
      <div className="modal" onClick={(e) => e.stopPropagation()} style={{ maxWidth: '640px' }}>
        <div className="modal-header">
          <div style={{ flex: 1, minWidth: 0 }}>
            {editing ? (
              <input
                className="form-input"
                value={form.title}
                onChange={(e) => setForm({ ...form, title: e.target.value })}
              />
            ) : (
              <h2 className="modal-title">{task.title}</h2>
            )}
          </div>
          <button className="modal-close" onClick={onClose} aria-label="Close"><X size={16} /></button>
        </div>

        <div style={{ display: 'flex', flexDirection: 'column', gap: '1.15rem' }}>
          {/* Badges */}
          <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap', alignItems: 'center' }}>
            {editing ? (
              <>
                <select
                  className="form-select"
                  style={{ width: 'auto' }}
                  value={form.status}
                  onChange={(e) => setForm({ ...form, status: e.target.value })}
                >
                  <option value="TODO">To Do</option>
                  <option value="IN_PROGRESS">In Progress</option>
                  <option value="IN_REVIEW">In Review</option>
                  <option value="DONE">Done</option>
                </select>
                <select
                  className="form-select"
                  style={{ width: 'auto' }}
                  value={form.priority}
                  onChange={(e) => setForm({ ...form, priority: e.target.value })}
                >
                  <option value="LOW">Low</option>
                  <option value="MEDIUM">Medium</option>
                  <option value="HIGH">High</option>
                  <option value="URGENT">Urgent</option>
                </select>
              </>
            ) : (
              <>
                <span className={`badge badge-${task.status.toLowerCase().replace('_', '')}`}>
                  {task.status.replace('_', ' ')}
                </span>
                <span
                  className="badge"
                  style={{
                    color: PRIORITY_COLORS[task.priority],
                    background: `${PRIORITY_COLORS[task.priority]}1f`,
                  }}
                >
                  {task.priority}
                </span>
                {task.overdue && (
                  <span className="badge" style={{ background: '#fee2e2', color: '#dc2626' }}>
                    Overdue
                  </span>
                )}
              </>
            )}
          </div>

          {/* Description */}
          <div>
            <div className="form-label mb-1">Description</div>
            {editing ? (
              <textarea
                className="form-textarea"
                value={form.description}
                onChange={(e) => setForm({ ...form, description: e.target.value })}
              />
            ) : (
              <p style={{ fontSize: '0.88rem', color: task.description ? 'var(--text-secondary)' : 'var(--text-muted)' }}>
                {task.description || 'No description provided'}
              </p>
            )}
          </div>

          {/* Assignee & Due Date */}
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '1rem' }}>
            <div>
              <div className="form-label mb-1">Assignee</div>
              {editing ? (
                <select
                  className="form-select"
                  value={form.assigneeId}
                  onChange={(e) => setForm({ ...form, assigneeId: e.target.value })}
                >
                  <option value="">Unassigned</option>
                  {project.members?.map((m) => (
                    <option key={m.id} value={m.id}>{m.name}</option>
                  ))}
                </select>
              ) : (
                <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
                  {task.assigneeName ? (
                    <>
                      <div className="avatar avatar-sm" style={{ background: task.assigneeAvatarColor || '#2563eb' }}>
                        {task.assigneeName[0]}
                      </div>
                      <span style={{ fontSize: '0.85rem', fontWeight: 600 }}>{task.assigneeName}</span>
                    </>
                  ) : (
                    <span style={{ fontSize: '0.85rem', color: 'var(--text-muted)' }}>Unassigned</span>
                  )}
                </div>
              )}
            </div>
            <div>
              <div className="form-label mb-1">Due Date</div>
              {editing ? (
                <input
                  type="date"
                  className="form-input"
                  value={form.dueDate}
                  onChange={(e) => setForm({ ...form, dueDate: e.target.value })}
                />
              ) : (
                <span style={{ fontSize: '0.85rem', color: task.overdue ? 'var(--red)' : 'var(--text-secondary)' }}>
                  {task.dueDate ? format(new Date(task.dueDate), 'MMM d, yyyy') : 'No due date'}
                </span>
              )}
            </div>
          </div>

          {/* Subtasks Checklist */}
          <div style={{ paddingTop: '0.75rem', borderTop: '1px solid var(--border)' }}>
            <div className="flex-between mb-1">
              <span className="form-label" style={{ display: 'flex', alignItems: 'center', gap: '0.4rem' }}>
                <CheckSquare size={15} /> Subtasks ({task.completedSubtasks ?? 0}/{task.totalSubtasks ?? 0})
              </span>
            </div>
            <div className="subtask-list mb-2">
              {task.subtasks?.map((sub) => (
                <div key={sub.id} className={`subtask-item ${sub.completed ? 'completed' : ''}`}>
                  <label>
                    <input
                      type="checkbox"
                      checked={sub.completed}
                      onChange={() => handleToggleSubtask(sub)}
                    />
                    <span className="truncate">{sub.title}</span>
                  </label>
                  <button
                    type="button"
                    onClick={() => handleDeleteSubtask(sub.id)}
                    style={{ background: 'none', border: 'none', color: 'var(--text-muted)', cursor: 'pointer' }}
                    aria-label="Delete subtask"
                  >
                    <X size={14} />
                  </button>
                </div>
              ))}
            </div>
            <form onSubmit={handleAddSubtask} style={{ display: 'flex', gap: '0.5rem' }}>
              <input
                className="form-input"
                placeholder="Add a checklist item..."
                value={subtaskTitle}
                onChange={(e) => setSubtaskTitle(e.target.value)}
                style={{ padding: '0.5rem 0.75rem', fontSize: '0.85rem' }}
              />
              <button type="submit" className="btn btn-ghost btn-sm">Add</button>
            </form>
          </div>

          {/* Comments */}
          <div style={{ paddingTop: '0.75rem', borderTop: '1px solid var(--border)' }}>
            <div className="form-label mb-1" style={{ display: 'flex', alignItems: 'center', gap: '0.4rem' }}>
              <MessageSquare size={15} /> Comments ({comments.length})
            </div>
            {loadingComments ? (
              <p className="text-xs text-muted">Loading comments...</p>
            ) : (
              <div className="comment-list mb-2">
                {comments.length === 0 ? (
                  <p className="text-xs text-muted">No comments yet. Start the discussion.</p>
                ) : (
                  comments.map((c) => (
                    <div key={c.id} className="comment-item">
                      <div className="flex-between mb-1">
                        <div style={{ display: 'flex', alignItems: 'center', gap: '0.45rem' }}>
                          <div className="avatar avatar-sm" style={{ width: 22, height: 22, fontSize: '0.65rem', background: c.authorAvatarColor || '#2563eb' }}>
                            {c.authorName?.[0] || '?'}
                          </div>
                          <span style={{ fontSize: '0.8rem', fontWeight: 700 }}>{c.authorName || 'User'}</span>
                          <span className="text-xs text-muted">
                            {c.createdAt ? format(new Date(c.createdAt), 'MMM d, HH:mm') : ''}
                          </span>
                        </div>
                        {(isAdmin || c.authorId === user?.id || project.ownerId === user?.id) && (
                          <button
                            type="button"
                            onClick={() => handleDeleteComment(c.id)}
                            style={{ background: 'none', border: 'none', color: 'var(--text-muted)', cursor: 'pointer' }}
                            aria-label="Delete comment"
                          >
                            <Trash2 size={13} />
                          </button>
                        )}
                      </div>
                      <p style={{ fontSize: '0.84rem', color: 'var(--text-primary)' }}>{c.content}</p>
                    </div>
                  ))
                )}
              </div>
            )}
            <form onSubmit={handleAddComment} style={{ display: 'flex', gap: '0.5rem' }}>
              <input
                className="form-input"
                placeholder="Write a comment..."
                value={commentText}
                onChange={(e) => setCommentText(e.target.value)}
                style={{ padding: '0.5rem 0.75rem', fontSize: '0.85rem' }}
              />
              <button type="submit" className="btn btn-primary btn-sm">Post</button>
            </form>
          </div>

          <div className="text-xs text-muted">
            Created by {task.createdByName || 'Member'} · {task.createdAt ? format(new Date(task.createdAt), 'MMM d, yyyy') : ''}
          </div>

          {/* Actions */}
          {(canEdit || canDelete) && (
            <div style={{ display: 'flex', gap: '0.75rem', justifyContent: 'space-between', paddingTop: '0.75rem', borderTop: '1px solid var(--border)' }}>
              {canDelete ? (
                <button className="btn btn-danger btn-sm" onClick={handleDelete}>
                  <Trash2 size={14} /> Delete
                </button>
              ) : <div />}
              {canEdit && (
                <div style={{ display: 'flex', gap: '0.6rem' }}>
                  {editing ? (
                    <>
                      <button className="btn btn-ghost btn-sm" onClick={() => setEditing(false)}>Cancel</button>
                      <button className="btn btn-primary btn-sm" onClick={handleUpdate} disabled={loading}>
                        {loading ? 'Saving...' : 'Save Changes'}
                      </button>
                    </>
                  ) : (
                    <button className="btn btn-ghost btn-sm" onClick={() => setEditing(true)}>
                      <Edit3 size={14} /> Edit Task
                    </button>
                  )}
                </div>
              )}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}

export default function ProjectDetailPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const [project, setProject] = useState(null);
  const [tasks, setTasks] = useState([]);
  const [activities, setActivities] = useState([]);
  const [showActivities, setShowActivities] = useState(false);
  const [loading, setLoading] = useState(true);
  const [showCreate, setShowCreate] = useState(false);
  const [selectedTask, setSelectedTask] = useState(null);
  const [draggedTaskId, setDraggedTaskId] = useState(null);
  const [dragOverCol, setDragOverCol] = useState(null);

  useEffect(() => {
    Promise.all([projectApi.getOne(id), taskApi.getByProject(id)])
      .then(([p, t]) => {
        setProject(p.data);
        setTasks(t.data);
      })
      .catch(() => navigate('/projects'))
      .finally(() => setLoading(false));
  }, [id, navigate]);

  const toggleActivities = () => {
    const next = !showActivities;
    setShowActivities(next);
    if (next && activities.length === 0) {
      projectApi.getActivities(id, 20)
        .then((res) => setActivities(res.data))
        .catch(() => {});
    }
  };

  const handleDropStatus = async (newStatus) => {
    setDragOverCol(null);
    if (!draggedTaskId) return;
    const task = tasks.find((t) => t.id === draggedTaskId);
    setDraggedTaskId(null);
    if (!task || task.status === newStatus) return;

    const prevTasks = tasks;
    setTasks((curr) => curr.map((t) => (t.id === task.id ? { ...t, status: newStatus } : t)));
    try {
      const res = await taskApi.update(task.id, { status: newStatus });
      setTasks((curr) => curr.map((t) => (t.id === task.id ? res.data : t)));
      toast.success(`Moved to ${newStatus.replace('_', ' ')}`);
    } catch (err) {
      setTasks(prevTasks);
      toast.error(err.response?.data?.error || 'Could not move task');
    }
  };

  if (loading) {
    return (
      <AppLayout title="Project">
        <div className="loading-container"><div className="spinner" /></div>
      </AppLayout>
    );
  }
  if (!project) return null;

  const tasksByStatus = COLUMNS.reduce((acc, col) => {
    acc[col.key] = tasks.filter((t) => t.status === col.key);
    return acc;
  }, {});

  return (
    <AppLayout title={project.name}>
      <div className="page-header">
        <div>
          <button
            onClick={() => navigate('/projects')}
            style={{
              background: 'none', border: 'none', color: 'var(--text-muted)',
              cursor: 'pointer', fontSize: '0.85rem', marginBottom: '0.45rem',
              display: 'inline-flex', alignItems: 'center', gap: '0.35rem', fontWeight: 600,
            }}
          >
            <ArrowLeft size={14} /> Back to Projects
          </button>
          <h1 className="page-title">{project.name}</h1>
          {project.description && <p className="page-subtitle">{project.description}</p>}
        </div>
        <div style={{ display: 'flex', gap: '0.75rem', alignItems: 'center', flexWrap: 'wrap' }}>
          <div style={{ display: 'flex' }}>
            {project.members?.slice(0, 5).map((m, idx) => (
              <div
                key={m.id}
                className="avatar avatar-sm"
                style={{
                  background: m.avatarColor || '#2563eb',
                  border: '2px solid #fff',
                  marginLeft: idx === 0 ? 0 : '-6px',
                }}
                title={m.name}
              >
                {m.name?.[0]}
              </div>
            ))}
          </div>
          <button className="btn btn-ghost" onClick={toggleActivities}>
            <Activity size={16} /> Activity
          </button>
          <button className="btn btn-primary" onClick={() => setShowCreate(true)}>
            <Plus size={16} /> Add Task
          </button>
        </div>
      </div>

      {showActivities && (
        <div className="card card-static mb-3">
          <div className="flex-between mb-2">
            <h3 style={{ fontSize: '0.95rem', fontWeight: 700 }}>Project Activity</h3>
            <button className="btn btn-ghost btn-sm" onClick={() => setShowActivities(false)}>Close</button>
          </div>
          {activities.length === 0 ? (
            <p className="text-xs text-muted">No recorded activity yet.</p>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: '0.5rem', maxHeight: '220px', overflowY: 'auto' }}>
              {activities.map((a) => (
                <div key={a.id} className="flex-between" style={{ fontSize: '0.82rem', padding: '0.4rem 0.6rem', background: 'var(--bg-primary)', borderRadius: '6px' }}>
                  <span><strong>{a.actorName || 'User'}</strong> {a.summary}</span>
                  <span className="text-xs text-muted">{a.createdAt ? format(new Date(a.createdAt), 'MMM d, HH:mm') : ''}</span>
                </div>
              ))}
            </div>
          )}
        </div>
      )}

      {/* Kanban Board */}
      <div className="kanban-board">
        {COLUMNS.map((col) => (
          <div
            key={col.key}
            className={`kanban-col ${dragOverCol === col.key ? 'drag-over' : ''}`}
            onDragOver={(e) => {
              e.preventDefault();
              setDragOverCol(col.key);
            }}
            onDragLeave={() => setDragOverCol(null)}
            onDrop={() => handleDropStatus(col.key)}
          >
            <div className="kanban-col-header">
              <span className="kanban-col-title" style={{ color: col.color }}>{col.label}</span>
              <span className="kanban-col-count">{tasksByStatus[col.key].length}</span>
            </div>

            {tasksByStatus[col.key].map((task) => (
              <div
                key={task.id}
                draggable
                onDragStart={() => setDraggedTaskId(task.id)}
                onDragEnd={() => { setDraggedTaskId(null); setDragOverCol(null); }}
                className={`task-card ${task.overdue ? 'task-overdue' : ''}`}
                onClick={() => setSelectedTask(task)}
              >
                <div className="task-card-title">{task.title}</div>
                {task.description && (
                  <p style={{ fontSize: '0.78rem', color: 'var(--text-muted)', marginBottom: '0.45rem' }} className="truncate">
                    {task.description}
                  </p>
                )}
                <div className="task-card-meta">
                  <div style={{ display: 'flex', alignItems: 'center', gap: '0.45rem' }}>
                    {task.assigneeName ? (
                      <div
                        className="avatar avatar-sm"
                        style={{ width: 24, height: 24, fontSize: '0.68rem', background: task.assigneeAvatarColor || '#2563eb' }}
                        title={task.assigneeName}
                      >
                        {task.assigneeName[0]}
                      </div>
                    ) : (
                      <span className="text-xs text-muted">Unassigned</span>
                    )}
                    {task.totalSubtasks > 0 && (
                      <span className="text-xs text-muted" style={{ display: 'inline-flex', alignItems: 'center', gap: '0.2rem' }}>
                        <CheckSquare size={12} /> {task.completedSubtasks}/{task.totalSubtasks}
                      </span>
                    )}
                    {task.commentCount > 0 && (
                      <span className="text-xs text-muted" style={{ display: 'inline-flex', alignItems: 'center', gap: '0.2rem' }}>
                        <MessageSquare size={12} /> {task.commentCount}
                      </span>
                    )}
                  </div>
                  <div style={{ display: 'flex', gap: '0.4rem', alignItems: 'center' }}>
                    {task.dueDate && (
                      <span style={{
                        fontSize: '0.72rem',
                        color: task.overdue ? 'var(--red)' : 'var(--text-muted)',
                        display: 'inline-flex',
                        alignItems: 'center',
                        gap: '0.2rem',
                      }}>
                        <Calendar size={11} /> {format(new Date(task.dueDate), 'MMM d')}
                      </span>
                    )}
                    <span
                      style={{
                        width: '8px', height: '8px', borderRadius: '50%',
                        background: PRIORITY_COLORS[task.priority], flexShrink: 0,
                      }}
                      title={task.priority}
                    />
                  </div>
                </div>
              </div>
            ))}

            {tasksByStatus[col.key].length === 0 && (
              <div style={{ padding: '1.25rem', textAlign: 'center', color: 'var(--text-muted)', fontSize: '0.8rem' }}>
                Drop tasks here
              </div>
            )}
          </div>
        ))}
      </div>

      {showCreate && (
        <CreateTaskModal
          project={project}
          onClose={() => setShowCreate(false)}
          onCreated={(task) => setTasks((prev) => [task, ...prev])}
        />
      )}
      {selectedTask && (
        <TaskDetailModal
          task={selectedTask}
          project={project}
          onClose={() => setSelectedTask(null)}
          onUpdated={(updated) => {
            setTasks((prev) => prev.map((t) => (t.id === updated.id ? updated : t)));
            setSelectedTask(updated);
          }}
          onDeleted={(deletedId) => setTasks((prev) => prev.filter((t) => t.id !== deletedId))}
        />
      )}
    </AppLayout>
  );
}
