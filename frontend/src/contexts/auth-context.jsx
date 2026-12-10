import { createContext, useCallback, useContext, useEffect, useRef, useState } from 'react';
import { authApi } from '../services/endpoints';
import { registerUnauthorizedHandler, setAccessToken, setLoggingOut } from '../services/api';
import { clearAiDraftSession, clearHomeHubAiSession } from '../utils/ai-complaint-helpers';
import { clearChatSessionState } from '../utils/chat-helpers';

const AuthContext = createContext(null);
const SESSION_HINT_KEY = 'bc_has_session';
let inflightBootstrapRefresh = null;

function refreshBootstrapOnce() {
  if (!inflightBootstrapRefresh) {
    inflightBootstrapRefresh = authApi.refresh().finally(() => {
      inflightBootstrapRefresh = null;
    });
  }
  return inflightBootstrapRefresh;
}

function setSessionHint(active) {
  if (typeof window === 'undefined') return;
  if (active) {
    window.localStorage.setItem(SESSION_HINT_KEY, '1');
  } else {
    window.localStorage.removeItem(SESSION_HINT_KEY);
  }
}

function hasSessionHint() {
  if (typeof window === 'undefined') return false;
  return window.localStorage.getItem(SESSION_HINT_KEY) === '1';
}

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  const userIdRef = useRef(null);

  useEffect(() => {
    userIdRef.current = user?.id ?? null;
  }, [user]);

  const clearSession = useCallback(() => {
    clearAiDraftSession(userIdRef.current);
    clearHomeHubAiSession(userIdRef.current);
    clearChatSessionState(userIdRef.current);
    setAccessToken(null);
    setUser(null);
    setSessionHint(false);
  }, []);

  useEffect(() => {
    registerUnauthorizedHandler(clearSession);
    let mounted = true;

    async function bootstrapSession() {
      if (!hasSessionHint()) {
        if (mounted) setLoading(false);
        return;
      }
      try {
        const data = await refreshBootstrapOnce();
        if (mounted && data?.accessToken) {
          setAccessToken(data.accessToken);
          setUser(data.user);
          setSessionHint(true);
        } else if (mounted) {
          clearSession();
        }
      } catch {
        if (mounted) clearSession();
      } finally {
        if (mounted) setLoading(false);
      }
    }

    const handleStorageChange = (event) => {
      if (event.key === SESSION_HINT_KEY && event.newValue !== '1') {
        clearSession();
      }
    };
    window.addEventListener('storage', handleStorageChange);

    bootstrapSession();
    return () => {
      mounted = false;
      window.removeEventListener('storage', handleStorageChange);
    };
  }, [clearSession]);

  const login = async (credentials) => {
    setLoggingOut(false);
    const data = await authApi.login(credentials);
    setAccessToken(data.accessToken);
    setUser(data.user);
    setSessionHint(true);
    return data.user;
  };

  const register = async (payload) => {
    setLoggingOut(false);
    const data = await authApi.register(payload);
    setAccessToken(data.accessToken);
    setUser(data.user);
    setSessionHint(true);
    return data.user;
  };

  const logout = async () => {
    setLoggingOut(true);
    try {
      await authApi.logout();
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
