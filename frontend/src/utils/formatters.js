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

export * from './status-labels.js';
