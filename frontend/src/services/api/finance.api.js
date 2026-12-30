import { api, unwrap } from './client';

export const financeApi = {
  fees: (onlyActive = false) => unwrap(api.get('/fees', { params: { onlyActive } })),
  createFee: (payload) => unwrap(api.post('/fees', payload)),
  updateFee: (id, payload) => unwrap(api.put(`/fees/${id}`, payload)),

  invoices: (params) => unwrap(api.get('/invoices', { params })),
  myInvoices: () => unwrap(api.get('/invoices/my')),
  getInvoice: (id) => unwrap(api.get(`/invoices/${id}`)),
  downloadInvoicePdf: (id) =>
    api.get(`/invoices/${id}/pdf`, { responseType: 'blob' }).then((r) => r.data),
  downloadInvoicePng: (id) =>
    api.get(`/invoices/${id}/png`, { responseType: 'blob' }).then((r) => r.data),
  createInvoice: (payload) => unwrap(api.post('/invoices', payload)),
  updateInvoice: (id, payload) => unwrap(api.put(`/invoices/${id}`, payload)),
  cancelInvoice: (id, reason) => unwrap(api.post(`/invoices/${id}/cancel`, { reason })),
  generateBatch: (payload) => unwrap(api.post('/invoices/generate-batch', payload)),
  markOverdue: () => unwrap(api.post('/invoices/mark-overdue')),

  payments: (params) => unwrap(api.get('/payments', { params })),
  createPayment: (payload) => unwrap(api.post('/payments', payload)),
  confirmPayment: (id) => unwrap(api.post(`/payments/${id}/confirm`)),
  rejectPayment: (id, reason) => unwrap(api.post(`/payments/${id}/reject`, { reason })),
  downloadPaymentReceiptPdf: (id) =>
    api.get(`/payments/${id}/receipt/pdf`, { responseType: 'blob' }).then((r) => r.data),

  paymentAccounts: () => unwrap(api.get('/payment-accounts')),
  createPaymentAccount: (payload) => unwrap(api.post('/payment-accounts', payload)),
  updatePaymentAccount: (id, payload) => unwrap(api.put(`/payment-accounts/${id}`, payload)),

  aiAnalyzeNotification: (payload) => unwrap(api.post('/finance/ai/analyze', payload)),
  previewFinanceNotification: (payload) =>
    unwrap(api.post('/finance/notifications/preview', payload)),
  saveFinanceNotificationDraft: (payload) =>
    unwrap(api.post('/finance/notifications/draft', payload)),
  markFinanceNotificationReviewed: (id) => unwrap(api.post(`/finance/notifications/${id}/review`)),
  sendFinanceNotification: (payload) => unwrap(api.post('/finance/notifications/send', payload)),
  financeNotifications: (params) => unwrap(api.get('/finance/notifications', { params })),
  financeNotificationStats: () => unwrap(api.get('/finance/notifications/stats')),
  residentFinanceNotifications: (params) => unwrap(api.get('/resident/notifications', { params })),
  residentFinanceNotificationDetail: (id) => unwrap(api.get(`/resident/notifications/${id}`)),
};

export const utilityApi = {
  overview: (params) => unwrap(api.get('/utility-readings/overview', { params })),
  periodReadings: (params) => unwrap(api.get('/utility-readings', { params })),
  saveBatch: (payload) => unwrap(api.post('/utility-readings/batch', payload)),
  aiScan: ({ apartmentId, utilityType, billingYear, billingMonth, file }) => {
    const formData = new FormData();
    formData.append('apartmentId', String(apartmentId));
    formData.append('utilityType', utilityType);
    formData.append('billingYear', String(billingYear));
    formData.append('billingMonth', String(billingMonth));
    formData.append('file', file);
    return unwrap(
      api.post('/utility-readings/ai-scan', formData, {
        headers: { 'Content-Type': 'multipart/form-data' },
      }),
    );
  },
  confirmReading: (id, payload) => unwrap(api.post(`/utility-readings/${id}/confirm`, payload)),
  aiAnalyzeAnomaly: (id) => unwrap(api.post(`/utility-readings/${id}/ai-analyze-anomaly`)),
  technicianTasks: (params) => unwrap(api.get('/utility-readings/my-tasks', { params })),
  technicianSubmit: (payload) => unwrap(api.post('/utility-readings/technician-submit', payload)),
  periods: () => unwrap(api.get('/utility-readings/periods')),
  savePeriod: (payload) => unwrap(api.post('/utility-readings/periods', payload)),
  togglePeriodLock: (id, lock) =>
    unwrap(api.patch(`/utility-readings/periods/${id}/lock`, null, { params: { lock } })),
  generateInvoices: (payload) => unwrap(api.post('/utility-readings/generate-invoices', payload)),
  tariffs: () => unwrap(api.get('/utility-readings/tariffs')),
  createTariff: (payload) => unwrap(api.post('/utility-readings/tariffs', payload)),
  updateTariff: (id, payload) => unwrap(api.put(`/utility-readings/tariffs/${id}`, payload)),
  toggleTariff: (id, active) =>
    unwrap(api.patch(`/utility-readings/tariffs/${id}/status`, null, { params: { active } })),
  tariffHistory: (tariffId) =>
    unwrap(
      api.get('/utility-readings/tariffs/history', { params: tariffId ? { tariffId } : undefined }),
    ),
  report: (params) => unwrap(api.get('/utility-readings/report', { params })),
  exportXlsx: (params) =>
    api.get('/utility-readings/export-xlsx', { params, responseType: 'blob' }).then((r) => r.data),
  myReadings: () => unwrap(api.get('/utility-readings/my')),
};

export const contractsApi = {
  list: (params) => unwrap(api.get('/contracts', { params })),
  myContracts: () => unwrap(api.get('/contracts/my')),
  alertsSummary: () => unwrap(api.get('/contracts/alerts-summary')),
  get: (id) => unwrap(api.get(`/contracts/${id}`)),
  create: (payload) => unwrap(api.post('/contracts', payload)),
  update: (id, payload) => unwrap(api.put(`/contracts/${id}`, payload)),
  uploadDocument: (id, file) => {
    const formData = new FormData();
    formData.append('file', file);
    return unwrap(
      api.post(`/contracts/${id}/document`, formData, {
        headers: { 'Content-Type': 'multipart/form-data' },
      }),
    );
  },
  downloadDocumentBlob: (id, attachment = false) =>
    api.get(`/contracts/${id}/document/download`, {
      params: { attachment },
      responseType: 'blob',
    }),
  verify: (id, payload) => unwrap(api.post(`/contracts/${id}/verify`, payload || {})),
  reject: (id, reason) => unwrap(api.post(`/contracts/${id}/reject`, { reason })),
  requestMoreInfo: (id, reason) =>
    unwrap(api.post(`/contracts/${id}/request-more-info`, { reason })),
  extend: (id, payload) => unwrap(api.post(`/contracts/${id}/extend`, payload)),
  terminate: (id, reason) => unwrap(api.post(`/contracts/${id}/terminate`, { reason })),
};
