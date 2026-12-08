import { useState } from 'react';
import { NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import ProfileModal from './ProfileModal';
import toast from 'react-hot-toast';
import {
  LayoutDashboard,
  FolderKanban,
  CheckSquare,
  Users,
  LogOut,
  Rocket,
  X,
  Settings,
} from 'lucide-react';

const NAV_ITEMS = [
  { to: '/dashboard', icon: <LayoutDashboard size={20} />, label: 'Dashboard' },
  { to: '/projects',  icon: <FolderKanban size={20} />,    label: 'Projects'  },
  { to: '/tasks',     icon: <CheckSquare size={20} />,     label: 'My Tasks'  },
];

const ADMIN_ITEMS = [
  { to: '/team',      icon: <Users size={20} />,           label: 'Team'      },
];

export default function Sidebar({ open, onClose }) {
  const { user, logout, isAdmin } = useAuth();
  const navigate = useNavigate();
  const [showProfile, setShowProfile] = useState(false);

  const handleLogout = () => {
    logout();
    toast.success('Logged out successfully');
    navigate('/login');
  };

  return (
    <>
      <div
        className={`sidebar-backdrop ${open ? 'open' : ''}`}
        onClick={onClose}
        aria-hidden="true"
      />
      <aside className={`sidebar ${open ? 'open' : ''}`} aria-label="Workspace Navigation">
        <div className="sidebar-logo">
          <div className="sidebar-logo-brand">
            <div className="sidebar-logo-icon">
              <Rocket size={22} color="#fff" />
            </div>
            <span className="sidebar-logo-text">TTM</span>
          </div>
          <button
            type="button"
            className="sidebar-close-btn"
            onClick={onClose}
            aria-label="Close navigation menu"
          >
            <X size={18} />
          </button>
        </div>

        <span className="sidebar-section-label">Main Menu</span>
        {NAV_ITEMS.map((item) => (
          <NavLink
            key={item.to}
            to={item.to}
            onClick={onClose}
            className={({ isActive }) => `sidebar-nav-item ${isActive ? 'active' : ''}`}
          >
            <span className="nav-icon">{item.icon}</span>
            {item.label}
          </NavLink>
        ))}

        {isAdmin && (
          <>
            <span className="sidebar-section-label">Admin</span>
            {ADMIN_ITEMS.map((item) => (
              <NavLink
                key={item.to}
                to={item.to}
                onClick={onClose}
                className={({ isActive }) => `sidebar-nav-item ${isActive ? 'active' : ''}`}
              >
                <span className="nav-icon">{item.icon}</span>
                {item.label}
              </NavLink>
            ))}
          </>
        )}

        <div className="sidebar-footer">
          <button
            type="button"
            className="sidebar-user-btn"
            onClick={() => setShowProfile(true)}
            title="Account & Security Settings"
          >
            <div
              className="avatar avatar-sm"
              style={{ background: user?.avatarColor || 'var(--accent-gradient)' }}
            >
              {user?.name?.[0]}
            </div>
            <div style={{ flex: 1, minWidth: 0 }}>
              <div style={{ fontSize: '0.88rem', fontWeight: 700, color: 'var(--text-primary)' }} className="truncate">
                {user?.name}
              </div>
              <div style={{ fontSize: '0.7rem', color: 'var(--accent-orange)', fontWeight: 700, textTransform: 'uppercase' }}>
                {user?.role}
              </div>
            </div>
            <Settings size={16} style={{ color: 'var(--text-muted)', flexShrink: 0 }} />
          </button>
          <button
            type="button"
            onClick={handleLogout}
            className="sidebar-nav-item w-full"
            style={{ color: '#ef4444' }}
          >
            <span className="nav-icon"><LogOut size={18} /></span>
            Logout
          </button>
        </div>
      </aside>

      {showProfile && <ProfileModal onClose={() => setShowProfile(false)} />}
    </>
  );
}
