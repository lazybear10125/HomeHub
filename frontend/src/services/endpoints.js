import api from "./api";

const unwrap = (promise) => promise.then((res) => res.data.data);

export const authApi = {
  login: (payload) => unwrap(api.post("/auth/login", payload)),
  register: (payload) => unwrap(api.post("/auth/register", payload)),
  forgotPassword: (payload) =>
    unwrap(api.post("/auth/forgot-password", payload)),
  resetPassword: (payload) =>
    unwrap(api.post("/auth/reset-password", payload)),
  refresh: () => unwrap(api.post("/auth/refresh", {})),
  logout: () => unwrap(api.post("/auth/logout", {})),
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
  roles: () => unwrap(api.get("/roles")),
  technicians: () => unwrap(api.get("/users/technicians")),
  activityLogs: (params) => unwrap(api.get("/activity-logs", { params })),
  settings: () => unwrap(api.get("/settings")),
  updateSetting: (key, settingValue) =>
    unwrap(api.put(`/settings/${key}`, { settingValue })),
};

export const buildingApi = {
  buildings: () => unwrap(api.get("/buildings")),
  createBuilding: (payload) => unwrap(api.post("/buildings", payload)),
  updateBuilding: (id, payload) => unwrap(api.put(`/buildings/${id}`, payload)),

  floors: (params) => unwrap(api.get("/floors", { params })),
  createFloor: (payload) => unwrap(api.post("/floors", payload)),
  updateFloor: (id, payload) => unwrap(api.put(`/floors/${id}`, payload)),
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
  addComment: (payload) => unwrap(api.post("/complaint-comments", payload)),
  submitRating: (payload) => unwrap(api.post("/complaint-ratings", payload)),
};

export const financeApi = {
  fees: (onlyActive = false) =>
    unwrap(api.get("/fees", { params: { onlyActive } })),
  createFee: (payload) => unwrap(api.post("/fees", payload)),
  updateFee: (id, payload) => unwrap(api.put(`/fees/${id}`, payload)),

  invoices: (params) => unwrap(api.get("/invoices", { params })),
  myInvoices: () => unwrap(api.get("/invoices/my")),
  getInvoice: (id) => unwrap(api.get(`/invoices/${id}`)),
  createInvoice: (payload) => unwrap(api.post("/invoices", payload)),
  generateBatch: (payload) =>
    unwrap(api.post("/invoices/generate-batch", payload)),
  markOverdue: () => unwrap(api.post("/invoices/mark-overdue")),

  payments: (params) => unwrap(api.get("/payments", { params })),
  createPayment: (payload) => unwrap(api.post("/payments", payload)),
  confirmPayment: (id) => unwrap(api.post(`/payments/${id}/confirm`)),
  rejectPayment: (id, reason) =>
    unwrap(api.post(`/payments/${id}/reject`, { reason })),

  paymentAccounts: () => unwrap(api.get("/payment-accounts")),
  createPaymentAccount: (payload) =>
    unwrap(api.post("/payment-accounts", payload)),
  updatePaymentAccount: (id, payload) =>
    unwrap(api.put(`/payment-accounts/${id}`, payload)),
};

export const communicationApi = {
  announcements: (params) => unwrap(api.get("/announcements", { params })),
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
  financialReport: () => unwrap(api.get("/reports/financial")),
  exportInvoicesCsv: (params) =>
    api
      .get("/reports/invoices/export", { params, responseType: "blob" })
      .then((r) => r.data),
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
