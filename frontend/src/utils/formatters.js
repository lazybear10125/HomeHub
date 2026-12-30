import { getApiBaseUrl } from '../services/api.js';

export const DEFAULT_QR_TEMPLATE_URL = '/img/QR.jpg';

export function resolveMediaUrl(url) {
  if (!url) return '';
  const trimmed = String(url).trim();
  if (/^(https?:|data:|blob:)/i.test(trimmed)) {
    return trimmed;
  }
  if (/^\/(img|assets)\//i.test(trimmed) || /^\/(favicon\.svg|logo-homehub\.svg)$/i.test(trimmed)) {
    return trimmed;
  }
  const rawApiBase = getApiBaseUrl();
  if (/^https?:/i.test(rawApiBase)) {
    const backendOrigin = rawApiBase.replace(/\/api$/i, '');
    return trimmed.startsWith('/') ? `${backendOrigin}${trimmed}` : `${backendOrigin}/${trimmed}`;
  }
  return trimmed;
}

export function resolveQrTemplateUrl(qrTemplateUrl) {
  const raw = String(qrTemplateUrl || '').trim();
  if (!raw || raw === './src/img/QR.jpg' || raw === '/src/img/QR.jpg') {
    return DEFAULT_QR_TEMPLATE_URL;
  }
  return resolveMediaUrl(raw);
}

export function buildPaymentQrUrl(qrTemplateUrl, amount, transferContent) {
  const base = resolveQrTemplateUrl(qrTemplateUrl);
  const separator = base.includes('?') ? '&' : '?';
  const safeAmount = Math.round(Number(amount) || 0);
  const safeInfo = encodeURIComponent(transferContent || '');
  return `${base}${separator}amount=${safeAmount}&addInfo=${safeInfo}`;
}

export function formatCurrency(amount) {
  if (amount === null || amount === undefined || Number.isNaN(Number(amount))) {
    return '0 ₫';
  }
  return new Intl.NumberFormat('vi-VN', {
    style: 'currency',
    currency: 'VND',
    maximumFractionDigits: 0,
  }).format(Number(amount));
}

export function formatCompactVnd(amount) {
  const num = Number(amount);
  if (!Number.isFinite(num)) return '0';
  const abs = Math.abs(num);
  const sign = num < 0 ? '-' : '';
  if (abs >= 1_000_000_000) {
    return `${sign}${(abs / 1_000_000_000).toFixed(1).replace(/\.0$/, '')} tỷ`;
  }
  if (abs >= 1_000_000) {
    return `${sign}${(abs / 1_000_000).toFixed(1).replace(/\.0$/, '')} tr`;
  }
  if (abs >= 1_000) {
    return `${sign}${Math.round(abs / 1_000)}k`;
  }
  return `${sign}${Math.round(abs)}`;
}

export function formatDate(value) {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return String(value);
  return date.toLocaleDateString('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh' });
}

export function formatDateTime(value) {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return String(value);
  return date.toLocaleString('vi-VN', {
    timeZone: 'Asia/Ho_Chi_Minh',
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export function isNetworkConnectionError(error) {
  if (!error) return false;
  if (error.response) return false;
  if (typeof navigator !== 'undefined' && navigator.onLine === false) return true;
  const code = String(error.code || '').toUpperCase();
  const msg = String(error.message || '').toLowerCase();
  return (
    code === 'ERR_NETWORK' ||
    code === 'ECONNABORTED' ||
    code === 'ETIMEDOUT' ||
    msg.includes('network error') ||
    msg.includes('failed to fetch') ||
    msg.includes('timeout')
  );
}

export function isAuthExpiredError(error) {
  const status = error?.response?.status;
  return status === 401 || status === 403;
}

export function extractApiError(error, fallback = 'Đã xảy ra lỗi, vui lòng thử lại') {
  if (!error) return fallback;
  const data = error.response?.data;
  if (data?.errors && typeof data.errors === 'object') {
    const firstMsg = Object.values(data.errors)[0];
    if (firstMsg) return String(firstMsg);
  }
  if (data?.message) return data.message;

  if (!error.response) {
    if (typeof navigator !== 'undefined' && navigator.onLine === false) {
      return 'Mất kết nối mạng. Vui lòng kiểm tra Wi-Fi hoặc 4G/5G và thử lại.';
    }
    const code = String(error.code || '').toUpperCase();
    const msg = String(error.message || '').toLowerCase();
    if (code === 'ECONNABORTED' || code === 'ETIMEDOUT' || msg.includes('timeout')) {
      return 'Kết nối tới máy chủ quá thời gian phản hồi. Vui lòng thử lại.';
    }
    if (isNetworkConnectionError(error)) {
      return 'Không thể kết nối tới máy chủ HomeHub. Vui lòng kiểm tra mạng và thử lại.';
    }
  }

  const status = error.response?.status;
  if (status === 401) {
    return 'Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.';
  }
  if (status === 403) {
    return 'Bạn không có quyền thực hiện thao tác này.';
  }
  if (status >= 500) {
    return 'Máy chủ HomeHub đang bận hoặc gặp sự cố tạm thời. Vui lòng thử lại sau.';
  }

  if (error.message) return error.message;
  return fallback;
}

export const ROLE_LABELS = {
  ADMIN: 'Quản trị hệ thống',
  MANAGER: 'Ban quản lý',
  ACCOUNTANT: 'Kế toán',
  TECHNICIAN: 'Kỹ thuật viên',
  RESIDENT: 'Cư dân',
};

export const APARTMENT_STATUS_META = {
  EMPTY: { label: 'Trống', variant: 'neutral' },
  OCCUPIED: { label: 'Đang sử dụng', variant: 'success' },
  MAINTENANCE: { label: 'Đang bảo trì', variant: 'warning' },
};

export const COMPLAINT_STATUS_META = {
  PENDING: { label: 'Chờ tiếp nhận', variant: 'warning' },
  CONFIRMED: { label: 'Đã xác nhận', variant: 'info' },
  ASSIGNED: { label: 'Đã phân công', variant: 'info' },
  IN_PROGRESS: { label: 'Đang xử lý', variant: 'primary' },
  WAITING_RESIDENT: { label: 'Chờ cư dân', variant: 'warning' },
  RESOLVED: { label: 'Đã xử lý', variant: 'success' },
  CLOSED: { label: 'Đã đóng', variant: 'neutral' },
  REJECTED: { label: 'Từ chối', variant: 'danger' },
};

export const PRIORITY_META = {
  LOW: { label: 'Thấp', variant: 'neutral' },
  MEDIUM: { label: 'Trung bình', variant: 'info' },
  HIGH: { label: 'Cao', variant: 'warning' },
  URGENT: { label: 'Khẩn cấp', variant: 'danger' },
};

export const INVOICE_STATUS_META = {
  UNPAID: { label: 'Chưa thanh toán', variant: 'warning' },
  PARTIALLY_PAID: { label: 'Thanh toán một phần', variant: 'info' },
  PAID: { label: 'Đã thanh toán', variant: 'success' },
  OVERDUE: { label: 'Quá hạn', variant: 'danger' },
  CANCELLED: { label: 'Đã hủy', variant: 'neutral' },
};

export const PAYMENT_STATUS_META = {
  PENDING: { label: 'Chờ xác nhận', variant: 'warning' },
  CONFIRMED: { label: 'Đã xác nhận', variant: 'success' },
  REJECTED: { label: 'Bị từ chối', variant: 'danger' },
};

export const VEHICLE_TYPE_LABELS = {
  MOTORBIKE: 'Xe máy',
  CAR: 'Ô tô',
  OTHER: 'Phương tiện khác',
};

export const RELATIONSHIP_LABELS = {
  OWNER: 'Chủ hộ',
  MEMBER: 'Thành viên',
  TENANT: 'Người thuê',
};

export const OWNERSHIP_TYPE_LABELS = {
  SOLE: 'Chủ sở hữu duy nhất',
  CO_OWNER: 'Đồng sở hữu',
};

export const RESIDENCY_REQUEST_TYPE_LABELS = {
  OWNERSHIP: 'Đăng ký quyền sở hữu',
  TENANCY: 'Đăng ký thuê căn hộ',
  FAMILY_MEMBER: 'Thành viên gia đình',
};

export const RESIDENCY_REQUEST_STATUS_META = {
  PENDING: { label: 'Chờ xác minh', variant: 'warning' },
  NEED_MORE_INFO: { label: 'Cần bổ sung', variant: 'info' },
  APPROVED: { label: 'Đã phê duyệt', variant: 'success' },
  REJECTED: { label: 'Bị từ chối', variant: 'danger' },
  CANCELLED: { label: 'Đã hủy', variant: 'neutral' },
};

export const REGISTRATION_CHANNEL_LABELS = {
  ONLINE: 'Trực tuyến',
  OFFLINE: 'Trực tiếp tại BQL',
};

export const DOCUMENT_TYPE_LABELS = {
  PURCHASE_CONTRACT: 'Hợp đồng mua bán căn hộ',
  RENTAL_CONTRACT: 'Hợp đồng thuê căn hộ',
  OWNERSHIP_CERTIFICATE: 'Giấy chứng nhận quyền sở hữu',
  HANDOVER_DOCUMENT: 'Biên bản bàn giao căn hộ',
  FAMILY_CONFIRMATION: 'Xác nhận chủ hộ / nhân thân',
  OTHER: 'Giấy tờ hợp lệ khác',
};

export const RESIDENCY_STATUS_META = {
  ACTIVE: { label: 'Đang cư trú', variant: 'success' },
  EXPIRED: { label: 'Hết hạn thuê', variant: 'warning' },
  ENDED: { label: 'Đã kết thúc', variant: 'neutral' },
};

export const INVITATION_STATUS_META = {
  PENDING: { label: 'Chờ xác nhận', variant: 'warning' },
  ACCEPTED: { label: 'Đã xác nhận', variant: 'success' },
  EXPIRED: { label: 'Hết hạn', variant: 'neutral' },
  CANCELLED: { label: 'Đã hủy', variant: 'danger' },
};

export const PAYMENT_METHOD_LABELS = {
  CASH: 'Tiền mặt',
  BANK_TRANSFER: 'Chuyển khoản',
  EWALLET: 'Ví điện tử',
  CARD: 'Thẻ ngân hàng',
  OTHER: 'Khác',
};

export const FEE_CATEGORY_LABELS = {
  MANAGEMENT: 'Phí quản lý',
  MOTORBIKE_PARKING: 'Gửi xe máy',
  CAR_PARKING: 'Gửi ô tô',
  ELECTRICITY: 'Tiền điện',
  WATER: 'Tiền nước',
  CLEANING: 'Vệ sinh',
  OTHER: 'Dịch vụ khác',
};

export const FEE_CALC_METHOD_LABELS = {
  FIXED: 'Cố định',
  PER_SQM: 'Theo m²',
  PER_VEHICLE: 'Theo xe',
  USAGE: 'Theo chỉ số',
};

export const ANNOUNCEMENT_TYPE_LABELS = {
  GENERAL: 'Thông báo chung',
  BILLING: 'Hóa đơn & Phí',
  MAINTENANCE: 'Bảo trì',
  URGENT: 'Khẩn cấp',
  SECURITY: 'An ninh',
  EVENT: 'Sự kiện',
};

export const COMMON_STATUS_META = {
  ACTIVE: { label: 'Hoạt động', variant: 'success' },
  INACTIVE: { label: 'Ngừng hoạt động', variant: 'neutral' },
  LOCKED: { label: 'Đã khóa', variant: 'danger' },
  MAINTENANCE: { label: 'Đang bảo trì', variant: 'warning' },
  BROKEN: { label: 'Hỏng hóc', variant: 'danger' },
  RETIRED: { label: 'Đã thanh lý', variant: 'neutral' },
};

export const SYNC_SOURCE_LABELS = {
  ENV: 'Biến môi trường (ENV)',
  DB_OVERRIDE: 'Cấu hình trên hệ thống',
  DEFAULT: 'Mặc định',
};

export const ASSET_CATEGORY_LABELS = {
  ELEVATOR: 'Thang máy',
  FIRE_SAFETY: 'Phòng cháy chữa cháy',
  GENERATOR: 'Máy phát điện',
  WATER_PUMP: 'Hệ thống bơm nước',
  HVAC: 'Điều hòa / Thông gió',
  OTHER: 'Thiết bị khác',
};

export const MAINTENANCE_RESULT_META = {
  COMPLETED: { label: 'Hoàn thành', variant: 'success' },
  ISSUE_FOUND: { label: 'Phát hiện sự cố', variant: 'warning' },
  NEED_FOLLOW_UP: { label: 'Cần theo dõi', variant: 'warning' },
  FAILED: { label: 'Chưa đạt', variant: 'danger' },
};

export const ACTIVITY_ACTION_LABELS = {
  LOGIN: 'Đăng nhập',
  LOGOUT: 'Đăng xuất',
  REGISTER: 'Đăng ký tài khoản',
  CREATE_USER: 'Tạo tài khoản',
  UPDATE_USER: 'Cập nhật tài khoản',
  UPDATE_USER_STATUS: 'Đổi trạng thái tài khoản',
  ASSIGN_ROLES: 'Phân quyền tài khoản',
  ADMIN_SEND_PASSWORD_RESET: 'Gửi đặt lại mật khẩu',
  CHANGE_PASSWORD: 'Đổi mật khẩu',
  CREATE_BUILDING: 'Tạo tòa nhà',
  UPDATE_BUILDING: 'Cập nhật tòa nhà',
  DELETE_BUILDING: 'Xóa tòa nhà',
  CREATE_FLOOR: 'Tạo tầng',
  UPDATE_FLOOR: 'Cập nhật tầng',
  DELETE_FLOOR: 'Xóa tầng',
  CREATE_APARTMENT: 'Tạo căn hộ',
  UPDATE_APARTMENT: 'Cập nhật căn hộ',
  DELETE_APARTMENT: 'Xóa căn hộ',
  CREATE_RESIDENT: 'Thêm cư dân',
  UPDATE_RESIDENT: 'Cập nhật cư dân',
  ASSIGN_RESIDENT: 'Gán cư dân vào căn hộ',
  AUTO_DEACTIVATE_VEHICLE: 'Tự động ngừng xe',
  CREATE_INVOICE: 'Tạo hóa đơn',
  UPDATE_INVOICE: 'Cập nhật hóa đơn',
  CANCEL_INVOICE: 'Hủy hóa đơn',
  GENERATE_INVOICES: 'Phát hành hóa đơn hàng loạt',
  CREATE_PAYMENT: 'Ghi nhận thanh toán',
  CONFIRM_PAYMENT: 'Xác nhận thanh toán',
  REJECT_PAYMENT: 'Từ chối thanh toán',
  CREATE_COMPLAINT: 'Tạo phản ánh',
  ASSIGN_COMPLAINT: 'Phân công phản ánh',
  UPDATE_COMPLAINT_STATUS: 'Cập nhật trạng thái phản ánh',
  SLA_OVERDUE_ALERT: 'Cảnh báo quá hạn SLA',
  CREATE_ANNOUNCEMENT: 'Phát hành thông báo',
  UPDATE_SETTING: 'Cập nhật cấu hình',
  GOOGLE_SHEETS_SYNC: 'Đồng bộ Google Sheets',
  FORGOT_PASSWORD_REQUEST: 'Yêu cầu đặt lại mật khẩu',
  RESET_PASSWORD: 'Đặt lại mật khẩu',
  UPLOAD_BUILDING_DOCUMENT: 'Tải lên tài liệu',
  DELETE_BUILDING_DOCUMENT: 'Xóa tài liệu',
  CONFIRM_COMPLAINT: 'Xác nhận phản ánh',
  REJECT_COMPLAINT: 'Từ chối phản ánh',
  REGISTER_VEHICLE: 'Đăng ký phương tiện',
  DEACTIVATE_VEHICLE: 'Ngừng đăng ký phương tiện',
  CREATE_UTILITY_TARIFF: 'Tạo biểu giá điện/nước',
  UPDATE_UTILITY_TARIFF: 'Cập nhật biểu giá điện/nước',
  ACTIVATE_UTILITY_TARIFF: 'Kích hoạt biểu giá điện/nước',
  DEACTIVATE_UTILITY_TARIFF: 'Ngừng biểu giá điện/nước',
  SAVE_UTILITY_PERIOD: 'Lưu kỳ ghi chỉ số',
  LOCK_UTILITY_PERIOD: 'Khóa kỳ ghi chỉ số',
  UNLOCK_UTILITY_PERIOD: 'Mở khóa kỳ ghi chỉ số',
  SAVE_UTILITY_READINGS: 'Lưu chỉ số điện/nước',
  TECH_SUBMIT_UTILITY_READING: 'KTV gửi chỉ số điện/nước',
  CONFIRM_UTILITY_READING: 'Xác nhận chỉ số điện/nước',
  AI_SCAN_UTILITY_METER: 'AI quét chỉ số đồng hồ',
  WORK_ORDER_ASSIGN: 'Phân công kỹ thuật viên',
  FINANCE_NOTIFICATION_SEND: 'Gửi thông báo tài chính AI',
  INSPECTION_CREATE: 'Tạo yêu cầu nghiệm thu',
  INSPECTION_APPROVE: 'Phê duyệt nghiệm thu',
  INSPECTION_REJECT: 'Từ chối nghiệm thu',
  INSPECTION_REWORK: 'Yêu cầu khắc phục nghiệm thu',
};

export const ACTIVITY_ENTITY_LABELS = {
  USER: 'Tài khoản',
  BUILDING: 'Tòa nhà',
  FLOOR: 'Tầng',
  APARTMENT: 'Căn hộ',
  RESIDENT: 'Cư dân',
  VEHICLE: 'Phương tiện',
  CONTRACT: 'Hợp đồng',
  INVOICE: 'Hóa đơn',
  PAYMENT: 'Thanh toán',
  COMPLAINT: 'Phản ánh',
  ANNOUNCEMENT: 'Thông báo',
  BUILDING_DOCUMENT: 'Tài liệu',
  MAINTENANCE_SCHEDULE: 'Bảo trì',
  BUILDING_ASSET: 'Thiết bị',
  SYSTEM_SETTING: 'Cấu hình',
  UTILITY: 'Điện / Nước',
  UTILITY_READING: 'Chỉ số điện/nước',
  UTILITY_PERIOD: 'Kỳ ghi chỉ số',
  UTILITY_TARIFF: 'Biểu giá điện/nước',
  FINANCE_NOTIFICATION: 'Thông báo tài chính',
  INSPECTION: 'Nghiệm thu công việc',
  GOOGLE_SHEETS: 'Google Sheets',
};

export function localizeSlaPriorityText(text) {
  if (!text) return '';
  return String(text)
    .replace(/\b(mức\s+)URGENT\b/gi, '$1Khẩn cấp')
    .replace(/\b(mức\s+)HIGH\b/gi, '$1Cao')
    .replace(/\b(mức\s+)MEDIUM\b/gi, '$1Trung bình')
    .replace(/\b(mức\s+)LOW\b/gi, '$1Thấp');
}
