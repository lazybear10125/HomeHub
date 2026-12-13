import { createContext, useCallback, useContext, useEffect, useRef, useState } from 'react';
import { authApi } from '../services/endpoints';
import {
  refreshAuthSession,
  registerUnauthorizedHandler,
  setAccessToken,
  setLoggingOut,
} from '../services/api';
import {
  isNativePlatform,
  notificationAdapter,
  secureAuthStorage,
} from '../platform';
import { extractApiError, isAuthExpiredError } from '../utils/formatters';
import { authToast } from '../utils/swal';
import { clearAiDraftSession, clearHomeHubAiSession } from '../utils/ai-complaint-helpers';
import { clearChatSessionState } from '../utils/chat-helpers';

const AuthContext = createContext(null);
const WEB_SESSION_HINT_KEY = 'bc_has_session';
let inflightBootstrapRefresh = null;

function refreshBootstrapOnce() {
  if (!inflightBootstrapRefresh) {
    inflightBootstrapRefresh = refreshAuthSession().finally(() => {
      inflightBootstrapRefresh = null;
    });
  }
  return inflightBootstrapRefresh;
}

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  const [sessionBootstrapError, setSessionBootstrapError] = useState('');
  const userIdRef = useRef(null);

  useEffect(() => {
    userIdRef.current = user?.id ?? null;
  }, [user]);

  useEffect(() => {
    if (!user?.id) return;
    notificationAdapter.initialize({
      onNotificationTap: (data) => {
        if (data?.roomId && typeof window !== 'undefined') {
          window.dispatchEvent(
            new CustomEvent('homehub:open-chat-room', {
              detail: { roomId: Number(data.roomId) },
            })
          );
        }
      },
    });
  }, [user?.id]);

  const persistAuthenticatedSession = useCallback(async (authData) => {
    setAccessToken(authData.accessToken);
    setUser(authData.user);
    setSessionBootstrapError('');
    if (isNativePlatform()) {
      if (authData.refreshToken) {
        await secureAuthStorage.setRefreshToken(authData.refreshToken);
      }
    } else {
      await secureAuthStorage.markWebSessionHint(true);
    }
  }, []);

  const clearSession = useCallback(() => {
    clearAiDraftSession(userIdRef.current);
    clearHomeHubAiSession(userIdRef.current);
    clearChatSessionState(userIdRef.current);
    setAccessToken(null);
    setUser(null);
    setSessionBootstrapError('');
    secureAuthStorage.clearAllAuthSecrets().catch(() => {});
    notificationAdapter.dispose().catch(() => {});
  }, []);

  const handleUnauthorizedExpired = useCallback(
    (meta = {}) => {
      const hadActiveUser = Boolean(userIdRef.current);
      clearSession();
      if (hadActiveUser && meta?.expired) {
        authToast.error('Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.');
      }
    },
    [clearSession]
  );

  const bootstrapSession = useCallback(async () => {
    const hasSession = await secureAuthStorage.hasActiveSession();
    if (!hasSession) {
      setSessionBootstrapError('');
      setLoading(false);
      return;
    }
    setLoading(true);
    try {
      const data = await refreshBootstrapOnce();
      if (data?.accessToken) {
        await persistAuthenticatedSession(data);
      } else {
        clearSession();
      }
    } catch (err) {
      if (isAuthExpiredError(err) || err?.message === 'No native refresh token available') {
        clearSession();
        authToast.error('Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.');
      } else {
        // Network or temporary server outage: keep Secure Storage refresh token intact for retry
        setSessionBootstrapError(
          extractApiError(err, 'Không thể kết nối máy chủ để khôi phục phiên đăng nhập.')
        );
      }
    } finally {
      setLoading(false);
    }
  }, [clearSession, persistAuthenticatedSession]);

  useEffect(() => {
    registerUnauthorizedHandler(handleUnauthorizedExpired);

    const handleStorageChange = (event) => {
      if (!isNativePlatform() && event.key === WEB_SESSION_HINT_KEY && event.newValue !== '1') {
        clearSession();
      }
    };
    window.addEventListener('storage', handleStorageChange);

    bootstrapSession();
    return () => {
      window.removeEventListener('storage', handleStorageChange);
    };
  }, [bootstrapSession, clearSession, handleUnauthorizedExpired]);

  useEffect(() => {
    if (!sessionBootstrapError) return undefined;
    const onOnlineRetry = () => {
      bootstrapSession();
    };
    window.addEventListener('online', onOnlineRetry);
    return () => window.removeEventListener('online', onOnlineRetry);
  }, [sessionBootstrapError, bootstrapSession]);

  const login = async (credentials) => {
    setLoggingOut(false);
    const data = await authApi.login(credentials);
    await persistAuthenticatedSession(data);
    return data.user;
  };

  const register = async (payload) => {
    setLoggingOut(false);
    const data = await authApi.register(payload);
    await persistAuthenticatedSession(data);
    return data.user;
  };

  const logout = async () => {
    setLoggingOut(true);
    try {
      const nativeRefresh = isNativePlatform()
        ? await secureAuthStorage.getRefreshToken()
        : null;
      await authApi.logout(nativeRefresh ? { refreshToken: nativeRefresh } : {});
    } catch {
      // Clear local session state even if network/cookie revocation fails
    } finally {
      clearSession();
      setLoggingOut(false);
    }
  };

  const refreshProfile = async () => {
    const profile = await authApi.me();
    setUser(profile);
    return profile;
  };

  const hasRole = useCallback(
    (role) => Boolean(user?.roles?.includes(role)),
    [user]
  );

  const hasAnyRole = useCallback(
    (roles = []) => roles.some((r) => user?.roles?.includes(r)),
    [user]
  );

  return (
    <AuthContext.Provider
      value={{
        user,
        loading,
        sessionBootstrapError,
        retryBootstrapSession: bootstrapSession,
        clearSession,
        isAuthenticated: Boolean(user),
        login,
        register,
        logout,
        refreshProfile,
        hasRole,
        hasAnyRole,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}

export function getHomePathForUser(user) {
  const roles = user?.roles || [];
  if (roles.includes('ADMIN') || roles.includes('MANAGER')) return '/admin/dashboard';
  if (roles.includes('ACCOUNTANT')) return '/accountant/dashboard';
  if (roles.includes('TECHNICIAN')) return '/technician/dashboard';
  if (roles.includes('RESIDENT')) return '/resident/dashboard';
  return '/login';
}
