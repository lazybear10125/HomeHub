import { Navigate, Outlet } from 'react-router-dom';
import { RefreshCw, WifiOff } from 'lucide-react';
import { useAuth, getHomePathForUser } from '../contexts/auth-context';
import { Button, LoadingState } from '../components/ui';

export function ProtectedRoute({ allowedRoles }) {
  const {
    user,
    loading,
    isAuthenticated,
    sessionBootstrapError,
    retryBootstrapSession,
    clearSession,
  } = useAuth();

  if (loading) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-ocean-surface">
        <LoadingState message="Đang xác thực phiên làm việc..." />
      </div>
    );
  }

  if (!isAuthenticated && sessionBootstrapError) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-ocean-surface p-4">
        <div className="w-full max-w-md rounded-2xl border border-ocean-border/20 bg-white p-6 text-center shadow-lg space-y-4">
          <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-full bg-amber-50 text-amber-600">
            <WifiOff className="h-6 w-6" />
          </div>
          <div className="space-y-1.5">
            <h2 className="text-base font-semibold text-ocean-text">
              Không thể kết nối máy chủ
            </h2>
            <p className="text-sm text-ocean-text/70">{sessionBootstrapError}</p>
          </div>
          <div className="flex flex-wrap items-center justify-center gap-2.5 pt-1">
            <Button onClick={retryBootstrapSession}>
              <RefreshCw className="h-4 w-4" /> Thử kết nối lại
            </Button>
            <Button variant="secondary" onClick={clearSession}>
              Đăng nhập lại
            </Button>
          </div>
        </div>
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
