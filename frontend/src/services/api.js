import axios from 'axios';

function normalizeApiBaseUrl(rawValue) {
  let base = String(rawValue || '/api').trim().replace(/\/+$/, '');
  if (!base) {
    return '/api';
  }
  if (!base.startsWith('/') && !/^https?:\/\//i.test(base)) {
    base = `https://${base}`;
  }
  const normalized = base === '/api' || base.endsWith('/api') ? base : `${base}/api`;
  if (
    import.meta.env.PROD &&
    typeof window !== 'undefined' &&
    !/^(localhost|127\.0\.0\.1)$/i.test(window.location.hostname) &&
    /^https?:\/\/(localhost|127\.0\.0\.1)(:|\/|$)/i.test(normalized)
  ) {
    console.error('[HomeHub] Invalid production VITE_API_BASE_URL pointing to localhost:', normalized);
  }
  return normalized;
}

const API_BASE_URL = normalizeApiBaseUrl(import.meta.env.VITE_API_BASE_URL);

let inMemoryAccessToken = null;
let onUnauthorizedCallback = null;
let isLoggingOut = false;

export function setAccessToken(token) {
  inMemoryAccessToken = token || null;
}

export function getAccessToken() {
  return inMemoryAccessToken;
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
        const res = await axios.post(`${API_BASE_URL}/auth/refresh`, {}, { withCredentials: true, timeout: 10000 });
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

export default api;
