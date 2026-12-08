import { useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { authApi, userApi } from '../api/api';
import toast from 'react-hot-toast';
import { X, User, Shield, LogOut } from 'lucide-react';

const AVATAR_SWATCHES = [
  '#2563eb', '#6366f1', '#8b5cf6', '#ec4899', '#f43f5e',
  '#f97316', '#eab308', '#22c55e', '#14b8a6', '#0ea5e9',
];

export default function ProfileModal({ onClose }) {
  const { user, updateUser, login } = useAuth();
  const [tab, setTab] = useState('profile');
  const [name, setName] = useState(user?.name || '');
  const [avatarColor, setAvatarColor] = useState(user?.avatarColor || '#2563eb');
  const [passwords, setPasswords] = useState({ currentPassword: '', newPassword: '' });
  const [saving, setSaving] = useState(false);

  const handleProfileSave = async (e) => {
    e.preventDefault();
    setSaving(true);
    try {
      const res = await userApi.updateProfile({ name, avatarColor });
      updateUser(res.data);
      toast.success('Profile updated!');
      onClose();
    } catch (err) {
      toast.error(err.response?.data?.error || 'Failed to update profile');
    } finally {
      setSaving(false);
    }
  };

  const handlePasswordChange = async (e) => {
    e.preventDefault();
    if (!/^(?=.*[A-Za-z])(?=.*\d).{8,100}$/.test(passwords.newPassword)) {
      toast.error('New password must be 8+ characters with at least a letter and a number');
      return;
    }
    setSaving(true);
    try {
      const res = await authApi.changePassword(passwords);
      login(res.data);
      setPasswords({ currentPassword: '', newPassword: '' });
      toast.success('Password updated & other sessions revoked!');
    } catch (err) {
      toast.error(err.response?.data?.error || 'Failed to change password');
    } finally {
      setSaving(false);
    }
  };

  const handleRevokeAll = async () => {
    setSaving(true);
    try {
      await authApi.logoutAll();
      toast.success('All active sessions revoked. Please sign in again.');
      window.location.href = '/login';
    } catch {
      toast.error('Failed to revoke sessions');
      setSaving(false);
    }
  };

  return (
    <div className="modal-overlay" onClick={onClose} role="dialog" aria-modal="true" aria-label="Account Settings">
      <div className="modal" onClick={(e) => e.stopPropagation()} style={{ maxWidth: '480px' }}>
        <div className="modal-header">
          <h2 className="modal-title">Account & Security</h2>
          <button className="modal-close" onClick={onClose} aria-label="Close">
            <X size={16} />
          </button>
        </div>

        <div style={{ display: 'flex', gap: '0.5rem', marginBottom: '1.25rem' }}>
          <button
            type="button"
            className={`btn btn-sm ${tab === 'profile' ? 'btn-primary' : 'btn-ghost'}`}
            onClick={() => setTab('profile')}
          >
            <User size={14} /> Profile
          </button>
          <button
            type="button"
            className={`btn btn-sm ${tab === 'security' ? 'btn-primary' : 'btn-ghost'}`}
            onClick={() => setTab('security')}
          >
            <Shield size={14} /> Security
          </button>
        </div>

        {tab === 'profile' ? (
          <form onSubmit={handleProfileSave}>
            <div style={{ display: 'flex', alignItems: 'center', gap: '1rem', marginBottom: '1.25rem' }}>
              <div className="avatar avatar-lg" style={{ background: avatarColor }}>
                {name?.[0] || user?.name?.[0] || '?'}
              </div>
              <div>
                <div style={{ fontWeight: 700, fontSize: '0.95rem' }}>{user?.email}</div>
                <div className="text-xs text-muted">Role: {user?.role}</div>
              </div>
            </div>

            <div className="form-group">
              <label className="form-label">Display Name</label>
              <input
                className="form-input"
                value={name}
                onChange={(e) => setName(e.target.value)}
                minLength={2}
                maxLength={50}
                required
              />
            </div>

            <div className="form-group">
              <label className="form-label">Avatar Color</label>
              <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
                {AVATAR_SWATCHES.map((color) => (
                  <button
                    key={color}
                    type="button"
                    onClick={() => setAvatarColor(color)}
                    aria-label={`Select color ${color}`}
                    style={{
                      width: 28,
                      height: 28,
                      borderRadius: '50%',
                      background: color,
                      border: avatarColor === color ? '3px solid #0f172a' : '2px solid transparent',
                      cursor: 'pointer',
                    }}
                  />
                ))}
              </div>
            </div>

            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.75rem', marginTop: '1.25rem' }}>
              <button type="button" className="btn btn-ghost" onClick={onClose}>Cancel</button>
              <button type="submit" className="btn btn-primary" disabled={saving}>
                {saving ? 'Saving...' : 'Save Profile'}
              </button>
            </div>
          </form>
        ) : (
          <div>
            {user?.authProvider === 'GOOGLE' ? (
              <div style={{
                padding: '0.9rem 1rem',
                borderRadius: '10px',
                background: '#eff6ff',
                border: '1px solid #bfdbfe',
                fontSize: '0.85rem',
                color: '#1e40af',
                fontWeight: 600,
              }}>
                This account signs in securely with Google. Password management is handled by your Google account.
              </div>
            ) : (
              <form onSubmit={handlePasswordChange}>
                <div className="form-group">
                  <label className="form-label">Current Password</label>
                  <input
                    type="password"
                    className="form-input"
                    value={passwords.currentPassword}
                    onChange={(e) => setPasswords({ ...passwords, currentPassword: e.target.value })}
                    required
                  />
                </div>
                <div className="form-group">
                  <label className="form-label">New Password</label>
                  <input
                    type="password"
                    className="form-input"
                    placeholder="Min. 8 chars (letters & numbers)"
                    value={passwords.newPassword}
                    onChange={(e) => setPasswords({ ...passwords, newPassword: e.target.value })}
                    required
                  />
                </div>
                <button type="submit" className="btn btn-primary w-full" disabled={saving}>
                  {saving ? 'Updating...' : 'Update Password'}
                </button>
              </form>
            )}

            <div style={{ marginTop: '1.5rem', paddingTop: '1.25rem', borderTop: '1px solid var(--border)' }}>
              <div style={{ fontSize: '0.85rem', fontWeight: 700, marginBottom: '0.35rem' }}>Session Control</div>
              <p className="text-xs text-muted" style={{ marginBottom: '0.75rem' }}>
                Immediately invalidate all active JWTs and refresh tokens across every device.
              </p>
              <button type="button" className="btn btn-danger btn-sm w-full" onClick={handleRevokeAll} disabled={saving}>
                <LogOut size={14} /> Revoke All Sessions
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
