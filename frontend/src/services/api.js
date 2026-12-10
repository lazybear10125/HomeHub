import axios from 'axios';

const PRODUCTION_BACKEND_API_URL = 'https://buildingcare-backend.onrender.com/api';

function isLocalHostname(hostname) {
  return /^(localhost|127\.0\.0\.1)$/i.test(String(hostname || '').trim());
}

export function normalizeApiBaseUrl(rawValue, options = {}) {
  const env = import.meta?.env || {};
  const isProd = options.isProd ?? Boolean(env.PROD);
  const hostname =
    options.hostname ??
    (typeof window !== 'undefined' ? window.location.hostname : '');

  let base = String(rawValue || '').trim().replace(/\/+$/, '');
  if (!base) {
    return isProd && !isLocalHostname(hostname) ? PRODUCTION_BACKEND_API_URL : '/api';
  }
  if (!base.startsWith('/') && !/^https?:\/\//i.test(base)) {
    base = `https://${base}`;
  }
  let normalized = base === '/api' || base.endsWith('/api') ? base : `${base}/api`;
  normalized = normalized.replace(/\/api\/api$/i, '/api');

  const pointsToLocalhost = /^https?:\/\/(localhost|127\.0\.0\.1)(:|\/|$)/i.test(normalized);
  if (isProd && !isLocalHostname(hostname) && (pointsToLocalhost || normalized === '/api')) {
    return PRODUCTION_BACKEND_API_URL;
  }
  return normalized;
}

const API_BASE_URL = normalizeApiBaseUrl((import.meta?.env || {}).VITE_API_BASE_URL);

let inMemoryAccessToken = null;
let onUnauthorizedCallback = null;
let isLoggingOut = false;

export function setAccessToken(token) {
  inMemoryAccessToken = token || null;
}

export function getAccessToken() {
  return inMemoryAccessToken;
}

export function isAccessTokenExpiringSoon(token = inMemoryAccessToken, bufferSeconds = 30) {
  if (!token) return true;
  try {
    const parts = String(token).split('.');
    if (parts.length !== 3) return false;
    const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
    const padded = base64 + '='.repeat((4 - (base64.length % 4)) % 4);
    const payload = JSON.parse(atob(padded));
    if (!payload?.exp) return false;
    return Date.now() >= (payload.exp - bufferSeconds) * 1000;
  } catch {
    return false;
  }
}

export async function refreshAccessToken() {
  if (isLoggingOut) return null;
  if (!isAccessTokenExpiringSoon(inMemoryAccessToken, 20)) {
    return inMemoryAccessToken;
  }
  if (isRefreshing) {
    return new Promise((resolve, reject) => {
      failedQueue.push({ resolve, reject });
    });
  }
  isRefreshing = true;
  try {
    const res = await axios.post(`${API_BASE_URL}/auth/refresh`, {}, { withCredentials: true, timeout: 30000 });
    const newToken = res.data?.data?.accessToken;
    if (!newToken || isLoggingOut) {
      throw new Error('Refresh failed');
    }
    setAccessToken(newToken);
    processQueue(null, newToken);
    return newToken;
  } catch (err) {
    processQueue(err, null);
    return null;
  } finally {
    isRefreshing = false;
  }
}

export function registerUnauthorizedHandler(cb) {
  onUnauthorizedCallback = cb;
}

export function setLoggingOut(loggingOut) {
  isLoggingOut = Boolean(loggingOut);
  if (isLoggingOut) {
    processQueue(new Error('Logging out'), null);
    isRefreshing = false;
  }
}

const api = axios.create({
  baseURL: API_BASE_URL,
  withCredentials: true,
  timeout: 60000,
  headers: {
    'Content-Type': 'application/json',
  },
});

api.interceptors.request.use((config) => {
  if (inMemoryAccessToken) {
    config.headers.Authorization = `Bearer ${inMemoryAccessToken}`;
  }
  return config;
});

let isRefreshing = false;
let failedQueue = [];

function processQueue(error, token = null) {
  failedQueue.forEach((prom) => {
    if (error) {
      prom.reject(error);
    } else {
      prom.resolve(token);
    }
  });
  failedQueue = [];
}

api.interceptors.response.use(
  (response) => response,
  async (error) => {
    const originalRequest = error.config;
    const status = error.response?.status;
    const isAuthEndpoint =
      originalRequest?.url?.includes('/auth/login') ||
      originalRequest?.url?.includes('/auth/register') ||
      originalRequest?.url?.includes('/auth/forgot-password') ||
      originalRequest?.url?.includes('/auth/reset-password') ||
      originalRequest?.url?.includes('/auth/refresh') ||
      originalRequest?.url?.includes('/auth/logout');

    if (status === 401 && !originalRequest?._retry && !isAuthEndpoint && !isLoggingOut) {
      if (isRefreshing) {
        originalRequest._retry = true;
        return new Promise((resolve, reject) => {
          failedQueue.push({ resolve, reject });
        }).then((token) => {
          originalRequest.headers.Authorization = `Bearer ${token}`;
          return api(originalRequest);
        });
      }

      originalRequest._retry = true;
      isRefreshing = true;

      try {
        const res = await axios.post(`${API_BASE_URL}/auth/refresh`, {}, { withCredentials: true, timeout: 30000 });
        const newToken = res.data?.data?.accessToken;
        if (!newToken) {
          throw new Error('Refresh failed');
        }
        if (isLoggingOut) {
          throw new Error('Logged out during refresh');
        }
        setAccessToken(newToken);
        processQueue(null, newToken);
        originalRequest.headers.Authorization = `Bearer ${newToken}`;
        return api(originalRequest);
      } catch (refreshError) {
        processQueue(refreshError, null);
        setAccessToken(null);
        if (onUnauthorizedCallback) {
          onUnauthorizedCallback();
        }
        return Promise.reject(refreshError);
      } finally {
        isRefreshing = false;
      }
    }

    return Promise.reject(error);
  }
);

export function buildChatWebSocketUrl(apiBaseUrl = API_BASE_URL, loc = typeof window !== 'undefined' ? window.location : null) {
  const base = String(apiBaseUrl || '').trim().replace(/\/+$/, '').replace(/\/api$/i, '');
  if (/^https:\/\//i.test(base)) {
    return `${base.replace(/^https:\/\//i, 'wss://')}/ws-chat`;
  }
  if (/^http:\/\//i.test(base)) {
    return `${base.replace(/^http:\/\//i, 'ws://')}/ws-chat`;
  }
  const protocol = loc?.protocol === 'https:' ? 'wss:' : 'ws:';
  const host = loc?.host || 'localhost:8080';
  return `${protocol}//${host}/ws-chat`;
}

export function getChatWebSocketUrl() {
  return buildChatWebSocketUrl(API_BASE_URL);
}

export default api;
