import { api, unwrap } from './client';

export const complaintsApi = {
  categories: () => unwrap(api.get('/complaint-categories')),
  list: (params) => unwrap(api.get('/complaints', { params })),
  get: (id) => unwrap(api.get(`/complaints/${id}`)),
  create: (payload) => unwrap(api.post('/complaints', payload)),
  confirm: (id, payload) => unwrap(api.post(`/complaints/${id}/confirm`, payload || {})),
  reject: (id, reason) => unwrap(api.post(`/complaints/${id}/reject`, { reason })),
  updateStatus: (id, payload) => unwrap(api.patch(`/complaints/${id}/status`, payload)),
  close: (id, note) => unwrap(api.post(`/complaints/${id}/close`, { note })),
  reopen: (id, note) => unwrap(api.post(`/complaints/${id}/reopen`, { note })),
  addAttachment: (id, payload) => unwrap(api.post(`/complaints/${id}/attachments`, payload)),

  assign: (payload) => unwrap(api.post('/complaint-assignments', payload)),
  myTasks: (params) => unwrap(api.get('/complaint-assignments/my-tasks', { params })),
  acceptTask: (id) => unwrap(api.post(`/complaint-assignments/${id}/accept`)),
  returnTask: (id, reason) => unwrap(api.post(`/complaint-assignments/${id}/return`, { reason })),
  addComment: (payload) => unwrap(api.post('/complaint-comments', payload)),
  submitRating: (payload) => unwrap(api.post('/complaint-ratings', payload)),
};

export const maintenanceApi = {
  assets: () => unwrap(api.get('/maintenance/assets')),
  createAsset: (payload) => unwrap(api.post('/maintenance/assets', payload)),
  updateAsset: (id, payload) => unwrap(api.put(`/maintenance/assets/${id}`, payload)),
  schedules: () => unwrap(api.get('/maintenance/schedules')),
  createSchedule: (payload) => unwrap(api.post('/maintenance/schedules', payload)),
  updateSchedule: (id, payload) => unwrap(api.put(`/maintenance/schedules/${id}`, payload)),
  logs: (assetId) =>
    unwrap(api.get('/maintenance/logs', { params: assetId ? { assetId } : undefined })),
  recordLog: (payload) => unwrap(api.post('/maintenance/logs', payload)),
};

export const inspectionApi = {
  list: (params) => unwrap(api.get('/inspections', { params })),
  statistics: () => unwrap(api.get('/inspections/statistics')),
  detail: (id) => unwrap(api.get(`/inspections/${id}`)),
  create: (payload) => unwrap(api.post('/inspections', payload)),
  update: (id, payload) => unwrap(api.put(`/inspections/${id}`, payload)),
  generateChecklist: (id, payload) =>
    unwrap(api.post(`/inspections/${id}/checklist`, payload || {})),
  saveChecklistResults: (id, payload) =>
    unwrap(api.put(`/inspections/${id}/checklist-results`, payload)),
  runAiAnalysis: (id) => unwrap(api.post(`/inspections/${id}/ai-analysis`)),
  aiAnalyses: (id) => unwrap(api.get(`/inspections/${id}/ai-analysis`)),
  submit: (id) => unwrap(api.post(`/inspections/${id}/submit`)),
  acceptanceRecords: (id) => unwrap(api.get(`/inspections/${id}/acceptance-records`)),
  updateAcceptanceRecord: (id, payload) =>
    unwrap(api.put(`/inspections/${id}/acceptance-record`, payload)),
  downloadAcceptancePdf: (id) =>
    api
      .get(`/inspections/${id}/acceptance-record/pdf`, { responseType: 'blob' })
      .then((r) => r.data),
  approve: (id, note) => unwrap(api.post(`/inspections/${id}/approve`, { note })),
  reject: (id, note) => unwrap(api.post(`/inspections/${id}/reject`, { note })),
  requestRework: (id, reason) => unwrap(api.post(`/inspections/${id}/request-rework`, { reason })),
  history: (id) => unwrap(api.get(`/inspections/${id}/history`)),
};

export const workforceApi = {
  teamOverview: () => unwrap(api.get('/technicians/team-overview')),
  teams: () => unwrap(api.get('/technicians/teams')),
  updateProfile: (id, payload) => unwrap(api.put(`/technicians/${id}/profile`, payload)),
  recommend: (payload) => unwrap(api.post('/technicians/recommend', payload)),
  assignWorkOrder: (payload) => unwrap(api.post('/technicians/assign-work-order', payload)),
  assignmentLogs: (complaintId) => unwrap(api.get(`/technicians/work-orders/${complaintId}/logs`)),
  kanban: (technicianId) =>
    unwrap(
      api.get('/technicians/kanban', {
        params: technicianId ? { technicianId } : undefined,
      }),
    ),
  updateKanbanStage: (sourceType, sourceId, payload) =>
    unwrap(api.patch(`/technicians/kanban/${sourceType}/${sourceId}/stage`, payload)),
};
