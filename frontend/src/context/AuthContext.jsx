import { createContext, useContext, useState, useCallback } from 'react';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => {
    const stored = localStorage.getItem('ttm_user');
    return stored ? JSON.parse(stored) : null;
  });
  const [token, setToken] = useState(() => localStorage.getItem('ttm_token'));

  const login = useCallback((authResponse) => {
    setToken(authResponse.token);
    setUser(authResponse.user);
    localStorage.setItem('ttm_token', authResponse.token);
    localStorage.setItem('ttm_user', JSON.stringify(authResponse.user));
    if (authResponse.refreshToken) {
      localStorage.setItem('ttm_refresh_token', authResponse.refreshToken);
    }
  }, []);

  const logout = useCallback(() => {
    const refreshToken = localStorage.getItem('ttm_refresh_token');
    const accessToken = localStorage.getItem('ttm_token');
    if (accessToken) {
      fetch(`${import.meta.env.VITE_API_URL || '/api'}/auth/logout`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${accessToken}`,
        },
        body: JSON.stringify({ refreshToken }),
      }).catch(() => {});
    }
    setToken(null);
    setUser(null);
    localStorage.removeItem('ttm_token');
    localStorage.removeItem('ttm_refresh_token');
    localStorage.removeItem('ttm_user');
  }, []);

  const updateUser = useCallback((updatedUser) => {
    setUser(updatedUser);
    localStorage.setItem('ttm_user', JSON.stringify(updatedUser));
  }, []);

  const isAdmin = user?.role === 'ADMIN';

  return (
    <AuthContext.Provider value={{ user, token, login, logout, updateUser, isAdmin, isAuthenticated: !!token }}>
      {children}
    </AuthContext.Provider>
  );
}

// eslint-disable-next-line react-refresh/only-export-components
export const useAuth = () => {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be inside AuthProvider');
  return ctx;
};
