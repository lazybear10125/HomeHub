import { api, unwrap } from './client';

export const aiComplaintsApi = {
  status: () => unwrap(api.get('/ai/complaints/status')),
  chat: (payload) => unwrap(api.post('/ai/complaints/chat', payload)),
  confirm: (payload) => unwrap(api.post('/ai/complaints/confirm', payload)),
};

export const homehubAiApi = {
  status: () => unwrap(api.get('/ai/assistant/status')),
  ask: (payload) => unwrap(api.post('/ai/assistant/ask', payload)),
  analyzeComplaint: (complaintId) =>
    unwrap(api.post(`/ai/assistant/complaints/${complaintId}/analyze`)),
};

export const googleSheetsApi = {
  overview: () => unwrap(api.get('/integrations/google-sheets/overview')),
  updateConfig: (payload) => unwrap(api.put('/integrations/google-sheets/config', payload)),
  testConnection: () => unwrap(api.post('/integrations/google-sheets/test-connection')),
  inspect: () => unwrap(api.get('/integrations/google-sheets/inspect')),
  ensureTabs: () => unwrap(api.post('/integrations/google-sheets/ensure-tabs')),
  sync: (payload) => unwrap(api.post('/integrations/google-sheets/sync', payload || {})),
  retryFailed: () => unwrap(api.post('/integrations/google-sheets/retry-failed')),
  previewImport: (moduleName) =>
    unwrap(api.post('/integrations/google-sheets/import/preview', { moduleName })),
  applyImport: (moduleName) =>
    unwrap(api.post('/integrations/google-sheets/import/apply', { moduleName })),
  conflicts: () => unwrap(api.get('/integrations/google-sheets/conflicts')),
  resolveConflict: (id, payload) =>
    unwrap(api.post(`/integrations/google-sheets/conflicts/${id}/resolve`, payload)),
  logs: (params) => unwrap(api.get('/integrations/google-sheets/logs', { params })),
};

export const dashboardApi = {
  admin: () => unwrap(api.get('/dashboard/admin')),
  accountant: () => unwrap(api.get('/dashboard/accountant')),
  technician: () => unwrap(api.get('/dashboard/technician')),
  resident: () => unwrap(api.get('/dashboard/resident')),
  financialReport: (params) => unwrap(api.get('/reports/financial', { params })),
  exportInvoicesCsv: (params) =>
    api.get('/reports/invoices/export', { params, responseType: 'blob' }).then((r) => r.data),
  exportInvoicesXlsx: (params) =>
    api.get('/reports/invoices/export-xlsx', { params, responseType: 'blob' }).then((r) => r.data),
};
