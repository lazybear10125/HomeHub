import { useState } from 'react';
import { NavLink, useLocation } from 'react-router-dom';
import {
  Bot,
  CreditCard,
  FileText,
  Gauge,
  Home,
  LayoutGrid,
  LogOut,
  MessageSquareWarning,
  Receipt,
  Users,
  Wrench,
  X,
} from 'lucide-react';

import { getPrimaryBottomTabSpecs } from '../../platform/navigation-tabs.js';

const ICON_MAP = {
  home: Home,
  users: Users,
  complaint: MessageSquareWarning,
  invoice: FileText,
  gauge: Gauge,
  payment: CreditCard,
  wrench: Wrench,
  receipt: Receipt,
  bot: Bot,
};

export function getPrimaryBottomTabs(roles = []) {
  return getPrimaryBottomTabSpecs(roles).map((spec) => ({
    ...spec,
    icon: ICON_MAP[spec.iconKey] || Home,
  }));
}

export function NativeBottomNav({ roles = [], allMenuItems = [], onLogout, loggingOut = false }) {
  const [sheetOpen, setSheetOpen] = useState(false);
  const location = useLocation();
  const primaryTabs = getPrimaryBottomTabs(roles);
  const primaryPaths = new Set(primaryTabs.map((t) => t.to));
  const isSecondaryRouteActive = !primaryPaths.has(location.pathname);

  return (
    <>
      {sheetOpen && (
        <div
          className="fixed inset-0 z-[8800] flex flex-col justify-end bg-black/45 backdrop-blur-xs"
          onClick={() => setSheetOpen(false)}
        >
          <div
            className="max-h-[80dvh] w-full rounded-t-2xl border-t border-ocean-border/15 bg-white shadow-2xl flex flex-col overflow-hidden hh-safe-pb"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between border-b border-ocean-border/10 px-4 py-3.5">
              <div>
                <h2 className="text-sm font-semibold text-ocean-text">Danh mục chức năng</h2>
                <p className="text-xs text-ocean-text/60">Truy cập toàn bộ nghiệp vụ HomeHub</p>
              </div>
              <button
                type="button"
                data-hh-modal-close="true"
                onClick={() => setSheetOpen(false)}
                aria-label="Đóng danh mục"
                className="rounded-lg p-1.5 text-ocean-text/65 hover:bg-ocean-surface"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <div className="flex-1 overflow-y-auto p-3 grid grid-cols-2 gap-2">
              {allMenuItems.map((item) => {
                const Icon = item.icon;
                return (
                  <NavLink
                    key={item.to}
                    to={item.to}
                    onClick={() => setSheetOpen(false)}
                    className={({ isActive }) =>
                      `flex items-center gap-2.5 rounded-xl border px-3 py-2.5 text-xs font-medium transition-colors ${
                        isActive
                          ? 'border-ocean-primary/35 bg-ocean-surface-muted text-ocean-primary-strong font-semibold'
                          : 'border-ocean-border/12 bg-ocean-surface/40 text-ocean-text/85 hover:bg-ocean-surface'
                      }`
                    }
                  >
                    <Icon className="h-4 w-4 shrink-0 text-ocean-primary" />
                    <span className="truncate">{item.label}</span>
                  </NavLink>
                );
              })}
            </div>

            <div className="border-t border-ocean-border/10 p-3">
              <button
                type="button"
                onClick={() => {
                  setSheetOpen(false);
                  onLogout?.();
                }}
                disabled={loggingOut}
                className="flex w-full items-center justify-center gap-2 rounded-xl border border-red-200 bg-red-50/70 px-4 py-2.5 text-xs font-semibold text-semantic-danger hover:bg-red-100 disabled:opacity-60"
              >
                <LogOut className="h-4 w-4" />
                <span>{loggingOut ? 'Đang đăng xuất...' : 'Đăng xuất tài khoản'}</span>
              </button>
            </div>
          </div>
        </div>
      )}

      <nav
        aria-label="Điều hướng di động HomeHub"
        className="hh-hide-on-keyboard hh-safe-pb fixed inset-x-0 bottom-0 z-[8500] border-t border-ocean-border/15 bg-white/95 backdrop-blur-md shadow-[0_-4px_20px_-8px_rgba(14,45,61,0.14)]"
      >
        <div className="mx-auto grid h-16 max-w-lg grid-cols-5 items-center px-1">
          {primaryTabs.map((tab) => {
            const Icon = tab.icon;
            return (
              <NavLink
                key={tab.to}
                to={tab.to}
                className={({ isActive }) =>
                  `flex flex-col items-center justify-center gap-1 rounded-xl py-1.5 text-[11px] transition-colors ${
                    isActive
                      ? 'font-semibold text-ocean-primary'
                      : 'font-medium text-ocean-text/60 hover:text-ocean-text'
                  }`
                }
              >
                <Icon className="h-5 w-5" />
                <span className="max-w-[68px] truncate">{tab.label}</span>
              </NavLink>
            );
          })}

          <button
            type="button"
            onClick={() => setSheetOpen((v) => !v)}
            aria-expanded={sheetOpen}
            className={`flex flex-col items-center justify-center gap-1 rounded-xl py-1.5 text-[11px] transition-colors ${
              sheetOpen || isSecondaryRouteActive
                ? 'font-semibold text-ocean-primary'
                : 'font-medium text-ocean-text/60 hover:text-ocean-text'
            }`}
          >
            <LayoutGrid className="h-5 w-5" />
            <span>Tiện ích</span>
          </button>
        </div>
      </nav>
    </>
  );
}
