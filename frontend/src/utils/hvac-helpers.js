export const HVAC_EQUIPMENT_TYPE_LABELS = {
  CHILLER: 'Chiller trung tâm',
  AHU: 'AHU (Xử lý không khí)',
  FCU: 'FCU (Dàn lạnh cục bộ)',
  COOLING_TOWER: 'Tháp giải nhiệt',
  CHILLED_WATER_PUMP: 'Bơm nước lạnh',
  SENSOR: 'Cảm biến môi trường',
};

export const HVAC_OPERATING_STATUS_META = {
  RUNNING: { label: 'Đang chạy', variant: 'success' },
  STOPPED: { label: 'Đã dừng', variant: 'neutral' },
  MAINTENANCE: { label: 'Đang bảo trì', variant: 'info' },
  WARNING: { label: 'Cảnh báo', variant: 'warning' },
  FAULT: { label: 'Lỗi mô phỏng', variant: 'danger' },
};

export const HVAC_SCENARIO_LABELS = {
  NORMAL_OPERATION: 'Vận hành bình thường',
  HIGH_OCCUPANCY: 'Đông người (Giờ cao điểm)',
  HOT_WEATHER: 'Thời tiết nắng nóng',
  HIGH_HUMIDITY: 'Độ ẩm không khí cao',
  POOR_AIR_QUALITY: 'Chất lượng không khí kém (CO2 cao)',
  EQUIPMENT_FAULT: 'Sự cố thiết bị mô phỏng',
};

export const HVAC_OPERATING_MODE_LABELS = {
  COOLING: 'Làm lạnh (COOLING)',
  HEATING: 'Sưởi ấm (HEATING)',
  AUTO: 'Tự động (AUTO)',
  FAN_ONLY: 'Chỉ chạy quạt (FAN_ONLY)',
  OFF: 'Tắt (OFF)',
};

export const HVAC_LEVEL_LABELS = {
  LOW: 'Thấp',
  MEDIUM: 'Trung bình',
  HIGH: 'Cao',
  AUTO: 'Tự động',
};

export const HVAC_CONTROL_MODE_META = {
  MANUAL: { label: 'Thủ công (MANUAL)', variant: 'neutral' },
  AI_ASSISTED: { label: 'AI Hỗ trợ (AI_ASSISTED)', variant: 'info' },
  AI_AUTOMATIC: { label: 'AI Tự động (AI_AUTOMATIC)', variant: 'success' },
};

export const HVAC_DECISION_SOURCE_LABELS = {
  CONTROL_MODE: 'Chế độ điều khiển',
  SIMULATION_STOP: 'Dừng mô phỏng',
  SIMULATION_START: 'Bắt đầu mô phỏng',
  SIMULATION_RESET: 'Đặt lại mô phỏng',
  SIMULATION_STEP: 'Chạy bước mô phỏng',
  SCENARIO_CHANGE: 'Đổi kịch bản mô phỏng',
  SPEED_CHANGE: 'Đổi tốc độ mô phỏng',
  CONFIG_UPDATE: 'Cập nhật cấu hình',
  AI_ANALYZE: 'AI Phân tích',
  AI_RECOMMEND: 'AI Đề xuất',
  AI_APPLY: 'Áp dụng đề xuất AI',
  AI_AUTOMATIC: 'AI Tự động',
  AI_ASSISTED: 'AI Hỗ trợ',
  SAFETY_GUARD: 'Bảo vệ an toàn',
  SCHEDULE: 'Lịch vận hành',
  MANUAL: 'Thủ công',
};

export const HVAC_ANOMALY_TYPE_LABELS = {
  HIGH_CO2_PEAK: 'CO2 vượt ngưỡng cao',
  ENERGY_SPIKE_WARNING: 'Tiêu thụ điện tăng đột biến',
  FILTER_PRESSURE_DROP: 'Chênh áp lọc gió bất thường',
  HIGH_TEMPERATURE: 'Nhiệt độ vượt ngưỡng',
  HIGH_HUMIDITY: 'Độ ẩm vượt ngưỡng',
  INEFFICIENT_COOLING: 'Làm lạnh kém hiệu quả',
  EQUIPMENT_FAULT: 'Lỗi thiết bị mô phỏng',
  MAINTENANCE_DUE: 'Sắp đến hạn bảo trì',
};

export const HVAC_MAINTENANCE_TYPE_LABELS = {
  PREVENTIVE: 'Bảo trì định kỳ',
  CORRECTIVE: 'Sửa chữa khắc phục',
  INSPECTION: 'Kiểm tra / Đo kiểm',
};

export const HVAC_MAINTENANCE_STATUS_META = {
  PLANNED: { label: 'Đã lên kế hoạch', variant: 'info' },
  IN_PROGRESS: { label: 'Đang thực hiện', variant: 'warning' },
  COMPLETED: { label: 'Hoàn thành', variant: 'success' },
  CANCELLED: { label: 'Đã hủy', variant: 'neutral' },
};

export const HVAC_ANOMALY_SEVERITY_META = {
  LOW: { label: 'Thấp', variant: 'neutral' },
  MEDIUM: { label: 'Trung bình', variant: 'warning' },
  HIGH: { label: 'Cao', variant: 'danger' },
  CRITICAL: { label: 'Nghiêm trọng', variant: 'danger' },
};

export const HVAC_ANOMALY_STATUS_META = {
  OPEN: { label: 'Đang mở', variant: 'danger' },
  ACKNOWLEDGED: { label: 'Đã tiếp nhận', variant: 'warning' },
  RESOLVED: { label: 'Đã xử lý', variant: 'success' },
};

export const HVAC_RECOMMENDATION_STATUS_META = {
  PENDING: { label: 'Chờ xác nhận', variant: 'warning' },
  APPLIED: { label: 'Đã áp dụng', variant: 'success' },
  REJECTED: { label: 'Từ chối', variant: 'neutral' },
  INVALID: { label: 'Vi phạm Safety Rules', variant: 'danger' },
  EXPIRED: { label: 'Hết hiệu lực', variant: 'neutral' },
};

export const HVAC_DAY_OF_WEEK_LABELS = {
  ALL: 'Mọi ngày',
  WEEKDAYS: 'Thứ 2 – Thứ 6',
  WEEKENDS: 'Thứ 7 – Chủ nhật',
  MON: 'Thứ 2',
  TUE: 'Thứ 3',
  WED: 'Thứ 4',
  THU: 'Thứ 5',
  FRI: 'Thứ 6',
  SAT: 'Thứ 7',
  SUN: 'Chủ nhật',
};

export function formatShortTime(isoStr) {
  if (!isoStr) return '';
  const d = new Date(isoStr);
  if (Number.isNaN(d.getTime())) return String(isoStr);
  return d.toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit', second: '2-digit' });
}
