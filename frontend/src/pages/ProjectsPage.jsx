import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import AppLayout from '../components/AppLayout';
import { projectApi } from '../api/api';
import { useAuth } from '../context/AuthContext';
import toast from 'react-hot-toast';
import { FolderKanban, Plus, UserPlus, Trash2, Search, X } from 'lucide-react';

function CreateProjectModal({ onClose, onCreated }) {
  const [form, setForm] = useState({ name: '', description: '' });
  const [loading, setLoading] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    try {
      const res = await projectApi.create(form);
      onCreated(res.data);
      toast.success('Project created!');
      onClose();
    } catch (err) {
      toast.error(err.response?.data?.error || 'Failed to create project');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="modal-overlay" onClick={onClose} role="dialog" aria-modal="true" aria-label="New Project">
      <div className="modal" onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <h2 className="modal-title">New Project</h2>
          <button className="modal-close" onClick={onClose} aria-label="Close"><X size={16} /></button>
        </div>
        <form onSubmit={handleSubmit}>
          <div className="form-group">
            <label className="form-label">Project Name *</label>
            <input
              className="form-input"
              placeholder="e.g. Website Redesign"
              value={form.name}
              onChange={(e) => setForm({ ...form, name: e.target.value })}
              minLength={2}
              maxLength={100}
              required
            />
          </div>
          <div className="form-group">
            <label className="form-label">Description</label>
            <textarea
              className="form-textarea"
              placeholder="What's this project about?"
              value={form.description}
              onChange={(e) => setForm({ ...form, description: e.target.value })}
              maxLength={500}
            />
          </div>
          <div style={{ display: 'flex', gap: '0.75rem', justifyContent: 'flex-end' }}>
            <button type="button" className="btn btn-ghost" onClick={onClose}>Cancel</button>
            <button type="submit" className="btn btn-primary" disabled={loading}>
              {loading ? 'Creating...' : 'Create Project'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}

function AddMemberModal({ project, onClose, onUpdated }) {
  const [email, setEmail] = useState('');
  const [loading, setLoading] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    try {
      const res = await projectApi.addMember(project.id, { email });
      onUpdated(res.data);
      toast.success('Member added!');
      onClose();
    } catch (err) {
      toast.error(err.response?.data?.error || 'Failed to add member');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="modal-overlay" onClick={onClose} role="dialog" aria-modal="true" aria-label="Add Project Member">
      <div className="modal" onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <h2 className="modal-title">Add Member to &ldquo;{project.name}&rdquo;</h2>
          <button className="modal-close" onClick={onClose} aria-label="Close"><X size={16} /></button>
        </div>
        <form onSubmit={handleSubmit}>
          <div className="form-group">
            <label className="form-label">Member Email</label>
            <input
              className="form-input"
              type="email"
              placeholder="member@example.com"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              required
            />
          </div>
          <div className="flex-between mt-2">
            <div>
              <p className="text-xs text-muted">Current members:</p>
              <div style={{ display: 'flex', gap: '0.35rem', flexWrap: 'wrap', marginTop: '0.4rem' }}>
                {project.members?.map((m) => (
                  <div
                    key={m.id}
                    className="avatar avatar-sm"
                    style={{ background: m.avatarColor || '#2563eb' }}
                    title={m.name}
                  >
                    {m.name?.[0]}
                  </div>
                ))}
              </div>
            </div>
            <div style={{ display: 'flex', gap: '0.75rem' }}>
              <button type="button" className="btn btn-ghost" onClick={onClose}>Cancel</button>
              <button type="submit" className="btn btn-primary" disabled={loading}>
                {loading ? 'Adding...' : 'Add Member'}
              </button>
            </div>
          </div>
        </form>
      </div>
    </div>
  );
}

const STATUS_STYLES = {
  ACTIVE:    { color: '#2563eb', bg: '#eff6ff' },
  ON_HOLD:   { color: '#d97706', bg: '#fef3c7' },
  COMPLETED: { color: '#059669', bg: '#d1fae5' },
  ARCHIVED:  { color: '#64748b', bg: '#f1f5f9' },
};

const STATUS_FILTERS = ['ALL', 'ACTIVE', 'ON_HOLD', 'COMPLETED', 'ARCHIVED'];

export default function ProjectsPage() {
  const navigate = useNavigate();
  const { isAdmin, user } = useAuth();
  const [projects, setProjects] = useState([]);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [showCreate, setShowCreate] = useState(false);
  const [addMemberProject, setAddMemberProject] = useState(null);

  useEffect(() => {
    projectApi.getAll()
      .then((r) => setProjects(r.data))
      .catch(() => toast.error('Failed to load projects'))
      .finally(() => setLoading(false));
  }, []);

  const handleDelete = async (id) => {
    if (!confirm('Delete this project? All tasks and comments inside it will be deleted.')) return;
    try {
      await projectApi.delete(id);
      setProjects((prev) => prev.filter((p) => p.id !== id));
      toast.success('Project deleted');
    } catch (err) {
      toast.error(err.response?.data?.error || 'Cannot delete project');
    }
  };

  const filtered = projects.filter((p) => {
    const matchStatus = statusFilter === 'ALL' || p.status === statusFilter;
    const matchSearch = !search.trim()
      || p.name.toLowerCase().includes(search.toLowerCase())
      || p.description?.toLowerCase().includes(search.toLowerCase());
    return matchStatus && matchSearch;
  });

  return (
    <AppLayout title="Projects">
      <div className="page-header">
        <div>
          <h1 className="page-title">Projects</h1>
          <p className="page-subtitle">{projects.length} project{projects.length !== 1 ? 's' : ''} in your workspace</p>
        </div>
        <button className="btn btn-primary" onClick={() => setShowCreate(true)}>
          <Plus size={17} /> New Project
        </button>
      </div>

      {/* Filters */}
      <div style={{ display: 'flex', gap: '0.85rem', marginBottom: '1.5rem', flexWrap: 'wrap', alignItems: 'center' }}>
        <div className="input-with-icon" style={{ minWidth: '240px', maxWidth: '320px', flex: 1 }}>
          <Search size={16} className="input-icon-left" />
          <input
            className="form-input"
            style={{ paddingLeft: '2.5rem' }}
            placeholder="Search projects..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
        </div>
        <div style={{ display: 'flex', gap: '0.45rem', flexWrap: 'wrap' }}>
          {STATUS_FILTERS.map((s) => (
            <button
              key={s}
              className={`btn btn-sm ${statusFilter === s ? 'btn-primary' : 'btn-ghost'}`}
              onClick={() => setStatusFilter(s)}
            >
              {s.replace('_', ' ')}
            </button>
          ))}
        </div>
      </div>

      {loading ? (
        <div className="loading-container"><div className="spinner" /></div>
      ) : filtered.length === 0 ? (
        <div className="empty-state">
          <FolderKanban size={52} style={{ color: 'var(--text-muted)', marginBottom: '0.75rem', opacity: 0.45 }} />
          <div className="empty-title">No projects found</div>
          <div className="empty-desc">
            {projects.length === 0
              ? 'Get started by creating your first project space'
              : 'Try adjusting your search or status filter'}
          </div>
          {projects.length === 0 && (
            <button className="btn btn-primary mt-3" onClick={() => setShowCreate(true)}>
              <Plus size={16} /> Create Project
            </button>
          )}
        </div>
      ) : (
        <div className="grid-projects">
          {filtered.map((project) => {
            const style = STATUS_STYLES[project.status] || STATUS_STYLES.ACTIVE;
            const progress = project.totalTasks > 0
              ? Math.round((project.completedTasks / project.totalTasks) * 100)
              : 0;
            const canManage = isAdmin || project.ownerId === user?.id;

            return (
              <div
                key={project.id}
                className="card"
                style={{ cursor: 'pointer', display: 'flex', flexDirection: 'column', justifyContent: 'space-between' }}
                onClick={() => navigate(`/projects/${project.id}`)}
              >
                <div>
                  <div className="flex-between mb-2">
                    <div style={{ minWidth: 0 }}>
                      <h3 style={{ fontSize: '1.08rem', fontWeight: 700, color: 'var(--text-primary)' }} className="truncate">
                        {project.name}
                      </h3>
                      <p style={{ fontSize: '0.8rem', color: 'var(--text-secondary)', marginTop: '0.15rem' }}>
                        Owned by {project.ownerName || 'Owner'}
                      </p>
                    </div>
                    <span className="badge" style={{ background: style.bg, color: style.color }}>
                      {project.status.replace('_', ' ')}
                    </span>
                  </div>

                  {project.description && (
                    <p style={{ fontSize: '0.875rem', color: 'var(--text-secondary)', marginBottom: '1.25rem' }} className="truncate">
                      {project.description}
                    </p>
                  )}

                  <div style={{ marginBottom: '1.25rem' }}>
                    <div className="flex-between mb-1">
                      <span style={{ fontSize: '0.8rem', color: 'var(--text-secondary)', fontWeight: 600 }}>Progress</span>
                      <span style={{ fontSize: '0.8rem', color: 'var(--text-primary)', fontWeight: 700 }}>{progress}%</span>
                    </div>
                    <div className="progress-bar">
                      <div className="progress-fill" style={{ width: `${progress}%` }} />
                    </div>
                    <div style={{ fontSize: '0.75rem', color: 'var(--text-muted)', marginTop: '0.45rem', fontWeight: 500 }}>
                      {project.completedTasks} of {project.totalTasks} tasks complete
                    </div>
                  </div>
                </div>

                <div className="flex-between" style={{ paddingTop: '1rem', borderTop: '1px solid var(--border)' }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: '0.6rem' }}>
                    <div style={{ display: 'flex' }}>
                      {project.members?.slice(0, 4).map((m, idx) => (
                        <div
                          key={m.id}
                          className="avatar avatar-sm"
                          style={{
                            background: m.avatarColor || '#2563eb',
                            border: '2px solid #fff',
                            marginLeft: idx === 0 ? 0 : '-8px',
                          }}
                          title={m.name}
                        >
                          {m.name?.[0]}
                        </div>
                      ))}
                      {project.members?.length > 4 && (
                        <div
                          className="avatar avatar-sm"
                          style={{
                            background: '#f1f5f9',
                            color: '#475569',
                            border: '2px solid #fff',
                            marginLeft: '-8px',
                            fontSize: '0.7rem',
                          }}
                        >
                          +{project.members.length - 4}
                        </div>
                      )}
                    </div>
                    <span style={{ fontSize: '0.75rem', color: 'var(--text-muted)', fontWeight: 600 }}>
                      {project.members?.length || 0} Member{project.members?.length !== 1 ? 's' : ''}
                    </span>
                  </div>
                  {canManage && (
                    <div style={{ display: 'flex', gap: '0.45rem' }} onClick={(e) => e.stopPropagation()}>
                      <button
                        className="btn btn-ghost btn-sm"
                        onClick={() => setAddMemberProject(project)}
                        title="Add member"
                      >
                        <UserPlus size={14} /> Member
                      </button>
                      <button
                        className="btn btn-danger btn-sm"
                        onClick={() => handleDelete(project.id)}
                        aria-label={`Delete ${project.name}`}
                      >
                        <Trash2 size={14} />
                      </button>
                    </div>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      )}

      {showCreate && (
        <CreateProjectModal
          onClose={() => setShowCreate(false)}
          onCreated={(p) => setProjects((prev) => [p, ...prev])}
        />
      )}
      {addMemberProject && (
        <AddMemberModal
          project={addMemberProject}
          onClose={() => setAddMemberProject(null)}
          onUpdated={(updated) => setProjects((prev) => prev.map((p) => (p.id === updated.id ? updated : p)))}
        />
      )}
    </AppLayout>
  );
}
