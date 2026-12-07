import { useEffect, useState } from 'react';
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom';
import {
  Bell,
  Building2,
  Car,
  CreditCard,
  FileBarChart2,
  FileText,
  Home,
  Layers,
  LogOut,
  Megaphone,
  Menu,
  MessageSquareWarning,
  Receipt,
  Settings,
  ShieldCheck,
  UserCheck,
  Users,
  Wrench,
  X,
} from 'lucide-react';
import { useAuth } from '../contexts/AuthContext';
import { communicationApi } from '../services/endpoints';
import { ROLE_LABELS } from '../utils/formatters';

function getMenuItems(roles = []) {
  if (roles.includes('ADMIN') || roles.includes('MANAGER')) {
    const items = [
      { to: '/admin/dashboard', label: 'Tổng quan', icon: Home },
      { to: '/admin/floors', label: 'Quản lý tầng', icon: Layers },
      { to: '/admin/apartments', label: 'Quản lý căn hộ', icon: Building2 },
      { to: '/admin/residents', label: 'Quản lý cư dân', icon: Users },
      { to: '/admin/vehicles', label: 'Phương tiện', icon: Car },
      { to: '/admin/complaints', label: 'Phản ánh cư dân', icon: MessageSquareWarning },
      { to: '/admin/technicians', label: 'Kỹ thuật viên', icon: Wrench },
      { to: '/admin/fees', label: 'Danh mục phí', icon: Receipt },
      { to: '/admin/invoices', label: 'Hóa đơn', icon: FileText },
      { to: '/admin/payments', label: 'Thanh toán', icon: CreditCard },
      { to: '/admin/announcements', label: 'Thông báo chung', icon: Megaphone },
      { to: '/admin/reports', label: 'Báo cáo tài chính', icon: FileBarChart2 },
    ];
    if (roles.includes('ADMIN')) {
      items.splice(1, 0, { to: '/admin/users', label: 'Tài khoản & Quyền', icon: ShieldCheck });
      items.push({ to: '/admin/settings', label: 'Cấu hình & Nhật ký', icon: Settings });
    }
    items.push({ to: '/admin/profile', label: 'Hồ sơ cá nhân', icon: UserCheck });
    return items;
  }

  if (roles.includes('ACCOUNTANT')) {
    return [
      { to: '/accountant/dashboard', label: 'Tổng quan tài chính', icon: Home },
      { to: '/accountant/fees', label: 'Danh mục phí', icon: Receipt },
      { to: '/accountant/invoices', label: 'Hóa đơn', icon: FileText },
      { to: '/accountant/payments', label: 'Thanh toán & Đối soát', icon: CreditCard },
      { to: '/accountant/reports', label: 'Báo cáo doanh thu', icon: FileBarChart2 },
      { to: '/accountant/profile', label: 'Hồ sơ cá nhân', icon: UserCheck },
    ];
  }

  if (roles.includes('TECHNICIAN')) {
    return [
      { to: '/technician/dashboard', label: 'Tổng quan công việc', icon: Home },
      { to: '/technician/tasks', label: 'Công việc được giao', icon: Wrench },
      { to: '/technician/profile', label: 'Hồ sơ cá nhân', icon: UserCheck },
    ];
  }

  return [
    { to: '/resident/dashboard', label: 'Trang chủ cư dân', icon: Home },
    { to: '/resident/apartment', label: 'Căn hộ của tôi', icon: Building2 },
    { to: '/resident/vehicles', label: 'Phương tiện', icon: Car },
    { to: '/resident/invoices', label: 'Hóa đơn & Thanh toán', icon: FileText },
    { to: '/resident/complaints', label: 'Phản ánh của tôi', icon: MessageSquareWarning },
    { to: '/resident/notifications', label: 'Thông báo', icon: Bell },
    { to: '/resident/profile', label: 'Thông tin cá nhân', icon: UserCheck },
  ];
}

export function PortalLayout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [unreadCount, setUnreadCount] = useState(0);

  const menuItems = getMenuItems(user?.roles || []);
  const primaryRole = user?.roles?.[0] || 'RESIDENT';
  const notificationsPath = primaryRole === 'RESIDENT' ? '/resident/notifications' : null;

  useEffect(() => {
    let active = true;
    communicationApi
      .unreadCount()
      .then((res) => {
        if (active) setUnreadCount(res?.unreadCount || 0);
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, []);

  const handleLogout = async () => {
    await logout();
    navigate('/login');
  };

  return (
    <div className="min-h-screen bg-slate-50 flex">
      {sidebarOpen && (
        <div
          className="fixed inset-0 z-30 bg-slate-900/40 lg:hidden"
          onClick={() => setSidebarOpen(false)}
        />
      )}

      <aside
        className={`fixed inset-y-0 left-0 z-40 w-64 bg-slate-900 text-slate-100 flex flex-col transition-transform lg:static lg:translate-x-0 ${
          sidebarOpen ? 'translate-x-0' : '-translate-x-full'
        }`}
      >
        <div className="flex items-center justify-between px-5 py-4 border-b border-slate-800">
          <div className="flex items-center gap-2.5">
            <div className="h-9 w-9 rounded-lg bg-blue-600 flex items-center justify-center font-bold text-white">
              BC
            </div>
            <div>
              <div className="text-sm font-bold tracking-tight">BuildingCare</div>
              <div className="text-[11px] text-slate-400">Quản lý chung cư</div>
            </div>
          </div>
          <button
            type="button"
            onClick={() => setSidebarOpen(false)}
            className="lg:hidden text-slate-400 hover:text-white"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <nav className="flex-1 overflow-y-auto px-3 py-4 space-y-1">
          {menuItems.map((item) => {
            const Icon = item.icon;
            return (
              <NavLink
                key={item.to}
                to={item.to}
                onClick={() => setSidebarOpen(false)}
                className={({ isActive }) =>
                  `flex items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium transition-colors ${
                    isActive
                      ? 'bg-blue-600 text-white'
                      : 'text-slate-300 hover:bg-slate-800 hover:text-white'
                  }`
                }
              >
                <Icon className="h-4 w-4 shrink-0" />
                <span>{item.label}</span>
              </NavLink>
            );
          })}
        </nav>

        <div className="border-t border-slate-800 p-4">
          <button
            type="button"
            onClick={handleLogout}
            className="flex w-full items-center gap-2.5 rounded-lg px-3 py-2 text-sm font-medium text-slate-300 hover:bg-slate-800 hover:text-white transition-colors"
          >
            <LogOut className="h-4 w-4" />
            <span>Đăng xuất</span>
          </button>
        </div>
      </aside>

      <div className="flex-1 flex flex-col min-w-0">
        <header className="sticky top-0 z-20 bg-white border-b border-slate-200 px-4 sm:px-6 py-3 flex items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => setSidebarOpen(true)}
              className="lg:hidden rounded-lg p-2 text-slate-600 hover:bg-slate-100"
            >
              <Menu className="h-5 w-5" />
            </button>
            <span className="text-sm font-medium text-slate-500 hidden sm:inline">
              Hệ thống quản lý vận hành & tiếp nhận phản ánh cư dân
            </span>
          </div>

          <div className="flex items-center gap-4">
            {notificationsPath && (
              <Link
                to={notificationsPath}
                className="relative rounded-lg p-2 text-slate-600 hover:bg-slate-100"
                title="Thông báo"
              >
                <Bell className="h-5 w-5" />
                {unreadCount > 0 && (
                  <span className="absolute -top-0.5 -right-0.5 flex h-4 min-w-[16px] items-center justify-center rounded-full bg-rose-600 px-1 text-[10px] font-bold text-white">
                    {unreadCount}
                  </span>
                )}
              </Link>
            )}

            <div className="text-right">
              <div className="text-sm font-semibold text-slate-900">{user?.fullName}</div>
              <div className="text-xs text-slate-500">
                {(user?.roles || []).map((r) => ROLE_LABELS[r] || r).join(', ')}
              </div>
            </div>
          </div>
        </header>

        <main className="flex-1 p-4 sm:p-6 max-w-7xl w-full mx-auto">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
