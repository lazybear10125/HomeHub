import { Navigate, Outlet } from 'react-router-dom';
import { useAuth, getHomePathForUser } from '../contexts/auth-context';
import { LoadingState } from '../components/ui';

export function ProtectedRoute({ allowedRoles }) {
  const { user, loading, isAuthenticated } = useAuth();

  if (loading) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-ocean-surface">
        <LoadingState message="Đang xác thực phiên làm việc..." />
      </div>
    );
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" replace />;
  }

  if (allowedRoles && allowedRoles.length > 0) {
    const hasAccess = allowedRoles.some((r) => user.roles?.includes(r));
    if (!hasAccess) {
      return <Navigate to={getHomePathForUser(user)} replace />;
    }
  }

  return <Outlet />;
}
