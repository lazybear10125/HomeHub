import { api, unwrap } from './client';

export const hvacApi = {
  // Equipment
  listEquipment: (params) => unwrap(api.get('/equipment', { params })),
  getEquipmentDetail: (id) => unwrap(api.get(`/equipment/${id}`)),
  createEquipment: (payload) => unwrap(api.post('/equipment', payload)),
  updateEquipment: (id, payload) => unwrap(api.put(`/equipment/${id}`, payload)),
  updateEquipmentStatus: (id, payload) => unwrap(api.patch(`/equipment/${id}/status`, payload)),
  deleteEquipment: (id) => unwrap(api.delete(`/equipment/${id}`)),

  // Dashboard, Monitoring & Config
  dashboard: (limit = 24, period = 'DAY') =>
    unwrap(api.get('/hvac/dashboard', { params: { limit, period } })),
  managerAnalytics: (period = 'DAY') =>
    unwrap(api.get('/hvac/analytics/overview', { params: { period } })),
  currentState: () => unwrap(api.get('/hvac/current-state')),
  sensorData: (params) => unwrap(api.get('/hvac/sensor-data', { params })),
  operationHistory: (params) => unwrap(api.get('/hvac/history', { params })),
  configuration: () => unwrap(api.get('/hvac/configuration')),
  updateConfiguration: (payload) => unwrap(api.put('/hvac/configuration', payload)),

  // Schedules
  schedules: () => unwrap(api.get('/hvac/schedules')),
  createSchedule: (payload) => unwrap(api.post('/hvac/schedules', payload)),
  updateSchedule: (id, payload) => unwrap(api.put(`/hvac/schedules/${id}`, payload)),
  deleteSchedule: (id) => unwrap(api.delete(`/hvac/schedules/${id}`)),

  // Simulation
  startSimulation: () => unwrap(api.post('/hvac/simulation/start')),
  stopSimulation: () => unwrap(api.post('/hvac/simulation/stop')),
  stepSimulation: () => unwrap(api.post('/hvac/simulation/step')),
  resetSimulation: () => unwrap(api.post('/hvac/simulation/reset')),
  updateSpeed: (speed) => unwrap(api.put('/hvac/simulation/speed', { speed })),
  updateScenario: (scenario) => unwrap(api.put('/hvac/simulation/scenario', { scenario })),

  // AI Smart HVAC
  analyzeAi: () => unwrap(api.post('/hvac/ai/analyze')),
  recommendAi: () => unwrap(api.post('/hvac/ai/recommend')),
  applyAi: (recommendationId) =>
    unwrap(api.post('/hvac/ai/apply', recommendationId ? { recommendationId } : {})),
  updateAiMode: (controlMode) => unwrap(api.put('/hvac/ai/mode', { controlMode })),
  aiHistory: (params) => unwrap(api.get('/hvac/ai/history', { params })),
  anomalies: (params) => unwrap(api.get('/hvac/ai/anomalies', { params })),
  updateAnomalyStatus: (id, status) =>
    unwrap(api.patch(`/hvac/ai/anomalies/${id}/status`, { status })),

  // Maintenance
  maintenancePlans: (params) => unwrap(api.get('/hvac/maintenance', { params })),
  maintenanceAlerts: () => unwrap(api.get('/hvac/maintenance/alerts')),
  createMaintenancePlan: (payload) => unwrap(api.post('/hvac/maintenance', payload)),
  updateMaintenancePlan: (id, payload) => unwrap(api.put(`/hvac/maintenance/${id}`, payload)),
  cancelMaintenancePlan: (id) => unwrap(api.delete(`/hvac/maintenance/${id}`)),
  maintenanceHistory: (params) => unwrap(api.get('/hvac/maintenance/history', { params })),
  recordMaintenanceResult: (payload) => unwrap(api.post('/hvac/maintenance/history', payload)),
};
