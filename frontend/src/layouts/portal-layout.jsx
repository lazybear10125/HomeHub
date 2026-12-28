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
  ChevronDown,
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
  PanelLeftClose,
  PanelLeftOpen,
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

function getMenuSections(roles = []) {
  if (roles.includes("ADMIN") || roles.includes("MANAGER")) {
    const isAdmin = roles.includes("ADMIN");
    const systemItems = [
      ...(isAdmin
        ? [{ to: "/admin/users", label: "Tài khoản & Quyền", icon: ShieldCheck }]
        : []),
      {
        to: "/admin/integrations/google-sheets",
        label: "Google Sheets Sync",
        icon: FileSpreadsheet,
      },
      ...(isAdmin
        ? [{ to: "/admin/settings", label: "Cấu hình & Nhật ký", icon: Settings }]
        : []),
      { to: "/admin/profile", label: "Hồ sơ cá nhân", icon: UserCheck },
    ];

    return {
      standalone: [{ to: "/admin/dashboard", label: "Tổng quan", icon: Home }],
      groups: [
        {
          id: "building",
          label: "Tòa nhà & Cư dân",
          items: [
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
          ],
        },
        {
          id: "operations",
          label: "Vận hành & Bảo trì",
          items: [
            {
              to: "/admin/complaints",
              label: "Phản ánh cư dân",
              icon: MessageSquareWarning,
            },
            { to: "/admin/technicians", label: "Kỹ thuật viên", icon: Wrench },
            { to: "/admin/maintenance", label: "Bảo trì thiết bị", icon: Wrench },
            { to: "/admin/inspections", label: "Nghiệm thu công việc AI", icon: FileCheck2 },
          ],
        },
        {
          id: "hvac",
          label: "Smart HVAC",
          items: [
            { to: "/admin/hvac/dashboard", label: "Tổng quan HVAC", icon: Gauge },
            { to: "/admin/hvac/equipment", label: "Quản lý thiết bị", icon: Building2 },
            { to: "/admin/hvac/monitoring", label: "Giám sát HVAC", icon: Layers },
            { to: "/admin/hvac/ai", label: "AI tối ưu HVAC", icon: Bot },
            { to: "/admin/hvac/schedules", label: "Lịch vận hành", icon: FileCheck2 },
            { to: "/admin/hvac/maintenance", label: "Bảo trì HVAC", icon: Wrench },
          ],
        },
        {
          id: "finance",
          label: "Tài chính & Tiện ích",
          items: [
            { to: "/admin/fees", label: "Danh mục phí", icon: Receipt },
            {
              to: "/admin/utility-readings",
              label: "Chỉ số Điện / Nước",
              icon: Gauge,
            },
            { to: "/admin/invoices", label: "Hóa đơn", icon: FileText },
            { to: "/admin/payments", label: "Thanh toán", icon: CreditCard },
            { to: "/admin/reports", label: "Báo cáo tài chính", icon: FileBarChart2 },
          ],
        },
        {
          id: "communication",
          label: "Giao tiếp & Hỗ trợ",
          items: [
            { to: "/admin/announcements", label: "Thông báo chung", icon: Megaphone },
            { to: "/admin/documents", label: "Tài liệu & Nội quy", icon: FileText },
            { to: "/admin/notifications", label: "Thông báo của tôi", icon: Bell },
            { to: "/admin/ai-assistant", label: "Hỏi đáp HomeHub AI", icon: Bot },
          ],
        },
        {
          id: "system",
          label: "Hệ thống",
          items: systemItems,
        },
      ],
    };
  }

  if (roles.includes("ACCOUNTANT")) {
    return {
      standalone: [
        { to: "/accountant/dashboard", label: "Tổng quan tài chính", icon: Home },
      ],
      groups: [
        {
          id: "acc-finance",
          label: "Tài chính & Thu phí",
          items: [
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
            { to: "/accountant/reports", label: "Báo cáo doanh thu", icon: FileBarChart2 },
            { to: "/accountant/hvac/maintenance", label: "Chi phí bảo trì HVAC", icon: Wrench },
          ],
        },
        {
          id: "acc-tools",
          label: "Tiện ích & Cá nhân",
          items: [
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
          ],
        },
      ],
    };
  }

  if (roles.includes("TECHNICIAN")) {
    return {
      standalone: [
        { to: "/technician/dashboard", label: "Tổng quan công việc", icon: Home },
      ],
      groups: [
        {
          id: "tech-work",
          label: "Kỹ thuật & Hiện trường",
          items: [
            { to: "/technician/tasks", label: "Công việc được giao", icon: Wrench },
            {
              to: "/technician/maintenance",
              label: "Bảo trì thiết bị",
              icon: Wrench,
            },
            {
              to: "/technician/inspections",
              label: "Nghiệm thu công việc AI",
              icon: FileCheck2,
            },
            {
              to: "/technician/utility-readings",
              label: "Ghi chỉ số Điện / Nước",
              icon: Gauge,
            },
          ],
        },
        {
          id: "tech-hvac",
          label: "Smart HVAC",
          items: [
            { to: "/technician/hvac/equipment", label: "Quản lý thiết bị", icon: Building2 },
            { to: "/technician/hvac/monitoring", label: "Giám sát HVAC", icon: Gauge },
            { to: "/technician/hvac/maintenance", label: "Bảo trì thiết bị", icon: Wrench },
          ],
        },
        {
          id: "tech-tools",
          label: "Tiện ích & Cá nhân",
          items: [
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
          ],
        },
      ],
    };
  }

  return {
    standalone: [
      { to: "/resident/dashboard", label: "Trang chủ cư dân", icon: Home },
    ],
    groups: [
      {
        id: "res-home",
        label: "Căn hộ & Cư trú",
        items: [
          { to: "/resident/apartment", label: "Căn hộ của tôi", icon: Building2 },
          { to: "/resident/contracts", label: "Hợp đồng của tôi", icon: FileCheck2 },
          { to: "/resident/vehicles", label: "Phương tiện", icon: Car },
        ],
      },
      {
        id: "res-billing",
        label: "Hóa đơn & Tiện ích",
        items: [
          { to: "/resident/invoices", label: "Hóa đơn & Thanh toán", icon: FileText },
          {
            to: "/resident/utility-readings",
            label: "Chỉ số Điện / Nước",
            icon: Gauge,
          },
        ],
      },
      {
        id: "res-support",
        label: "Phản ánh & Thông tin",
        items: [
          {
            to: "/resident/complaints",
            label: "Phản ánh của tôi",
            icon: MessageSquareWarning,
          },
          { to: "/resident/documents", label: "Nội quy & Tài liệu", icon: FileText },
          { to: "/resident/ai-assistant", label: "Hỏi đáp HomeHub AI", icon: Bot },
          { to: "/resident/notifications", label: "Thông báo", icon: Bell },
          { to: "/resident/profile", label: "Thông tin cá nhân", icon: UserCheck },
        ],
      },
    ],
  };
}

const SIDEBAR_COLLAPSED_KEY = "hh_sidebar_collapsed";

export function PortalLayout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [sidebarCollapsed, setSidebarCollapsed] = useState(() => {
    try {
      return window.localStorage.getItem(SIDEBAR_COLLAPSED_KEY) === "1";
    } catch {
      return false;
    }
  });
  const [unreadCount, setUnreadCount] = useState(0);
  const [buildingInfo, setBuildingInfo] = useState(null);
  const [loggingOut, setLoggingOut] = useState(false);

  const roles = user?.roles || [];
  const isNative = isNativePlatform();
  const menuSections = getMenuSections(roles);
  const menuItems = [
    ...menuSections.standalone,
    ...menuSections.groups.flatMap((g) => g.items),
  ];
  const activeMenuItem = menuItems.find((item) => location.pathname.startsWith(item.to));
  const activeGroupId =
    menuSections.groups.find((g) =>
      g.items.some((item) => location.pathname.startsWith(item.to)),
    )?.id || null;

  const [openGroups, setOpenGroups] = useState(() => {
    const initial = {};
    const firstId = activeGroupId || menuSections.groups[0]?.id;
    if (firstId) initial[firstId] = true;
    return initial;
  });

  useEffect(() => {
    if (activeGroupId) {
      setOpenGroups((prev) =>
        prev[activeGroupId] ? prev : { ...prev, [activeGroupId]: true },
      );
    }
  }, [activeGroupId]);

  const toggleGroup = (groupId) => {
    setOpenGroups((prev) => ({ ...prev, [groupId]: !prev[groupId] }));
  };

  const toggleSidebarCollapsed = () => {
    setSidebarCollapsed((prev) => {
      const next = !prev;
      try {
        window.localStorage.setItem(SIDEBAR_COLLAPSED_KEY, next ? "1" : "0");
      } catch {
        // ignore storage errors
      }
      return next;
    });
  };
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
    <div className="min-h-screen w-full overflow-x-clip bg-ocean-surface text-ocean-text flex">
      {!isNative && sidebarOpen && (
        <div
          className="fixed inset-0 z-30 bg-black/40 backdrop-blur-sm lg:hidden transition-opacity duration-normal"
          onClick={() => setSidebarOpen(false)}
        />
      )}

      {!isNative && (
        <aside
          className={`fixed inset-y-0 left-0 z-40 shrink-0 bg-white border-r border-ocean-border/15 text-ocean-text flex flex-col transition-all duration-normal lg:sticky lg:top-0 lg:h-screen lg:translate-x-0 ${
            sidebarCollapsed ? "w-64 lg:w-[72px]" : "w-64"
          } ${sidebarOpen ? "translate-x-0" : "-translate-x-full"}`}
        >
          <div
            className={`flex items-center border-b border-ocean-border/10 py-4 ${
              sidebarCollapsed
                ? "justify-between px-4 lg:justify-center lg:px-2"
                : "justify-between px-4"
            }`}
          >
            <div className={sidebarCollapsed ? "lg:hidden" : ""}>
              <HomeHubLogo size={36} showText subtitle="BuildingCare" />
            </div>
            {sidebarCollapsed && (
              <button
                type="button"
                onClick={toggleSidebarCollapsed}
                title="Mở rộng menu"
                aria-label="Mở rộng menu"
                className="hidden lg:inline-flex items-center justify-center rounded-lg p-2 text-ocean-primary-strong hover:bg-ocean-surface focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary"
              >
                <PanelLeftOpen className="h-5 w-5" />
              </button>
            )}
            {!sidebarCollapsed && (
              <button
                type="button"
                onClick={toggleSidebarCollapsed}
                title="Thu gọn menu"
                aria-label="Thu gọn menu"
                className="hidden lg:inline-flex items-center justify-center rounded-lg p-1.5 text-ocean-text/60 hover:bg-ocean-surface hover:text-ocean-primary-strong focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary"
              >
                <PanelLeftClose className="h-4 w-4" />
              </button>
            )}
            <button
              type="button"
              onClick={() => setSidebarOpen(false)}
              aria-label="Đóng thanh điều hướng"
              className="lg:hidden rounded p-1.5 text-ocean-text/60 hover:bg-ocean-surface hover:text-ocean-text focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary"
            >
              <X className="h-5 w-5" />
            </button>
          </div>

          <nav className="flex-1 overflow-y-auto px-2.5 py-3 space-y-2">
            {menuSections.standalone.map((item) => {
              const Icon = item.icon;
              return (
                <NavLink
                  key={item.to}
                  to={item.to}
                  title={item.label}
                  onClick={() => setSidebarOpen(false)}
                  className={({ isActive }) =>
                    `flex items-center gap-3 rounded-lg border px-3 py-2 min-h-[38px] text-sm font-medium transition-colors duration-fast focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary ${
                      sidebarCollapsed ? "lg:justify-center lg:px-0" : ""
                    } ${
                      isActive
                        ? "bg-ocean-surface-muted text-ocean-primary-strong border-ocean-primary/30 font-semibold"
                        : "border-transparent text-ocean-text/80 hover:bg-ocean-surface hover:text-ocean-primary-strong"
                    }`
                  }
                >
                  <Icon className="h-4 w-4 shrink-0" />
                  <span className={sidebarCollapsed ? "lg:hidden" : "truncate"}>
                    {item.label}
                  </span>
                </NavLink>
              );
            })}

            {menuSections.groups.map((group) => {
              const isOpen = Boolean(openGroups[group.id]);
              const hasActiveChild = group.id === activeGroupId;
              return (
                <div key={group.id} className="space-y-1">
                  <button
                    type="button"
                    onClick={() => toggleGroup(group.id)}
                    aria-expanded={isOpen}
                    className={`flex w-full items-center justify-between rounded-lg px-2.5 py-1.5 text-xs font-semibold uppercase tracking-wide transition-colors duration-fast focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary ${
                      sidebarCollapsed ? "lg:hidden" : ""
                    } ${
                      hasActiveChild
                        ? "text-ocean-primary-strong bg-ocean-surface/80"
                        : "text-ocean-text/55 hover:text-ocean-primary-strong hover:bg-ocean-surface/60"
                    }`}
                  >
                    <span className="truncate">{group.label}</span>
                    <ChevronDown
                      className={`h-3.5 w-3.5 shrink-0 transition-transform duration-fast ${
                        isOpen ? "rotate-0" : "-rotate-90"
                      }`}
                    />
                  </button>

                  {sidebarCollapsed && (
                    <div className="hidden lg:block mx-2 my-1 border-t border-ocean-border/10" />
                  )}

                  <div
                    className={`space-y-0.5 ${
                      isOpen ? "block" : sidebarCollapsed ? "hidden lg:block" : "hidden"
                    }`}
                  >
                    {group.items.map((item) => {
                      const Icon = item.icon;
                      return (
                        <NavLink
                          key={item.to}
                          to={item.to}
                          title={item.label}
                          onClick={() => setSidebarOpen(false)}
                          className={({ isActive }) =>
                            `flex items-center gap-3 rounded-lg border px-3 py-2 min-h-[38px] text-sm font-medium transition-colors duration-fast focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary ${
                              sidebarCollapsed ? "lg:justify-center lg:px-0" : ""
                            } ${
                              isActive
                                ? "bg-ocean-surface-muted text-ocean-primary-strong border-ocean-primary/30 font-semibold"
                                : "border-transparent text-ocean-text/80 hover:bg-ocean-surface hover:text-ocean-primary-strong"
                            }`
                          }
                        >
                          <Icon className="h-4 w-4 shrink-0" />
                          <span className={sidebarCollapsed ? "lg:hidden" : "truncate"}>
                            {item.label}
                          </span>
                        </NavLink>
                      );
                    })}
                  </div>
                </div>
              );
            })}
          </nav>

          <div className="border-t border-ocean-border/10 p-3">
            <button
              type="button"
              onClick={handleLogout}
              disabled={loggingOut}
              title="Đăng xuất"
              aria-label="Đăng xuất"
              className={`flex w-full items-center gap-2.5 rounded-lg px-3 py-2 min-h-[40px] text-sm font-medium text-ocean-text/80 hover:bg-ocean-surface hover:text-semantic-danger disabled:opacity-60 transition-colors duration-fast focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary ${
                sidebarCollapsed ? "lg:justify-center lg:px-0" : ""
              }`}
            >
              <LogOut className="h-4 w-4 shrink-0" />
              <span className={sidebarCollapsed ? "lg:hidden" : ""}>
                {loggingOut ? "Đang đăng xuất..." : "Đăng xuất"}
              </span>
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
                <span className="text-sm font-medium text-ocean-text/70 hidden sm:inline truncate">
                  {buildingInfo?.buildingName || "HomeHub BuildingCare"}
                  {buildingInfo?.buildingAddress
                    ? ` · ${buildingInfo.buildingAddress}`
                    : " · Hệ thống quản lý vận hành"}
                </span>
              </>
            )}
          </div>

          <div className="flex items-center gap-3 sm:gap-4 shrink-0">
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
          className={`flex-1 min-w-0 p-4 sm:p-6 max-w-7xl w-full mx-auto ${
            isNative ? "hh-native-main-pb" : "pb-24"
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
