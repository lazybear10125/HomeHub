import { Navigate, Outlet } from 'react-router-dom';
import { getHomePathForUser, useAuth } from '../contexts/auth-context';
import { LoadingState } from '../components/ui';

/**
 * Restricts unauthenticated-only auth routes (/login, /register, /forgot-password)
 * so already authenticated users are redirected to their role-specific dashboard.
 */
export function PublicOnlyRoute() {
  const { user, loading, isAuthenticated } = useAuth();

  if (loading) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-ocean-surface">
        <LoadingState message="Đang tải hệ thống..." />
      </div>
    );
  }

  if (isAuthenticated) {
    return <Navigate to={getHomePathForUser(user)} replace />;
  }

  return <Outlet />;
}
