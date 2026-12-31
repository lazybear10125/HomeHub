import { useEffect, useState } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { Bell, ChevronDown, LogOut, Menu, PanelLeftClose, PanelLeftOpen, X } from 'lucide-react';
import { useAuth } from '../contexts/auth-context';
import { communicationApi, usersApi } from '../services/endpoints';
import { ROLE_LABELS } from '../utils/formatters';
import { getMenuSections } from '../routes/navigation';
import { HomeHubLogo } from '../components/home-hub-logo';
import { NetworkStatusBanner } from '../components/network-status-banner';
import { FloatingChatWidget } from '../components/chat/floating-chat-widget';
import { NativeBottomNav } from '../components/navigation/native-bottom-nav';
import { isNativePlatform } from '../platform';

const SIDEBAR_COLLAPSED_KEY = 'hh_sidebar_collapsed';

export function PortalLayout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [sidebarCollapsed, setSidebarCollapsed] = useState(() => {
    try {
      return window.localStorage.getItem(SIDEBAR_COLLAPSED_KEY) === '1';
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
  const menuItems = [...menuSections.standalone, ...menuSections.groups.flatMap((g) => g.items)];
  const activeMenuItem = menuItems.find((item) => location.pathname.startsWith(item.to));
  const activeGroupId =
    menuSections.groups.find((g) => g.items.some((item) => location.pathname.startsWith(item.to)))
      ?.id || null;

  const [openGroups, setOpenGroups] = useState(() => {
    const initial = {};
    const firstId = activeGroupId || menuSections.groups[0]?.id;
    if (firstId) initial[firstId] = true;
    return initial;
  });

  useEffect(() => {
    if (activeGroupId) {
      setOpenGroups((prev) => (prev[activeGroupId] ? prev : { ...prev, [activeGroupId]: true }));
    }
  }, [activeGroupId]);

  const toggleGroup = (groupId) => {
    setOpenGroups((prev) => ({ ...prev, [groupId]: !prev[groupId] }));
  };

  const toggleSidebarCollapsed = () => {
    setSidebarCollapsed((prev) => {
      const next = !prev;
      try {
        window.localStorage.setItem(SIDEBAR_COLLAPSED_KEY, next ? '1' : '0');
      } catch {
        // ignore storage errors
      }
      return next;
    });
  };
  const profilePath =
    roles.includes('ADMIN') || roles.includes('MANAGER')
      ? '/admin/profile'
      : roles.includes('ACCOUNTANT')
        ? '/accountant/profile'
        : roles.includes('TECHNICIAN')
          ? '/technician/profile'
          : '/resident/profile';
  const notificationsPath =
    roles.includes('ADMIN') || roles.includes('MANAGER')
      ? '/admin/notifications'
      : roles.includes('ACCOUNTANT')
        ? '/accountant/notifications'
        : roles.includes('TECHNICIAN')
          ? '/technician/notifications'
          : '/resident/notifications';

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
    window.addEventListener('homehub:notifications-updated', refreshUnread);
    const timer = window.setInterval(refreshUnread, 30000);
    return () => {
      active = false;
      window.removeEventListener('homehub:notifications-updated', refreshUnread);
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
      navigate('/login', { replace: true });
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
            sidebarCollapsed ? 'w-64 lg:w-[72px]' : 'w-64'
          } ${sidebarOpen ? 'translate-x-0' : '-translate-x-full'}`}
        >
          <div
            className={`flex items-center border-b border-ocean-border/10 py-4 ${
              sidebarCollapsed
                ? 'justify-between px-4 lg:justify-center lg:px-2'
                : 'justify-between px-4'
            }`}
          >
            <div className={sidebarCollapsed ? 'lg:hidden' : ''}>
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
              className="lg:hidden flex min-h-[44px] min-w-[44px] items-center justify-center rounded p-1.5 text-ocean-text/60 hover:bg-ocean-surface hover:text-ocean-text focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary"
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
                    `flex items-center gap-3 rounded-lg border px-3 py-2 min-h-[44px] lg:min-h-[38px] text-sm font-medium transition-colors duration-fast focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary ${
                      sidebarCollapsed ? 'lg:justify-center lg:px-0' : ''
                    } ${
                      isActive
                        ? 'bg-ocean-surface-muted text-ocean-primary-strong border-ocean-primary/30 font-semibold'
                        : 'border-transparent text-ocean-text/80 hover:bg-ocean-surface hover:text-ocean-primary-strong'
                    }`
                  }
                >
                  <Icon className="h-4 w-4 shrink-0" />
                  <span className={sidebarCollapsed ? 'lg:hidden' : 'truncate'}>{item.label}</span>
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
                    className={`flex w-full items-center justify-between rounded-lg px-2.5 py-1.5 min-h-[44px] lg:min-h-0 text-xs font-semibold uppercase tracking-wide transition-colors duration-fast focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary ${
                      sidebarCollapsed ? 'lg:hidden' : ''
                    } ${
                      hasActiveChild
                        ? 'text-ocean-primary-strong bg-ocean-surface/80'
                        : 'text-ocean-text/55 hover:text-ocean-primary-strong hover:bg-ocean-surface/60'
                    }`}
                  >
                    <span className="truncate">{group.label}</span>
                    <ChevronDown
                      className={`h-3.5 w-3.5 shrink-0 transition-transform duration-fast ${
                        isOpen ? 'rotate-0' : '-rotate-90'
                      }`}
                    />
                  </button>

                  {sidebarCollapsed && (
                    <div className="hidden lg:block mx-2 my-1 border-t border-ocean-border/10" />
                  )}

                  <div
                    className={`space-y-0.5 ${
                      isOpen ? 'block' : sidebarCollapsed ? 'hidden lg:block' : 'hidden'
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
                            `flex items-center gap-3 rounded-lg border px-3 py-2 min-h-[44px] lg:min-h-[38px] text-sm font-medium transition-colors duration-fast focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary ${
                              sidebarCollapsed ? 'lg:justify-center lg:px-0' : ''
                            } ${
                              isActive
                                ? 'bg-ocean-surface-muted text-ocean-primary-strong border-ocean-primary/30 font-semibold'
                                : 'border-transparent text-ocean-text/80 hover:bg-ocean-surface hover:text-ocean-primary-strong'
                            }`
                          }
                        >
                          <Icon className="h-4 w-4 shrink-0" />
                          <span className={sidebarCollapsed ? 'lg:hidden' : 'truncate'}>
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
              className={`flex w-full items-center gap-2.5 rounded-lg px-3 py-2 min-h-[44px] lg:min-h-[40px] text-sm font-medium text-ocean-text/80 hover:bg-ocean-surface hover:text-semantic-danger disabled:opacity-60 transition-colors duration-fast focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary ${
                sidebarCollapsed ? 'lg:justify-center lg:px-0' : ''
              }`}
            >
              <LogOut className="h-4 w-4 shrink-0" />
              <span className={sidebarCollapsed ? 'lg:hidden' : ''}>
                {loggingOut ? 'Đang đăng xuất...' : 'Đăng xuất'}
              </span>
            </button>
          </div>
        </aside>
      )}

      <div className="flex-1 flex flex-col min-w-0">
        <header
          className={`sticky top-0 z-20 bg-white border-b border-ocean-border/15 px-4 sm:px-6 flex items-center justify-between gap-4 ${
            isNative ? 'hh-safe-pt pb-2.5' : 'py-3'
          }`}
        >
          <div className="flex min-w-0 items-center gap-3">
            {isNative ? (
              <HomeHubLogo
                size={32}
                showText
                subtitle={activeMenuItem?.label || buildingInfo?.buildingName || 'BuildingCare'}
              />
            ) : (
              <>
                <button
                  type="button"
                  onClick={() => setSidebarOpen(true)}
                  aria-label="Mở thanh điều hướng"
                  className="lg:hidden flex min-h-[44px] min-w-[44px] items-center justify-center rounded-lg p-2 text-ocean-text/75 hover:bg-ocean-surface focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary"
                >
                  <Menu className="h-5 w-5" />
                </button>
                <span className="text-sm font-medium text-ocean-text/70 hidden sm:inline truncate">
                  {buildingInfo?.buildingName || 'HomeHub BuildingCare'}
                  {buildingInfo?.buildingAddress
                    ? ` · ${buildingInfo.buildingAddress}`
                    : ' · Hệ thống quản lý vận hành'}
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

            <Link to={profilePath} className="text-right hover:opacity-85 transition-opacity">
              <div className="text-xs sm:text-sm font-semibold text-ocean-text max-w-[130px] sm:max-w-none truncate">
                {user?.fullName}
              </div>
              <div className="text-[11px] sm:text-xs text-ocean-text/65 max-w-[130px] sm:max-w-none truncate">
                {(user?.roles || []).map((r) => ROLE_LABELS[r] || r).join(', ')}
              </div>
            </Link>
          </div>
        </header>

        <NetworkStatusBanner />

        <main
          className={`flex-1 min-w-0 p-4 sm:p-6 max-w-7xl w-full mx-auto ${
            isNative ? 'hh-native-main-pb' : 'pb-24'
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
