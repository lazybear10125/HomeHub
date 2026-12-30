import { api, unwrap } from './client';

export const residencyApi = {
  apartmentDirectory: () => unwrap(api.get('/apartments/directory')),
  lookupApartmentByCode: (code, floorNumber) =>
    unwrap(
      api.get('/apartments/lookup', {
        params: floorNumber ? { code, floorNumber } : { code },
      }),
    ),
  lookupApartmentByLocation: (buildingId, floorNumber, apartmentNumber) =>
    unwrap(
      api.get('/apartments/lookup-by-location', {
        params: { buildingId, floorNumber, apartmentNumber },
      }),
    ),
  myApartmentsOverview: () => unwrap(api.get('/residents/me/apartments')),

  submitRequest: (payload) => unwrap(api.post('/residency-requests', payload)),
  myRequests: () => unwrap(api.get('/residency-requests/my')),
  getRequest: (id) => unwrap(api.get(`/residency-requests/${id}`)),
  resubmitRequest: (id, payload) => unwrap(api.put(`/residency-requests/${id}/resubmit`, payload)),
  cancelRequest: (id) => unwrap(api.post(`/residency-requests/${id}/cancel`)),
  uploadDocument: (requestId, documentType, file) => {
    const formData = new FormData();
    formData.append('documentType', documentType);
    formData.append('file', file);
    return unwrap(
      api.post(`/residency-requests/${requestId}/documents`, formData, {
        headers: { 'Content-Type': 'multipart/form-data' },
      }),
    );
  },
  downloadDocumentBlob: (docId) =>
    api.get(`/residency-documents/${docId}/download`, { responseType: 'blob' }),

  myInvitations: () => unwrap(api.get('/residents/me/invitations')),
  createInvitation: (payload) => unwrap(api.post('/residents/me/invitations', payload)),
  acceptInvitation: (id) => unwrap(api.post(`/residents/me/invitations/${id}/accept`)),
  cancelInvitation: (id) => unwrap(api.post(`/residents/me/invitations/${id}/cancel`)),

  managerRequests: (params) => unwrap(api.get('/manager/residency-requests', { params })),
  managerRequestDetail: (id) => unwrap(api.get(`/manager/residency-requests/${id}`)),
  createOfflineRequest: (payload) =>
    unwrap(api.post('/manager/residency-requests/offline', payload)),
  approveRequest: (id) => unwrap(api.post(`/manager/residency-requests/${id}/approve`)),
  requestMoreInfo: (id, reason) =>
    unwrap(api.post(`/manager/residency-requests/${id}/request-more-info`, { reason })),
  rejectRequest: (id, rejectionReason) =>
    unwrap(api.post(`/manager/residency-requests/${id}/reject`, { rejectionReason })),
  expireOverdueTenancies: () => unwrap(api.post('/manager/tenancies/expire-overdue')),
  renewTenancy: (residencyId, payload) =>
    unwrap(api.post(`/manager/tenancies/${residencyId}/renew`, payload)),
  endOwnership: (ownerId, payload) =>
    unwrap(api.post(`/manager/ownerships/${ownerId}/end`, payload)),
};
