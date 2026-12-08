import axios from 'axios';

// Development: uses Vite proxy (/api → http://localhost:8080/api)
// Production (Railway): VITE_API_URL = https://your-backend.up.railway.app/api
const BASE_URL = import.meta.env.VITE_API_URL || '/api';

const api = axios.create({
  baseURL: BASE_URL,
  headers: { 'Content-Type': 'application/json' }
});

// Add JWT token to every request
api.interceptors.request.use(config => {
  const token = localStorage.getItem('ttm_token');
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

// Handle 401 globally with transparent refresh token retry
let refreshPromise = null;

api.interceptors.response.use(
  res => res,
  async err => {
    const originalRequest = err.config;
    const status = err.response?.status;
    const isAuthRoute = originalRequest?.url?.includes('/auth/login')
      || originalRequest?.url?.includes('/auth/signup')
      || originalRequest?.url?.includes('/auth/refresh');

    if (status === 401 && !originalRequest?._retry && !isAuthRoute) {
      const refreshToken = localStorage.getItem('ttm_refresh_token');
      if (refreshToken) {
        originalRequest._retry = true;
        try {
          if (!refreshPromise) {
            refreshPromise = axios.post(`${BASE_URL}/auth/refresh`, { refreshToken })
              .finally(() => { refreshPromise = null; });
          }
          const res = await refreshPromise;
          localStorage.setItem('ttm_token', res.data.token);
          if (res.data.refreshToken) {
            localStorage.setItem('ttm_refresh_token', res.data.refreshToken);
          }
          if (res.data.user) {
            localStorage.setItem('ttm_user', JSON.stringify(res.data.user));
          }
          originalRequest.headers.Authorization = `Bearer ${res.data.token}`;
          return api(originalRequest);
        } catch {
          // Fall through to logout redirect
        }
      }
      localStorage.removeItem('ttm_token');
      localStorage.removeItem('ttm_refresh_token');
      localStorage.removeItem('ttm_user');
      window.location.href = '/login';
    }
    return Promise.reject(err);
  }
);

// Auth
export const authApi = {
  providers:      ()     => api.get('/auth/providers'),
  signup:         (data) => api.post('/auth/signup', data),
  login:          (data) => api.post('/auth/login', data),
  google:         (data) => api.post('/auth/google', data),
  refresh:        (data) => api.post('/auth/refresh', data),
  logout:         (data) => api.post('/auth/logout', data),
  logoutAll:      ()     => api.post('/auth/logout-all'),
  changePassword: (data) => api.post('/auth/change-password', data),
};

// Projects
export const projectApi = {
  getAll:        ()         => api.get('/projects'),
  getOne:        (id)       => api.get(`/projects/${id}`),
  create:        (data)     => api.post('/projects', data),
  update:        (id, data) => api.put(`/projects/${id}`, data),
  delete:        (id)       => api.delete(`/projects/${id}`),
  addMember:     (id, data) => api.post(`/projects/${id}/members`, data),
  removeMember:  (id, mId)  => api.delete(`/projects/${id}/members/${mId}`),
  getActivities: (id, limit = 25) => api.get(`/projects/${id}/activities`, { params: { limit } }),
};

// Tasks
export const taskApi = {
  create:        (data)          => api.post('/tasks', data),
  search:        (params)        => api.get('/tasks', { params }),
  getByProject:  (projectId)     => api.get(`/tasks/project/${projectId}`),
  getMy:         ()              => api.get('/tasks/my'),
  getOne:        (id)            => api.get(`/tasks/${id}`),
  update:        (id, data)      => api.put(`/tasks/${id}`, data),
  delete:        (id)            => api.delete(`/tasks/${id}`),
  addSubtask:    (id, data)      => api.post(`/tasks/${id}/subtasks`, data),
  updateSubtask: (id, subId, d)  => api.patch(`/tasks/${id}/subtasks/${subId}`, d),
  deleteSubtask: (id, subId)     => api.delete(`/tasks/${id}/subtasks/${subId}`),
  getComments:   (id)            => api.get(`/tasks/${id}/comments`),
  addComment:    (id, data)      => api.post(`/tasks/${id}/comments`, data),
  updateComment: (id, cId, data) => api.put(`/tasks/${id}/comments/${cId}`, data),
  deleteComment: (id, cId)       => api.delete(`/tasks/${id}/comments/${cId}`),
};

// Dashboard & Activities
export const dashboardApi = {
  getStats:      () => api.get('/dashboard'),
  getActivities: (limit = 20) => api.get('/activities/my', { params: { limit } }),
};

// Users
export const userApi = {
  getAll:        ()           => api.get('/users'),
  search:        (q)          => api.get('/users/search', { params: { q } }),
  getMe:         ()           => api.get('/users/me'),
  updateProfile: (data)       => api.put('/users/me', data),
  updateRole:    (id, role)   => api.patch(`/users/${id}/role`, { role }),
  updateStatus:  (id, active) => api.patch(`/users/${id}/status`, { active }),
};

export default api;
