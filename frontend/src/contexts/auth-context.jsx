import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { authApi } from '../services/endpoints';
import { registerUnauthorizedHandler, setAccessToken } from '../services/api';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);

  const clearSession = useCallback(() => {
    setAccessToken(null);
    setUser(null);
  }, []);

  useEffect(() => {
    registerUnauthorizedHandler(clearSession);
    let mounted = true;

    async function bootstrapSession() {
      try {
        const data = await authApi.refresh();
        if (mounted && data?.accessToken) {
          setAccessToken(data.accessToken);
          setUser(data.user);
        }
      } catch {
        if (mounted) clearSession();
      } finally {
        if (mounted) setLoading(false);
      }
    }

    bootstrapSession();
    return () => {
      mounted = false;
    };
  }, [clearSession]);

  const login = async (credentials) => {
    const data = await authApi.login(credentials);
    setAccessToken(data.accessToken);
    setUser(data.user);
    return data.user;
  };

  const register = async (payload) => {
    const data = await authApi.register(payload);
    setAccessToken(data.accessToken);
    setUser(data.user);
    return data.user;
  };

  const logout = async () => {
    try {
      await authApi.logout();
    } finally {
      clearSession();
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
