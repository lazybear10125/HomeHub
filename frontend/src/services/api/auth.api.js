import { api, unwrap } from './client';

export const authApi = {
  login: (payload) => unwrap(api.post('/auth/login', payload)),
  register: (payload) => unwrap(api.post('/auth/register', payload)),
  forgotPassword: (payload) => unwrap(api.post('/auth/forgot-password', payload)),
  resetPassword: (payload) => unwrap(api.post('/auth/reset-password', payload)),
  refresh: (payload = {}) => unwrap(api.post('/auth/refresh', payload)),
  logout: (payload = {}) => unwrap(api.post('/auth/logout', payload)),
  me: () => unwrap(api.get('/auth/me')),
  changePassword: (payload) => unwrap(api.post('/auth/change-password', payload)),
};

export const usersApi = {
  list: (params) => unwrap(api.get('/users', { params })),
  get: (id) => unwrap(api.get(`/users/${id}`)),
  create: (payload) => unwrap(api.post('/users', payload)),
  update: (id, payload) => unwrap(api.put(`/users/${id}`, payload)),
  updateStatus: (id, status) => unwrap(api.patch(`/users/${id}/status`, { status })),
  assignRoles: (id, roles) => unwrap(api.put(`/users/${id}/roles`, { roles })),
  sendReset: (id) => unwrap(api.post(`/users/${id}/send-reset`)),
  roles: () => unwrap(api.get('/roles')),
  technicians: () => unwrap(api.get('/users/technicians')),
  activityLogs: (params) => unwrap(api.get('/activity-logs', { params })),
  settings: () => unwrap(api.get('/settings')),
  publicBuildingInfo: () => unwrap(api.get('/settings/public')),
  updateSetting: (key, settingValue) => unwrap(api.put(`/settings/${key}`, { settingValue })),
};
