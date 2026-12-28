import api from "./api";

const unwrap = (promise) => promise.then((res) => res.data.data);

export const authApi = {
  login: (payload) => unwrap(api.post("/auth/login", payload)),
  register: (payload) => unwrap(api.post("/auth/register", payload)),
  forgotPassword: (payload) =>
    unwrap(api.post("/auth/forgot-password", payload)),
  resetPassword: (payload) =>
    unwrap(api.post("/auth/reset-password", payload)),
  refresh: (payload = {}) => unwrap(api.post("/auth/refresh", payload)),
  logout: (payload = {}) => unwrap(api.post("/auth/logout", payload)),
  me: () => unwrap(api.get("/auth/me")),
  changePassword: (payload) =>
    unwrap(api.post("/auth/change-password", payload)),
};

export const usersApi = {
  list: (params) => unwrap(api.get("/users", { params })),
  get: (id) => unwrap(api.get(`/users/${id}`)),
  create: (payload) => unwrap(api.post("/users", payload)),
  update: (id, payload) => unwrap(api.put(`/users/${id}`, payload)),
  updateStatus: (id, status) =>
    unwrap(api.patch(`/users/${id}/status`, { status })),
  assignRoles: (id, roles) => unwrap(api.put(`/users/${id}/roles`, { roles })),
  sendReset: (id) => unwrap(api.post(`/users/${id}/send-reset`)),
  roles: () => unwrap(api.get("/roles")),
  technicians: () => unwrap(api.get("/users/technicians")),
  activityLogs: (params) => unwrap(api.get("/activity-logs", { params })),
  settings: () => unwrap(api.get("/settings")),
  publicBuildingInfo: () => unwrap(api.get("/settings/public")),
  updateSetting: (key, settingValue) =>
    unwrap(api.put(`/settings/${key}`, { settingValue })),
};

export const buildingApi = {
  buildings: () => unwrap(api.get("/buildings")),
  createBuilding: (payload) => unwrap(api.post("/buildings", payload)),
  updateBuilding: (id, payload) => unwrap(api.put(`/buildings/${id}`, payload)),
  deleteBuilding: (id) => unwrap(api.delete(`/buildings/${id}`)),

  floors: (params) => unwrap(api.get("/floors", { params })),
  createFloor: (payload) => unwrap(api.post("/floors", payload)),
  updateFloor: (id, payload) => unwrap(api.put(`/floors/${id}`, payload)),
  deleteFloor: (id) => unwrap(api.delete(`/floors/${id}`)),
  floorApartments: (id) => unwrap(api.get(`/floors/${id}/apartments`)),

  apartments: (params) => unwrap(api.get("/apartments", { params })),
  myApartments: () => unwrap(api.get("/apartments/my")),
  getApartment: (id) => unwrap(api.get(`/apartments/${id}`)),
  createApartment: (payload) => unwrap(api.post("/apartments", payload)),
  updateApartment: (id, payload) =>
    unwrap(api.put(`/apartments/${id}`, payload)),
  deleteApartment: (id) => unwrap(api.delete(`/apartments/${id}`)),

  residents: (params) => unwrap(api.get("/residents", { params })),
  myResidentProfile: () => unwrap(api.get("/residents/me")),
  getResident: (id) => unwrap(api.get(`/residents/${id}`)),
  createResident: (payload) => unwrap(api.post("/residents", payload)),
  updateResident: (id, payload) => unwrap(api.put(`/residents/${id}`, payload)),
  sendResidentActivation: (id) => unwrap(api.post(`/residents/${id}/send-activation`)),
  assignResident: (payload) => unwrap(api.post("/residents/assign", payload)),
  endResidency: (residencyId, payload) =>
    unwrap(api.post(`/residents/residencies/${residencyId}/end`, payload)),
  moveApartment: (residencyId, payload) =>
    unwrap(api.post(`/residents/residencies/${residencyId}/move`, payload)),
};

export const vehiclesApi = {
  list: (params) => unwrap(api.get("/vehicles", { params })),
  myVehicles: () => unwrap(api.get("/vehicles/my")),
  register: (payload) => unwrap(api.post("/vehicles", payload)),
  update: (id, payload) => unwrap(api.put(`/vehicles/${id}`, payload)),
  deactivate: (id) => unwrap(api.delete(`/vehicles/${id}`)),
};

export const complaintsApi = {
  categories: () => unwrap(api.get("/complaint-categories")),
  list: (params) => unwrap(api.get("/complaints", { params })),
  get: (id) => unwrap(api.get(`/complaints/${id}`)),
  create: (payload) => unwrap(api.post("/complaints", payload)),
  confirm: (id, payload) =>
    unwrap(api.post(`/complaints/${id}/confirm`, payload || {})),
  reject: (id, reason) =>
    unwrap(api.post(`/complaints/${id}/reject`, { reason })),
  updateStatus: (id, payload) =>
    unwrap(api.patch(`/complaints/${id}/status`, payload)),
  close: (id, note) => unwrap(api.post(`/complaints/${id}/close`, { note })),
  reopen: (id, note) => unwrap(api.post(`/complaints/${id}/reopen`, { note })),
  addAttachment: (id, payload) =>
    unwrap(api.post(`/complaints/${id}/attachments`, payload)),

  assign: (payload) => unwrap(api.post("/complaint-assignments", payload)),
  myTasks: (params) =>
    unwrap(api.get("/complaint-assignments/my-tasks", { params })),
  acceptTask: (id) => unwrap(api.post(`/complaint-assignments/${id}/accept`)),
  returnTask: (id, reason) =>
    unwrap(api.post(`/complaint-assignments/${id}/return`, { reason })),
  addComment: (payload) => unwrap(api.post("/complaint-comments", payload)),
  submitRating: (payload) => unwrap(api.post("/complaint-ratings", payload)),
};

export const aiComplaintsApi = {
  status: () => unwrap(api.get("/ai/complaints/status")),
  chat: (payload) => unwrap(api.post("/ai/complaints/chat", payload)),
  confirm: (payload) => unwrap(api.post("/ai/complaints/confirm", payload)),
};

export const homehubAiApi = {
  status: () => unwrap(api.get("/ai/assistant/status")),
  ask: (payload) => unwrap(api.post("/ai/assistant/ask", payload)),
  analyzeComplaint: (complaintId) =>
    unwrap(api.post(`/ai/assistant/complaints/${complaintId}/analyze`)),
};

export const financeApi = {
  fees: (onlyActive = false) =>
    unwrap(api.get("/fees", { params: { onlyActive } })),
  createFee: (payload) => unwrap(api.post("/fees", payload)),
  updateFee: (id, payload) => unwrap(api.put(`/fees/${id}`, payload)),

  invoices: (params) => unwrap(api.get("/invoices", { params })),
  myInvoices: () => unwrap(api.get("/invoices/my")),
  getInvoice: (id) => unwrap(api.get(`/invoices/${id}`)),
  downloadInvoicePdf: (id) =>
    api.get(`/invoices/${id}/pdf`, { responseType: "blob" }).then((r) => r.data),
  downloadInvoicePng: (id) =>
    api.get(`/invoices/${id}/png`, { responseType: "blob" }).then((r) => r.data),
  createInvoice: (payload) => unwrap(api.post("/invoices", payload)),
  updateInvoice: (id, payload) => unwrap(api.put(`/invoices/${id}`, payload)),
  cancelInvoice: (id, reason) =>
    unwrap(api.post(`/invoices/${id}/cancel`, { reason })),
  generateBatch: (payload) =>
    unwrap(api.post("/invoices/generate-batch", payload)),
  markOverdue: () => unwrap(api.post("/invoices/mark-overdue")),

  payments: (params) => unwrap(api.get("/payments", { params })),
  createPayment: (payload) => unwrap(api.post("/payments", payload)),
  confirmPayment: (id) => unwrap(api.post(`/payments/${id}/confirm`)),
  rejectPayment: (id, reason) =>
    unwrap(api.post(`/payments/${id}/reject`, { reason })),
  downloadPaymentReceiptPdf: (id) =>
    api
      .get(`/payments/${id}/receipt/pdf`, { responseType: "blob" })
      .then((r) => r.data),

  paymentAccounts: () => unwrap(api.get("/payment-accounts")),
  createPaymentAccount: (payload) =>
    unwrap(api.post("/payment-accounts", payload)),
  updatePaymentAccount: (id, payload) =>
    unwrap(api.put(`/payment-accounts/${id}`, payload)),

  aiAnalyzeNotification: (payload) =>
    unwrap(api.post("/finance/ai/analyze", payload)),
  previewFinanceNotification: (payload) =>
    unwrap(api.post("/finance/notifications/preview", payload)),
  saveFinanceNotificationDraft: (payload) =>
    unwrap(api.post("/finance/notifications/draft", payload)),
  markFinanceNotificationReviewed: (id) =>
    unwrap(api.post(`/finance/notifications/${id}/review`)),
  sendFinanceNotification: (payload) =>
    unwrap(api.post("/finance/notifications/send", payload)),
  financeNotifications: (params) =>
    unwrap(api.get("/finance/notifications", { params })),
  financeNotificationStats: () =>
    unwrap(api.get("/finance/notifications/stats")),
  residentFinanceNotifications: (params) =>
    unwrap(api.get("/resident/notifications", { params })),
  residentFinanceNotificationDetail: (id) =>
    unwrap(api.get(`/resident/notifications/${id}`)),
};

export const utilityApi = {
  overview: (params) => unwrap(api.get("/utility-readings/overview", { params })),
  periodReadings: (params) => unwrap(api.get("/utility-readings", { params })),
  saveBatch: (payload) => unwrap(api.post("/utility-readings/batch", payload)),
  aiScan: ({ apartmentId, utilityType, billingYear, billingMonth, file }) => {
    const formData = new FormData();
    formData.append("apartmentId", String(apartmentId));
    formData.append("utilityType", utilityType);
    formData.append("billingYear", String(billingYear));
    formData.append("billingMonth", String(billingMonth));
    formData.append("file", file);
    return unwrap(
      api.post("/utility-readings/ai-scan", formData, {
        headers: { "Content-Type": "multipart/form-data" },
      }),
    );
  },
  confirmReading: (id, payload) => unwrap(api.post(`/utility-readings/${id}/confirm`, payload)),
  aiAnalyzeAnomaly: (id) => unwrap(api.post(`/utility-readings/${id}/ai-analyze-anomaly`)),
  technicianTasks: (params) => unwrap(api.get("/utility-readings/my-tasks", { params })),
  technicianSubmit: (payload) => unwrap(api.post("/utility-readings/technician-submit", payload)),
  periods: () => unwrap(api.get("/utility-readings/periods")),
  savePeriod: (payload) => unwrap(api.post("/utility-readings/periods", payload)),
  togglePeriodLock: (id, lock) =>
    unwrap(api.patch(`/utility-readings/periods/${id}/lock`, null, { params: { lock } })),
  generateInvoices: (payload) => unwrap(api.post("/utility-readings/generate-invoices", payload)),
  tariffs: () => unwrap(api.get("/utility-readings/tariffs")),
  createTariff: (payload) => unwrap(api.post("/utility-readings/tariffs", payload)),
  updateTariff: (id, payload) => unwrap(api.put(`/utility-readings/tariffs/${id}`, payload)),
  toggleTariff: (id, active) =>
    unwrap(api.patch(`/utility-readings/tariffs/${id}/status`, null, { params: { active } })),
  tariffHistory: (tariffId) =>
    unwrap(api.get("/utility-readings/tariffs/history", { params: tariffId ? { tariffId } : undefined })),
  report: (params) => unwrap(api.get("/utility-readings/report", { params })),
  exportXlsx: (params) =>
    api.get("/utility-readings/export-xlsx", { params, responseType: "blob" }).then((r) => r.data),
  myReadings: () => unwrap(api.get("/utility-readings/my")),
};

export const maintenanceApi = {
  assets: () => unwrap(api.get("/maintenance/assets")),
  createAsset: (payload) => unwrap(api.post("/maintenance/assets", payload)),
  updateAsset: (id, payload) => unwrap(api.put(`/maintenance/assets/${id}`, payload)),
  schedules: () => unwrap(api.get("/maintenance/schedules")),
  createSchedule: (payload) => unwrap(api.post("/maintenance/schedules", payload)),
  updateSchedule: (id, payload) => unwrap(api.put(`/maintenance/schedules/${id}`, payload)),
  logs: (assetId) =>
    unwrap(api.get("/maintenance/logs", { params: assetId ? { assetId } : undefined })),
  recordLog: (payload) => unwrap(api.post("/maintenance/logs", payload)),
};

export const communicationApi = {
  announcements: (params) => unwrap(api.get("/announcements", { params })),
  announcementDetail: (id) => unwrap(api.get(`/announcements/${id}`)),
  createAnnouncement: (payload) => unwrap(api.post("/announcements", payload)),
  notifications: (params) => unwrap(api.get("/notifications", { params })),
  unreadCount: () => unwrap(api.get("/notifications/unread-count")),
  markRead: (id) => unwrap(api.patch(`/notifications/${id}/read`)),
  markAllRead: () => unwrap(api.patch("/notifications/read-all")),
};

export const dashboardApi = {
  admin: () => unwrap(api.get("/dashboard/admin")),
  accountant: () => unwrap(api.get("/dashboard/accountant")),
  technician: () => unwrap(api.get("/dashboard/technician")),
  resident: () => unwrap(api.get("/dashboard/resident")),
  financialReport: (params) =>
    unwrap(api.get("/reports/financial", { params })),
  exportInvoicesCsv: (params) =>
    api
      .get("/reports/invoices/export", { params, responseType: "blob" })
      .then((r) => r.data),
  exportInvoicesXlsx: (params) =>
    api
      .get("/reports/invoices/export-xlsx", { params, responseType: "blob" })
      .then((r) => r.data),
};

export const documentsApi = {
  list: (params) => unwrap(api.get("/documents", { params })),
  upload: ({ title, category, description, contentSummary, published, file }) => {
    const formData = new FormData();
    formData.append("title", title);
    formData.append("category", category);
    if (description) formData.append("description", description);
    if (contentSummary) formData.append("contentSummary", contentSummary);
    formData.append("published", String(Boolean(published)));
    formData.append("file", file);
    return unwrap(
      api.post("/documents", formData, {
        headers: { "Content-Type": "multipart/form-data" },
      }),
    );
  },
  downloadBlob: (id) =>
    api.get(`/documents/${id}/download`, { responseType: "blob" }),
  remove: (id) => unwrap(api.delete(`/documents/${id}`)),
};

export const filesApi = {
  uploadImage: (file) => {
    const formData = new FormData();
    formData.append("file", file);
    return unwrap(
      api.post("/files/upload", formData, {
        headers: { "Content-Type": "multipart/form-data" },
      }),
    );
  },
};

export const residencyApi = {
  apartmentDirectory: () => unwrap(api.get("/apartments/directory")),
  lookupApartmentByCode: (code, floorNumber) =>
    unwrap(
      api.get("/apartments/lookup", {
        params: floorNumber ? { code, floorNumber } : { code },
      }),
    ),
  lookupApartmentByLocation: (buildingId, floorNumber, apartmentNumber) =>
    unwrap(
      api.get("/apartments/lookup-by-location", {
        params: { buildingId, floorNumber, apartmentNumber },
      }),
    ),
  myApartmentsOverview: () => unwrap(api.get("/residents/me/apartments")),

  submitRequest: (payload) => unwrap(api.post("/residency-requests", payload)),
  myRequests: () => unwrap(api.get("/residency-requests/my")),
  getRequest: (id) => unwrap(api.get(`/residency-requests/${id}`)),
  resubmitRequest: (id, payload) =>
    unwrap(api.put(`/residency-requests/${id}/resubmit`, payload)),
  cancelRequest: (id) => unwrap(api.post(`/residency-requests/${id}/cancel`)),
  uploadDocument: (requestId, documentType, file) => {
    const formData = new FormData();
    formData.append("documentType", documentType);
    formData.append("file", file);
    return unwrap(
      api.post(`/residency-requests/${requestId}/documents`, formData, {
        headers: { "Content-Type": "multipart/form-data" },
      }),
    );
  },
  downloadDocumentBlob: (docId) =>
    api.get(`/residency-documents/${docId}/download`, { responseType: "blob" }),

  myInvitations: () => unwrap(api.get("/residents/me/invitations")),
  createInvitation: (payload) =>
    unwrap(api.post("/residents/me/invitations", payload)),
  acceptInvitation: (id) =>
    unwrap(api.post(`/residents/me/invitations/${id}/accept`)),
  cancelInvitation: (id) =>
    unwrap(api.post(`/residents/me/invitations/${id}/cancel`)),

  managerRequests: (params) =>
    unwrap(api.get("/manager/residency-requests", { params })),
  managerRequestDetail: (id) =>
    unwrap(api.get(`/manager/residency-requests/${id}`)),
  createOfflineRequest: (payload) =>
    unwrap(api.post("/manager/residency-requests/offline", payload)),
  approveRequest: (id) =>
    unwrap(api.post(`/manager/residency-requests/${id}/approve`)),
  requestMoreInfo: (id, reason) =>
    unwrap(
      api.post(`/manager/residency-requests/${id}/request-more-info`, { reason }),
    ),
  rejectRequest: (id, rejectionReason) =>
    unwrap(
      api.post(`/manager/residency-requests/${id}/reject`, { rejectionReason }),
    ),
  expireOverdueTenancies: () =>
    unwrap(api.post("/manager/tenancies/expire-overdue")),
  renewTenancy: (residencyId, payload) =>
    unwrap(api.post(`/manager/tenancies/${residencyId}/renew`, payload)),
  endOwnership: (ownerId, payload) =>
    unwrap(api.post(`/manager/ownerships/${ownerId}/end`, payload)),
};

export const contractsApi = {
  list: (params) => unwrap(api.get("/contracts", { params })),
  myContracts: () => unwrap(api.get("/contracts/my")),
  alertsSummary: () => unwrap(api.get("/contracts/alerts-summary")),
  get: (id) => unwrap(api.get(`/contracts/${id}`)),
  create: (payload) => unwrap(api.post("/contracts", payload)),
  update: (id, payload) => unwrap(api.put(`/contracts/${id}`, payload)),
  uploadDocument: (id, file) => {
    const formData = new FormData();
    formData.append("file", file);
    return unwrap(
      api.post(`/contracts/${id}/document`, formData, {
        headers: { "Content-Type": "multipart/form-data" },
      }),
    );
  },
  downloadDocumentBlob: (id, attachment = false) =>
    api.get(`/contracts/${id}/document/download`, {
      params: { attachment },
      responseType: "blob",
    }),
  verify: (id, payload) => unwrap(api.post(`/contracts/${id}/verify`, payload || {})),
  reject: (id, reason) => unwrap(api.post(`/contracts/${id}/reject`, { reason })),
  requestMoreInfo: (id, reason) =>
    unwrap(api.post(`/contracts/${id}/request-more-info`, { reason })),
  extend: (id, payload) => unwrap(api.post(`/contracts/${id}/extend`, payload)),
  terminate: (id, reason) => unwrap(api.post(`/contracts/${id}/terminate`, { reason })),
};

export const googleSheetsApi = {
  overview: () => unwrap(api.get("/integrations/google-sheets/overview")),
  updateConfig: (payload) => unwrap(api.put("/integrations/google-sheets/config", payload)),
  testConnection: () => unwrap(api.post("/integrations/google-sheets/test-connection")),
  inspect: () => unwrap(api.get("/integrations/google-sheets/inspect")),
  ensureTabs: () => unwrap(api.post("/integrations/google-sheets/ensure-tabs")),
  sync: (payload) => unwrap(api.post("/integrations/google-sheets/sync", payload || {})),
  retryFailed: () => unwrap(api.post("/integrations/google-sheets/retry-failed")),
  previewImport: (moduleName) =>
    unwrap(api.post("/integrations/google-sheets/import/preview", { moduleName })),
  applyImport: (moduleName) =>
    unwrap(api.post("/integrations/google-sheets/import/apply", { moduleName })),
  conflicts: () => unwrap(api.get("/integrations/google-sheets/conflicts")),
  resolveConflict: (id, payload) =>
    unwrap(api.post(`/integrations/google-sheets/conflicts/${id}/resolve`, payload)),
  logs: (params) => unwrap(api.get("/integrations/google-sheets/logs", { params })),
};

export const chatApi = {
  rooms: (keyword) =>
    unwrap(api.get("/chat/rooms", { params: keyword ? { keyword } : undefined })),
  room: (roomId) => unwrap(api.get(`/chat/rooms/${roomId}`)),
  updateRoom: (roomId, payload) => unwrap(api.patch(`/chat/rooms/${roomId}`, payload)),
  updateRoomAvatar: (roomId, file) => {
    const formData = new FormData();
    formData.append("file", file);
    return unwrap(
      api.post(`/chat/rooms/${roomId}/avatar`, formData, {
        headers: { "Content-Type": "multipart/form-data" },
      }),
    );
  },
  muteRoom: (roomId, muted) =>
    unwrap(api.patch(`/chat/rooms/${roomId}/mute`, { muted })),
  members: (roomId) => unwrap(api.get(`/chat/rooms/${roomId}/members`)),
  bannedMembers: (roomId) => unwrap(api.get(`/chat/rooms/${roomId}/banned`)),
  users: (keyword) =>
    unwrap(api.get("/chat/users", { params: keyword ? { keyword } : undefined })),
  blockedUsers: () => unwrap(api.get("/chat/blocks")),
  blockUser: (targetUserId, reason) =>
    unwrap(api.post(`/chat/users/${targetUserId}/block`, reason ? { reason } : {})),
  unblockUser: (targetUserId) =>
    unwrap(api.delete(`/chat/users/${targetUserId}/block`)),
  createDirect: (targetUserId) =>
    unwrap(api.post("/chat/rooms/direct", { targetUserId })),
  createGroup: (payload) => unwrap(api.post("/chat/rooms/groups", payload)),
  addMembers: (roomId, userIds) =>
    unwrap(api.post(`/chat/rooms/${roomId}/members`, { userIds })),
  updateMemberRole: (roomId, userId, memberRole) =>
    unwrap(api.patch(`/chat/rooms/${roomId}/members/${userId}/role`, { memberRole })),
  removeMember: (roomId, userId) =>
    unwrap(api.delete(`/chat/rooms/${roomId}/members/${userId}`)),
  banMember: (roomId, userId, reason) =>
    unwrap(api.post(`/chat/rooms/${roomId}/members/${userId}/ban`, reason ? { reason } : {})),
  unbanMember: (roomId, userId) =>
    unwrap(api.post(`/chat/rooms/${roomId}/members/${userId}/unban`)),
  restrictMember: (roomId, userId, reason) =>
    unwrap(api.post(`/chat/rooms/${roomId}/members/${userId}/restrict`, reason ? { reason } : {})),
  unrestrictMember: (roomId, userId) =>
    unwrap(api.post(`/chat/rooms/${roomId}/members/${userId}/unrestrict`)),
  leaveGroup: (roomId) => unwrap(api.post(`/chat/rooms/${roomId}/leave`)),
  messages: (roomId, params) =>
    unwrap(api.get(`/chat/rooms/${roomId}/messages`, { params })),
  sendMessage: (roomId, payload) =>
    unwrap(api.post(`/chat/rooms/${roomId}/messages`, payload)),
  sendMultipartMessage: (roomId, { content, replyToMessageId, clientMessageId, files = [] }) => {
    const formData = new FormData();
    if (content) formData.append("content", content);
    if (replyToMessageId) formData.append("replyToMessageId", String(replyToMessageId));
    if (clientMessageId) formData.append("clientMessageId", clientMessageId);
    files.forEach((f) => formData.append("files", f));
    return unwrap(
      api.post(`/chat/rooms/${roomId}/messages/multipart`, formData, {
        headers: { "Content-Type": "multipart/form-data" },
      }),
    );
  },
  editMessage: (roomId, messageId, content) =>
    unwrap(api.put(`/chat/rooms/${roomId}/messages/${messageId}`, { content })),
  deleteMessage: (roomId, messageId) =>
    unwrap(api.delete(`/chat/rooms/${roomId}/messages/${messageId}`)),
  markRead: (roomId, lastReadMessageId) =>
    unwrap(api.post(`/chat/rooms/${roomId}/read`, { lastReadMessageId })),
  markUnread: (roomId, lastReadMessageId) =>
    unwrap(api.post(`/chat/rooms/${roomId}/unread`, lastReadMessageId ? { lastReadMessageId } : {})),
  recallMessage: (roomId, messageId) =>
    unwrap(api.post(`/chat/rooms/${roomId}/messages/${messageId}/recall`)),
  pinnedMessages: (roomId) => unwrap(api.get(`/chat/rooms/${roomId}/pins`)),
  pinMessage: (roomId, messageId) =>
    unwrap(api.post(`/chat/rooms/${roomId}/messages/${messageId}/pin`)),
  unpinMessage: (roomId, messageId) =>
    unwrap(api.delete(`/chat/rooms/${roomId}/messages/${messageId}/pin`)),
  downloadAttachmentBlob: (attachmentId) =>
    api.get(`/chat/attachments/${attachmentId}/download`, {
      responseType: "blob",
    }),
};

export const hvacApi = {
  // Equipment
  listEquipment: (params) => unwrap(api.get("/equipment", { params })),
  getEquipmentDetail: (id) => unwrap(api.get(`/equipment/${id}`)),
  createEquipment: (payload) => unwrap(api.post("/equipment", payload)),
  updateEquipment: (id, payload) => unwrap(api.put(`/equipment/${id}`, payload)),
  updateEquipmentStatus: (id, payload) => unwrap(api.patch(`/equipment/${id}/status`, payload)),
  deleteEquipment: (id) => unwrap(api.delete(`/equipment/${id}`)),

  // Dashboard, Monitoring & Config
  dashboard: (limit = 24, period = "DAY") =>
    unwrap(api.get("/hvac/dashboard", { params: { limit, period } })),
  managerAnalytics: (period = "DAY") =>
    unwrap(api.get("/hvac/analytics/overview", { params: { period } })),
  currentState: () => unwrap(api.get("/hvac/current-state")),
  sensorData: (params) => unwrap(api.get("/hvac/sensor-data", { params })),
  operationHistory: (params) => unwrap(api.get("/hvac/history", { params })),
  configuration: () => unwrap(api.get("/hvac/configuration")),
  updateConfiguration: (payload) => unwrap(api.put("/hvac/configuration", payload)),

  // Schedules
  schedules: () => unwrap(api.get("/hvac/schedules")),
  createSchedule: (payload) => unwrap(api.post("/hvac/schedules", payload)),
  updateSchedule: (id, payload) => unwrap(api.put(`/hvac/schedules/${id}`, payload)),
  deleteSchedule: (id) => unwrap(api.delete(`/hvac/schedules/${id}`)),

  // Simulation
  startSimulation: () => unwrap(api.post("/hvac/simulation/start")),
  stopSimulation: () => unwrap(api.post("/hvac/simulation/stop")),
  stepSimulation: () => unwrap(api.post("/hvac/simulation/step")),
  resetSimulation: () => unwrap(api.post("/hvac/simulation/reset")),
  updateSpeed: (speed) => unwrap(api.put("/hvac/simulation/speed", { speed })),
  updateScenario: (scenario) => unwrap(api.put("/hvac/simulation/scenario", { scenario })),

  // AI Smart HVAC
  analyzeAi: () => unwrap(api.post("/hvac/ai/analyze")),
  recommendAi: () => unwrap(api.post("/hvac/ai/recommend")),
  applyAi: (recommendationId) =>
    unwrap(api.post("/hvac/ai/apply", recommendationId ? { recommendationId } : {})),
  updateAiMode: (controlMode) => unwrap(api.put("/hvac/ai/mode", { controlMode })),
  aiHistory: (params) => unwrap(api.get("/hvac/ai/history", { params })),
  anomalies: (params) => unwrap(api.get("/hvac/ai/anomalies", { params })),
  updateAnomalyStatus: (id, status) =>
    unwrap(api.patch(`/hvac/ai/anomalies/${id}/status`, { status })),

  // Maintenance
  maintenancePlans: (params) => unwrap(api.get("/hvac/maintenance", { params })),
  maintenanceAlerts: () => unwrap(api.get("/hvac/maintenance/alerts")),
  createMaintenancePlan: (payload) => unwrap(api.post("/hvac/maintenance", payload)),
  updateMaintenancePlan: (id, payload) => unwrap(api.put(`/hvac/maintenance/${id}`, payload)),
  cancelMaintenancePlan: (id) => unwrap(api.delete(`/hvac/maintenance/${id}`)),
  maintenanceHistory: (params) => unwrap(api.get("/hvac/maintenance/history", { params })),
  recordMaintenanceResult: (payload) => unwrap(api.post("/hvac/maintenance/history", payload)),
};

export const inspectionApi = {
  list: (params) => unwrap(api.get("/inspections", { params })),
  statistics: () => unwrap(api.get("/inspections/statistics")),
  detail: (id) => unwrap(api.get(`/inspections/${id}`)),
  create: (payload) => unwrap(api.post("/inspections", payload)),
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
      .get(`/inspections/${id}/acceptance-record/pdf`, { responseType: "blob" })
      .then((r) => r.data),
  approve: (id, note) => unwrap(api.post(`/inspections/${id}/approve`, { note })),
  reject: (id, note) => unwrap(api.post(`/inspections/${id}/reject`, { note })),
  requestRework: (id, reason) =>
    unwrap(api.post(`/inspections/${id}/request-rework`, { reason })),
  history: (id) => unwrap(api.get(`/inspections/${id}/history`)),
};

export const workforceApi = {
  teamOverview: () => unwrap(api.get("/technicians/team-overview")),
  teams: () => unwrap(api.get("/technicians/teams")),
  updateProfile: (id, payload) =>
    unwrap(api.put(`/technicians/${id}/profile`, payload)),
  recommend: (payload) => unwrap(api.post("/technicians/recommend", payload)),
  assignWorkOrder: (payload) =>
    unwrap(api.post("/technicians/assign-work-order", payload)),
  assignmentLogs: (complaintId) =>
    unwrap(api.get(`/technicians/work-orders/${complaintId}/logs`)),
  kanban: (technicianId) =>
    unwrap(
      api.get("/technicians/kanban", {
        params: technicianId ? { technicianId } : undefined,
      }),
    ),
  updateKanbanStage: (sourceType, sourceId, payload) =>
    unwrap(api.patch(`/technicians/kanban/${sourceType}/${sourceId}/stage`, payload)),
};
