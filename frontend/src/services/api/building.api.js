import { api, unwrap } from './client';

export const buildingApi = {
  buildings: () => unwrap(api.get('/buildings')),
  createBuilding: (payload) => unwrap(api.post('/buildings', payload)),
  updateBuilding: (id, payload) => unwrap(api.put(`/buildings/${id}`, payload)),
  deleteBuilding: (id) => unwrap(api.delete(`/buildings/${id}`)),

  floors: (params) => unwrap(api.get('/floors', { params })),
  createFloor: (payload) => unwrap(api.post('/floors', payload)),
  updateFloor: (id, payload) => unwrap(api.put(`/floors/${id}`, payload)),
  deleteFloor: (id) => unwrap(api.delete(`/floors/${id}`)),
  floorApartments: (id) => unwrap(api.get(`/floors/${id}/apartments`)),

  apartments: (params) => unwrap(api.get('/apartments', { params })),
  myApartments: () => unwrap(api.get('/apartments/my')),
  getApartment: (id) => unwrap(api.get(`/apartments/${id}`)),
  createApartment: (payload) => unwrap(api.post('/apartments', payload)),
  updateApartment: (id, payload) => unwrap(api.put(`/apartments/${id}`, payload)),
  deleteApartment: (id) => unwrap(api.delete(`/apartments/${id}`)),

  residents: (params) => unwrap(api.get('/residents', { params })),
  myResidentProfile: () => unwrap(api.get('/residents/me')),
  getResident: (id) => unwrap(api.get(`/residents/${id}`)),
  createResident: (payload) => unwrap(api.post('/residents', payload)),
  updateResident: (id, payload) => unwrap(api.put(`/residents/${id}`, payload)),
  previewDeactivateResident: (id) => unwrap(api.get(`/residents/${id}/deactivation-preview`)),
  deactivateResident: (id) => unwrap(api.post(`/residents/${id}/deactivate`)),
  sendResidentActivation: (id) => unwrap(api.post(`/residents/${id}/send-activation`)),
  assignResident: (payload) => unwrap(api.post('/residents/assign', payload)),
  endResidency: (residencyId, payload) =>
    unwrap(api.post(`/residents/residencies/${residencyId}/end`, payload)),
  moveApartment: (residencyId, payload) =>
    unwrap(api.post(`/residents/residencies/${residencyId}/move`, payload)),
};

export const vehiclesApi = {
  list: (params) => unwrap(api.get('/vehicles', { params })),
  myVehicles: () => unwrap(api.get('/vehicles/my')),
  register: (payload) => unwrap(api.post('/vehicles', payload)),
  update: (id, payload) => unwrap(api.put(`/vehicles/${id}`, payload)),
  deactivate: (id) => unwrap(api.delete(`/vehicles/${id}`)),
};
