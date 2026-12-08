import { useEffect, useState } from 'react';
import AppLayout from '../components/AppLayout';
import { userApi } from '../api/api';
import { useAuth } from '../context/AuthContext';
import toast from 'react-hot-toast';
import { Search, Shield, User, Users } from 'lucide-react';

export default function TeamPage() {
  const { isAdmin, user: currentUser } = useAuth();
  const [users, setUsers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState('');

  useEffect(() => {
    userApi.getAll()
      .then((r) => setUsers(r.data))
      .catch(() => toast.error('Failed to load team members'))
      .finally(() => setLoading(false));
  }, []);

  const handleRoleChange = async (userId, newRole) => {
    try {
      const res = await userApi.updateRole(userId, newRole);
      setUsers((prev) => prev.map((u) => (u.id === userId ? res.data : u)));
      toast.success('Role updated!');
    } catch (err) {
      toast.error(err.response?.data?.error || 'Failed to update role');
    }
  };

  const handleStatusToggle = async (targetUser) => {
    try {
      const res = await userApi.updateStatus(targetUser.id, !targetUser.active);
      setUsers((prev) => prev.map((u) => (u.id === targetUser.id ? res.data : u)));
      toast.success(res.data.active ? 'Account activated' : 'Account deactivated');
    } catch (err) {
      toast.error(err.response?.data?.error || 'Failed to update account status');
    }
  };

  const filtered = users.filter((u) =>
    u.name.toLowerCase().includes(search.toLowerCase())
    || u.email.toLowerCase().includes(search.toLowerCase())
  );

  const admins = filtered.filter((u) => u.role === 'ADMIN');
  const members = filtered.filter((u) => u.role === 'MEMBER');

  return (
    <AppLayout title="Team">
      <div className="page-header">
        <div>
          <h1 className="page-title">Team Members</h1>
          <p className="page-subtitle">{users.length} member{users.length !== 1 ? 's' : ''} in your organization</p>
        </div>
      </div>

      <div className="input-with-icon" style={{ maxWidth: '320px', marginBottom: '1.5rem' }}>
        <Search size={16} className="input-icon-left" />
        <input
          className="form-input"
          style={{ paddingLeft: '2.5rem' }}
          placeholder="Search members..."
          value={search}
          onChange={(e) => setSearch(e.target.value)}
        />
      </div>

      {loading ? (
        <div className="loading-container"><div className="spinner" /></div>
      ) : (
        <>
          {admins.length > 0 && (
            <div style={{ marginBottom: '2rem' }}>
              <h3 style={{
                fontSize: '0.875rem', fontWeight: 700, color: 'var(--accent)',
                marginBottom: '1rem', display: 'flex', alignItems: 'center', gap: '0.45rem',
              }}>
                <Shield size={15} /> Admins ({admins.length})
              </h3>
              <div className="grid-3">
                {admins.map((u) => (
                  <UserCard
                    key={u.id}
                    user={u}
                    isSelf={u.id === currentUser?.id}
                    isAdmin={isAdmin}
                    onRoleChange={handleRoleChange}
                    onStatusToggle={handleStatusToggle}
                  />
                ))}
              </div>
            </div>
          )}

          <div>
            <h3 style={{
              fontSize: '0.875rem', fontWeight: 700, color: 'var(--text-secondary)',
              marginBottom: '1rem', display: 'flex', alignItems: 'center', gap: '0.45rem',
            }}>
              <User size={15} /> Members ({members.length})
            </h3>
            {members.length === 0 ? (
              <div className="empty-state">
                <Users size={44} style={{ opacity: 0.25, marginBottom: '0.5rem' }} />
                <div className="empty-title">No members found</div>
              </div>
            ) : (
              <div className="grid-3">
                {members.map((u) => (
                  <UserCard
                    key={u.id}
                    user={u}
                    isSelf={u.id === currentUser?.id}
                    isAdmin={isAdmin}
                    onRoleChange={handleRoleChange}
                    onStatusToggle={handleStatusToggle}
                  />
                ))}
              </div>
            )}
          </div>
        </>
      )}
    </AppLayout>
  );
}

function UserCard({ user, isSelf, isAdmin, onRoleChange, onStatusToggle }) {
  const isActive = user.active !== false;
  return (
    <div className="card" style={{ opacity: isActive ? 1 : 0.72 }}>
      <div style={{ display: 'flex', alignItems: 'center', gap: '0.9rem', marginBottom: '1rem' }}>
        <div className="avatar avatar-lg" style={{ background: user.avatarColor || '#2563eb' }}>
          {user.name?.[0]}
        </div>
        <div style={{ flex: 1, minWidth: 0 }}>
          <div style={{ fontWeight: 700, fontSize: '0.95rem' }} className="truncate">
            {user.name} {isSelf && <span className="text-xs text-muted">(You)</span>}
          </div>
          <div style={{ fontSize: '0.78rem', color: 'var(--text-muted)' }} className="truncate">{user.email}</div>
        </div>
      </div>

      <div className="flex-between" style={{ gap: '0.5rem', flexWrap: 'wrap' }}>
        <div style={{ display: 'flex', gap: '0.4rem', alignItems: 'center' }}>
          <span className={`badge ${user.role === 'ADMIN' ? 'badge-admin' : 'badge-member'}`}>
            {user.role}
          </span>
          {!isActive && (
            <span className="badge" style={{ background: '#fee2e2', color: '#dc2626' }}>
              Deactivated
            </span>
          )}
        </div>

        {isAdmin && (
          <div style={{ display: 'flex', gap: '0.45rem', alignItems: 'center' }}>
            <select
              className="form-select"
              value={user.role}
              onChange={(e) => onRoleChange(user.id, e.target.value)}
              style={{ padding: '0.3rem 0.55rem', fontSize: '0.78rem', width: 'auto' }}
              aria-label={`Role for ${user.name}`}
            >
              <option value="MEMBER">Member</option>
              <option value="ADMIN">Admin</option>
            </select>
            {!isSelf && (
              <button
                type="button"
                className={`btn btn-sm ${isActive ? 'btn-danger' : 'btn-ghost'}`}
                onClick={() => onStatusToggle(user)}
              >
                {isActive ? 'Disable' : 'Enable'}
              </button>
            )}
          </div>
        )}
      </div>
    </div>
  );
}
