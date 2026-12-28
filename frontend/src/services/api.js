import axios from 'axios';
import {
  getAppEnvironment,
  getPlatform,
  isNativePlatform,
  secureAuthStorage,
} from '../platform/index.js';

export const PRODUCTION_BACKEND_API_URL = 'https://buildingcare-backend.onrender.com/api';
const DEFAULT_NATIVE_DEV_API_URL = 'http://10.0.2.2:8080/api';

function isLocalHostname(hostname) {
  return /^(localhost|127\.0\.0\.1)$/i.test(String(hostname || '').trim());
}

export function normalizeApiBaseUrl(rawValue, options = {}) {
  const env = options.env ?? (import.meta?.env || {});
  const isProd = options.isProd ?? getAppEnvironment(env) === 'production';
  const isNative = options.isNative ?? isNativePlatform(options.platform);
  const hostname =
    options.hostname ??
    (typeof window !== 'undefined' ? window.location.hostname : '');

  // On Native Android/iOS, window.location.hostname is 'localhost' inside the WebView,
  // so it must NEVER be treated as a local backend host in production builds.
  const effectiveLocalWebDev = !isNative && isLocalHostname(hostname);
  const isSelfHostedWeb = !isNative && String(env?.VITE_SELF_HOSTED || '').toLowerCase() === 'true';

  const candidateRaw =
    isNative && !isProd && env?.VITE_NATIVE_DEV_API_BASE_URL
      ? env.VITE_NATIVE_DEV_API_BASE_URL
      : rawValue;

  let base = String(candidateRaw || '').trim().replace(/\/+$/, '');
  if (!base) {
    if (isProd && !effectiveLocalWebDev) {
      return PRODUCTION_BACKEND_API_URL;
    }
    if (isNative) {
      return DEFAULT_NATIVE_DEV_API_URL;
    }
    return '/api';
  }
  if (!base.startsWith('/') && !/^https?:\/\//i.test(base)) {
    base = `https://${base}`;
  }
  let normalized = base === '/api' || base.endsWith('/api') ? base : `${base}/api`;
  normalized = normalized.replace(/\/api\/api$/i, '/api');

  const pointsToLocalhost = /^https?:\/\/(localhost|127\.0\.0\.1|10\.0\.2\.2)(:|\/|$)/i.test(normalized);
  if (isSelfHostedWeb && normalized === '/api') {
    return '/api';
  }
  if (isProd && !effectiveLocalWebDev && (pointsToLocalhost || normalized === '/api')) {
    return PRODUCTION_BACKEND_API_URL;
  }
  if (isNative && normalized === '/api') {
    return isProd ? PRODUCTION_BACKEND_API_URL : DEFAULT_NATIVE_DEV_API_URL;
  }
  return normalized;
}

const API_BASE_URL = normalizeApiBaseUrl((import.meta?.env || {}).VITE_API_BASE_URL);

export function getApiBaseUrl() {
  return API_BASE_URL;
}

let inMemoryAccessToken = null;
let onUnauthorizedCallback = null;
let isLoggingOut = false;

const authChannel =
  typeof window !== 'undefined' && typeof BroadcastChannel !== 'undefined'
    ? new BroadcastChannel('homehub_auth_sync')
    : null;
if (authChannel) {
  authChannel.onmessage = (event) => {
    const msg = event?.data;
    if (!msg || typeof msg !== 'object') return;
    if (msg.type === 'TOKEN_REFRESHED' && msg.accessToken) {
      inMemoryAccessToken = msg.accessToken;
    } else if (msg.type === 'LOGOUT') {
      inMemoryAccessToken = null;
    }
  };
}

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

let isRefreshing = false;
let refreshPromise = null;
let failedQueue = [];

function processQueue(error, authPayload = null) {
  failedQueue.forEach((prom) => {
    if (error) {
      prom.reject(error);
    } else {
      prom.resolve(authPayload);
    }
  });
  failedQueue = [];
}

/**
 * Unified, deduplicated session refresh for both Web (HttpOnly cookie) and Native (Secure Storage).
 */
export async function refreshAuthSession() {
  if (isLoggingOut) return null;
  if (refreshPromise) {
    return refreshPromise;
  }

  const runRefresh = async () => {
    if (inMemoryAccessToken && !isAccessTokenExpiringSoon(inMemoryAccessToken, 20)) {
      return { accessToken: inMemoryAccessToken };
    }

    isRefreshing = true;
    try {
      const platform = getPlatform();
      const native = isNativePlatform();
      const body = {};
      if (native) {
        const storedRefreshToken = await secureAuthStorage.getRefreshToken();
        if (!storedRefreshToken) {
          throw new Error('No native refresh token available');
        }
        body.refreshToken = storedRefreshToken;
      }

      const res = await axios.post(`${API_BASE_URL}/auth/refresh`, body, {
        withCredentials: true,
        timeout: 30000,
        headers: {
          'Content-Type': 'application/json',
          'X-Client-Platform': platform,
        },
      });
      const authData = res.data?.data;
      const newToken = authData?.accessToken;
      if (!newToken || isLoggingOut) {
        throw new Error('Refresh failed');
      }

      setAccessToken(newToken);
      if (authChannel) {
        authChannel.postMessage({ type: 'TOKEN_REFRESHED', accessToken: newToken });
      }
      if (native && authData?.refreshToken) {
        await secureAuthStorage.setRefreshToken(authData.refreshToken);
      }
      processQueue(null, authData);
      return authData;
    } catch (err) {
      processQueue(err, null);
      throw err;
    } finally {
      isRefreshing = false;
      refreshPromise = null;
    }
  };

  if (typeof navigator !== 'undefined' && navigator.locks?.request) {
    refreshPromise = navigator.locks.request('homehub_auth_refresh', runRefresh);
  } else {
    refreshPromise = runRefresh();
  }
  return refreshPromise;
}

export async function refreshAccessToken() {
  if (isLoggingOut) return null;
  if (!isAccessTokenExpiringSoon(inMemoryAccessToken, 20)) {
    return inMemoryAccessToken;
  }
  try {
    const authData = await refreshAuthSession();
    return authData?.accessToken || null;
  } catch {
    return null;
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
    refreshPromise = null;
    if (authChannel) {
      authChannel.postMessage({ type: 'LOGOUT' });
    }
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
  config.headers['X-Client-Platform'] = getPlatform();
  if (inMemoryAccessToken) {
    config.headers.Authorization = `Bearer ${inMemoryAccessToken}`;
  }
  return config;
});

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
      originalRequest._retry = true;
      try {
        const authData = await refreshAuthSession();
        const newToken = authData?.accessToken;
        if (!newToken) {
          throw new Error('Refresh failed');
        }
        originalRequest.headers.Authorization = `Bearer ${newToken}`;
        return api(originalRequest);
      } catch (refreshError) {
        const statusCode = refreshError?.response?.status;
        const missingLocalSecret = refreshError?.message === 'No native refresh token available';
        const isTokenInvalidated = statusCode === 401 || statusCode === 403 || missingLocalSecret;
        if (isTokenInvalidated) {
          setAccessToken(null);
          await secureAuthStorage.clearAllAuthSecrets();
          if (onUnauthorizedCallback) {
            onUnauthorizedCallback({ expired: !missingLocalSecret });
          }
        }
        return Promise.reject(refreshError);
      }
    }

    return Promise.reject(error);
  }
);

export function buildChatWebSocketUrl(
  apiBaseUrl = API_BASE_URL,
  loc = typeof window !== 'undefined' ? window.location : null
) {
  const base = String(apiBaseUrl || '').trim().replace(/\/+$/, '').replace(/\/api$/i, '');
  if (/^https:\/\//i.test(base)) {
    return `${base.replace(/^https:\/\//i, 'wss://')}/ws-chat`;
  }
  if (/^http:\/\//i.test(base)) {
    return `${base.replace(/^http:\/\//i, 'ws://')}/ws-chat`;
  }
  if (isNativePlatform()) {
    return `${PRODUCTION_BACKEND_API_URL.replace(/\/api$/i, '').replace(/^https:/i, 'wss:')}/ws-chat`;
  }
  const protocol = loc?.protocol === 'https:' ? 'wss:' : 'ws:';
  const host = loc?.host || 'localhost:8080';
  return `${protocol}//${host}/ws-chat`;
}

export function getChatWebSocketUrl() {
  return buildChatWebSocketUrl(API_BASE_URL);
}

export default api;
