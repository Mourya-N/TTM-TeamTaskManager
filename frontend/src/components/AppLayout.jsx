import { useState } from 'react';
import { useAuth } from '../context/AuthContext';
import Sidebar from './Sidebar';
import { Menu } from 'lucide-react';

export default function AppLayout({ children, title }) {
  const { isAdmin } = useAuth();
  const [sidebarOpen, setSidebarOpen] = useState(false);

  return (
    <div className="app-layout">
      <Sidebar open={sidebarOpen} onClose={() => setSidebarOpen(false)} />
      <div className="main-content content-with-sidebar">
        <header className="topbar">
          <div className="topbar-left">
            <h2 className="topbar-title truncate">{title}</h2>
          </div>
          <div className="topbar-right">
            {isAdmin && (
              <span className="badge badge-admin">Admin</span>
            )}
            <button
              type="button"
              className="mobile-menu-btn"
              onClick={() => setSidebarOpen(true)}
              aria-label="Open navigation menu"
            >
              <Menu size={20} />
            </button>
          </div>
        </header>
        <main className="page">
          {children}
        </main>
      </div>
    </div>
  );
}
