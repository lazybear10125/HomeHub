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

export function formatDate(value) {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return String(value);
  return date.toLocaleDateString('vi-VN');
}

export function formatDateTime(value) {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return String(value);
  return date.toLocaleString('vi-VN', {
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
