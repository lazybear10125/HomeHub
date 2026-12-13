import { useEffect, useState } from "react";
import {
  Link,
  NavLink,
  Outlet,
  useLocation,
  useNavigate,
} from "react-router-dom";
import {
  Bell,
  Bot,
  Building2,
  Car,
  CreditCard,
  FileBarChart2,
  FileCheck2,
  FileSpreadsheet,
  FileText,
  Gauge,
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
} from "lucide-react";
import { useAuth } from "../contexts/auth-context";
import { communicationApi, usersApi } from "../services/endpoints";
import { ROLE_LABELS } from "../utils/formatters";
import { HomeHubLogo } from "../components/home-hub-logo";
import { NetworkStatusBanner } from "../components/network-status-banner";
import { FloatingChatWidget } from "../components/chat/floating-chat-widget";
import { NativeBottomNav } from "../components/navigation/native-bottom-nav";
import { isNativePlatform } from "../platform";

function getMenuItems(roles = []) {
  if (roles.includes("ADMIN") || roles.includes("MANAGER")) {
    const items = [
      { to: "/admin/dashboard", label: "Tổng quan", icon: Home },
      { to: "/admin/floors", label: "Quản lý tầng", icon: Layers },
      { to: "/admin/apartments", label: "Quản lý căn hộ", icon: Building2 },
      { to: "/admin/residents", label: "Quản lý cư dân", icon: Users },
      {
        to: "/admin/residency-requests",
        label: "Duyệt hồ sơ cư trú",
        icon: FileCheck2,
      },
      { to: "/admin/contracts", label: "Hợp đồng căn hộ", icon: FileCheck2 },
      { to: "/admin/vehicles", label: "Phương tiện", icon: Car },
      {
        to: "/admin/complaints",
        label: "Phản ánh cư dân",
        icon: MessageSquareWarning,
      },
      { to: "/admin/technicians", label: "Kỹ thuật viên", icon: Wrench },
      { to: "/admin/maintenance", label: "Bảo trì thiết bị", icon: Wrench },
      { to: "/admin/fees", label: "Danh mục phí", icon: Receipt },
      {
        to: "/admin/utility-readings",
        label: "Chỉ số Điện / Nước",
        icon: Gauge,
      },
      { to: "/admin/invoices", label: "Hóa đơn", icon: FileText },
      { to: "/admin/payments", label: "Thanh toán", icon: CreditCard },
      { to: "/admin/announcements", label: "Thông báo chung", icon: Megaphone },
      { to: "/admin/documents", label: "Tài liệu & Nội quy", icon: FileText },
      { to: "/admin/notifications", label: "Thông báo của tôi", icon: Bell },
      { to: "/admin/reports", label: "Báo cáo tài chính", icon: FileBarChart2 },
      {
        to: "/admin/integrations/google-sheets",
        label: "Google Sheets Sync",
        icon: FileSpreadsheet,
      },
      { to: "/admin/ai-assistant", label: "Hỏi đáp HomeHub AI", icon: Bot },
    ];
    if (roles.includes("ADMIN")) {
      items.splice(1, 0, {
        to: "/admin/users",
        label: "Tài khoản & Quyền",
        icon: ShieldCheck,
      });
      items.push({
        to: "/admin/settings",
        label: "Cấu hình & Nhật ký",
        icon: Settings,
      });
    }
    items.push({
      to: "/admin/profile",
      label: "Hồ sơ cá nhân",
      icon: UserCheck,
    });
    return items;
  }

  if (roles.includes("ACCOUNTANT")) {
    return [
      { to: "/accountant/dashboard", label: "Tổng quan tài chính", icon: Home },
      { to: "/accountant/fees", label: "Danh mục phí", icon: Receipt },
      {
        to: "/accountant/utility-readings",
        label: "Chỉ số Điện / Nước",
        icon: Gauge,
      },
      { to: "/accountant/invoices", label: "Hóa đơn", icon: FileText },
      {
        to: "/accountant/payments",
        label: "Thanh toán & Đối soát",
        icon: CreditCard,
      },
      {
        to: "/accountant/reports",
        label: "Báo cáo doanh thu",
        icon: FileBarChart2,
      },
      {
        to: "/accountant/integrations/google-sheets",
        label: "Google Sheets Sync",
        icon: FileSpreadsheet,
      },
      {
        to: "/accountant/ai-assistant",
        label: "Hỏi đáp HomeHub AI",
        icon: Bot,
      },
      { to: "/accountant/notifications", label: "Thông báo", icon: Bell },
      { to: "/accountant/profile", label: "Hồ sơ cá nhân", icon: UserCheck },
    ];
  }

  if (roles.includes("TECHNICIAN")) {
    return [
      { to: "/technician/dashboard", label: "Tổng quan công việc", icon: Home },
      { to: "/technician/tasks", label: "Công việc được giao", icon: Wrench },
      {
        to: "/technician/maintenance",
        label: "Bảo trì thiết bị",
        icon: Wrench,
      },
      {
        to: "/technician/utility-readings",
        label: "Ghi chỉ số Điện / Nước",
        icon: Gauge,
      },
      {
        to: "/technician/integrations/google-sheets",
        label: "Google Sheets Sync",
        icon: FileSpreadsheet,
      },
      {
        to: "/technician/ai-assistant",
        label: "Hỏi đáp HomeHub AI",
        icon: Bot,
      },
      { to: "/technician/notifications", label: "Thông báo", icon: Bell },
      { to: "/technician/profile", label: "Hồ sơ cá nhân", icon: UserCheck },
    ];
  }

  return [
    { to: "/resident/dashboard", label: "Trang chủ cư dân", icon: Home },
    { to: "/resident/apartment", label: "Căn hộ của tôi", icon: Building2 },
    { to: "/resident/contracts", label: "Hợp đồng của tôi", icon: FileCheck2 },
    { to: "/resident/vehicles", label: "Phương tiện", icon: Car },
    { to: "/resident/invoices", label: "Hóa đơn & Thanh toán", icon: FileText },
    {
      to: "/resident/utility-readings",
      label: "Chỉ số Điện / Nước",
      icon: Gauge,
    },
    {
      to: "/resident/complaints",
      label: "Phản ánh của tôi",
      icon: MessageSquareWarning,
    },
    { to: "/resident/documents", label: "Nội quy & Tài liệu", icon: FileText },
    { to: "/resident/ai-assistant", label: "Hỏi đáp HomeHub AI", icon: Bot },
    { to: "/resident/notifications", label: "Thông báo", icon: Bell },
    { to: "/resident/profile", label: "Thông tin cá nhân", icon: UserCheck },
  ];
}

export function PortalLayout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [unreadCount, setUnreadCount] = useState(0);
  const [buildingInfo, setBuildingInfo] = useState(null);
  const [loggingOut, setLoggingOut] = useState(false);

  const roles = user?.roles || [];
  const isNative = isNativePlatform();
  const menuItems = getMenuItems(roles);
  const activeMenuItem = menuItems.find((item) => location.pathname.startsWith(item.to));
  const profilePath =
    roles.includes("ADMIN") || roles.includes("MANAGER")
      ? "/admin/profile"
      : roles.includes("ACCOUNTANT")
        ? "/accountant/profile"
        : roles.includes("TECHNICIAN")
          ? "/technician/profile"
          : "/resident/profile";
  const notificationsPath =
    roles.includes("ADMIN") || roles.includes("MANAGER")
      ? "/admin/notifications"
      : roles.includes("ACCOUNTANT")
        ? "/accountant/notifications"
        : roles.includes("TECHNICIAN")
          ? "/technician/notifications"
          : "/resident/notifications";

  useEffect(() => {
    let active = true;
    usersApi
      .publicBuildingInfo()
      .then((info) => {
        if (active && info) setBuildingInfo(info);
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    let active = true;
    const refreshUnread = () => {
      communicationApi
        .unreadCount()
        .then((res) => {
          if (active) setUnreadCount(res?.unreadCount || 0);
        })
        .catch(() => {});
    };
    refreshUnread();
    window.addEventListener("homehub:notifications-updated", refreshUnread);
    const timer = window.setInterval(refreshUnread, 30000);
    return () => {
      active = false;
      window.removeEventListener(
        "homehub:notifications-updated",
        refreshUnread,
      );
      window.clearInterval(timer);
    };
  }, [location.pathname]);

  const handleLogout = async () => {
    if (loggingOut) return;
    setLoggingOut(true);
    try {
      await logout();
    } finally {
      setLoggingOut(false);
      navigate("/login", { replace: true });
    }
  };

  return (
    <div className="min-h-screen bg-ocean-surface text-ocean-text flex">
      {!isNative && sidebarOpen && (
        <div
          className="fixed inset-0 z-30 bg-black/40 backdrop-blur-sm lg:hidden transition-opacity duration-normal"
          onClick={() => setSidebarOpen(false)}
        />
      )}

      {!isNative && (
        <aside
          className={`fixed inset-y-0 left-0 z-40 w-64 bg-white border-r border-ocean-border/15 text-ocean-text flex flex-col transition-transform duration-normal lg:static lg:translate-x-0 ${
            sidebarOpen ? "translate-x-0" : "-translate-x-full"
          }`}
        >
          <div className="flex items-center justify-between px-5 py-4 border-b border-ocean-border/10">
            <HomeHubLogo size={36} showText subtitle="BuildingCare" />
            <button
              type="button"
              onClick={() => setSidebarOpen(false)}
              aria-label="Đóng thanh điều hướng"
              className="lg:hidden rounded p-1.5 text-ocean-text/60 hover:bg-ocean-surface hover:text-ocean-text focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary"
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
                    `flex items-center gap-3 rounded-lg border px-3 py-2.5 min-h-[40px] text-sm font-medium transition-colors duration-fast focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary ${
                      isActive
                        ? "bg-ocean-surface-muted text-ocean-primary-strong border-ocean-primary/30 font-semibold"
                        : "border-transparent text-ocean-text/80 hover:bg-ocean-surface hover:text-ocean-primary-strong"
                    }`
                  }
                >
                  <Icon className="h-4 w-4 shrink-0" />
                  <span>{item.label}</span>
                </NavLink>
              );
            })}
          </nav>

          <div className="border-t border-ocean-border/10 p-4">
            <button
              type="button"
              onClick={handleLogout}
              disabled={loggingOut}
              className="flex w-full items-center gap-2.5 rounded-lg px-3 py-2 min-h-[40px] text-sm font-medium text-ocean-text/80 hover:bg-ocean-surface hover:text-semantic-danger disabled:opacity-60 transition-colors duration-fast focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary"
            >
              <LogOut className="h-4 w-4" />
              <span>{loggingOut ? "Đang đăng xuất..." : "Đăng xuất"}</span>
            </button>
          </div>
        </aside>
      )}

      <div className="flex-1 flex flex-col min-w-0">
        <header
          className={`sticky top-0 z-20 bg-white border-b border-ocean-border/15 px-4 sm:px-6 flex items-center justify-between gap-4 ${
            isNative ? "hh-safe-pt pb-2.5" : "py-3"
          }`}
        >
          <div className="flex min-w-0 items-center gap-3">
            {isNative ? (
              <HomeHubLogo
                size={32}
                showText
                subtitle={activeMenuItem?.label || buildingInfo?.buildingName || "BuildingCare"}
              />
            ) : (
              <>
                <button
                  type="button"
                  onClick={() => setSidebarOpen(true)}
                  aria-label="Mở thanh điều hướng"
                  className="lg:hidden rounded-lg p-2 text-ocean-text/75 hover:bg-ocean-surface focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary"
                >
                  <Menu className="h-5 w-5" />
                </button>
                <span className="text-sm font-medium text-ocean-text/70 hidden sm:inline">
                  {buildingInfo?.buildingName || "HomeHub BuildingCare"}
                  {buildingInfo?.buildingAddress
                    ? ` · ${buildingInfo.buildingAddress}`
                    : " · Hệ thống quản lý vận hành"}
                </span>
              </>
            )}
          </div>

          <div className="flex items-center gap-3 sm:gap-4">
            {notificationsPath && (
              <Link
                to={notificationsPath}
                className="relative rounded-lg p-2 text-ocean-text/75 hover:bg-ocean-surface hover:text-ocean-primary-strong focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary transition-colors duration-fast"
                title="Thông báo"
              >
                <Bell className="h-5 w-5" />
                {unreadCount > 0 && (
                  <span className="absolute -top-0.5 -right-0.5 flex h-4 min-w-[16px] items-center justify-center rounded-full bg-semantic-danger px-1 text-[10px] font-semibold text-white">
                    {unreadCount}
                  </span>
                )}
              </Link>
            )}

            <Link
              to={profilePath}
              className="text-right hover:opacity-85 transition-opacity"
            >
              <div className="text-xs sm:text-sm font-semibold text-ocean-text max-w-[130px] sm:max-w-none truncate">
                {user?.fullName}
              </div>
              <div className="text-[11px] sm:text-xs text-ocean-text/65 max-w-[130px] sm:max-w-none truncate">
                {(user?.roles || []).map((r) => ROLE_LABELS[r] || r).join(", ")}
              </div>
            </Link>
          </div>
        </header>

        <NetworkStatusBanner />

        <main
          className={`flex-1 p-4 sm:p-6 max-w-7xl w-full mx-auto ${
            isNative ? "hh-native-main-pb" : ""
          }`}
        >
          <Outlet />
        </main>
      </div>

      {isNative && (
        <NativeBottomNav
          roles={roles}
          allMenuItems={menuItems}
          onLogout={handleLogout}
          loggingOut={loggingOut}
        />
      )}

      <FloatingChatWidget />
    </div>
  );
}
