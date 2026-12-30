import { getPlatform, isNativePlatform } from './runtime.js';

let shellInitialized = false;
let lastRootBackAt = 0;

function showExitHintToast() {
  if (typeof document === 'undefined') return;
  const existing = document.getElementById('hh-back-exit-toast');
  if (existing) return;
  const el = document.createElement('div');
  el.id = 'hh-back-exit-toast';
  el.textContent = 'Nhấn Quay lại lần nữa để thu gọn ứng dụng';
  el.style.cssText =
    'position:fixed;bottom:84px;left:50%;transform:translateX(-50%);z-index:10100;background:rgba(13,17,23,0.88);color:#fff;padding:8px 14px;border-radius:999px;font-size:12px;font-weight:500;pointer-events:none;box-shadow:0 8px 20px rgba(0,0,0,0.22);';
  document.body.appendChild(el);
  window.setTimeout(() => {
    el.remove();
  }, 1800);
}

function isElementVisible(el) {
  if (!(el instanceof HTMLElement)) return false;
  if (!el.isConnected) return false;
  let current = el;
  while (current && current !== document.body) {
    const style = window.getComputedStyle(current);
    if (style.display === 'none' || style.visibility === 'hidden' || style.opacity === '0') {
      return false;
    }
    current = current.parentElement;
  }
  const rect = el.getBoundingClientRect();
  return rect.width > 0 && rect.height > 0;
}

/**
 * Handles Android hardware Back button in priority order:
 * 1) Open SweetAlert2 modal -> close
 * 2) Top-most modal / lightbox / bottom sheet ([data-hh-modal-close="true"]) -> close
 * 3) Mobile Floating Chat inside conversation -> return to room list
 * 4) Open Floating Chat window -> close window
 * 5) Router history (history.state.idx > 0 or canGoBack) -> history.back()
 * 6) At root screen -> require double-press within 2s before minimizing app
 */
export function handleAndroidHardwareBack({ canGoBack = false, onMinimize } = {}) {
  if (typeof document === 'undefined' || typeof window === 'undefined') {
    return 'noop';
  }

  const swalContainer = document.querySelector('.swal2-container');
  if (swalContainer) {
    const cancelBtn = swalContainer.querySelector('.swal2-cancel');
    const closeIcon = swalContainer.querySelector('.swal2-close');
    const confirmBtn = swalContainer.querySelector('.swal2-confirm');
    if (isElementVisible(cancelBtn)) {
      cancelBtn.click();
      return 'closed-swal';
    }
    if (isElementVisible(closeIcon)) {
      closeIcon.click();
      return 'closed-swal';
    }
    window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
    if (isElementVisible(confirmBtn) && swalContainer.isConnected) {
      confirmBtn.click();
    }
    return 'closed-swal';
  }

  const modalCloseButtons = Array.from(
    document.querySelectorAll('[data-hh-modal-close="true"]'),
  ).filter((el) => isElementVisible(el));
  if (modalCloseButtons.length > 0) {
    modalCloseButtons[modalCloseButtons.length - 1].click();
    return 'closed-modal';
  }

  const chatBackToListBtn = document.querySelector('[aria-label="Quay lại danh sách nhóm"]');
  if (isElementVisible(chatBackToListBtn)) {
    chatBackToListBtn.click();
    return 'chat-back-to-list';
  }

  const chatCloseBtn = document.querySelector('[aria-label="Đóng cửa sổ Chat"]');
  if (isElementVisible(chatCloseBtn)) {
    chatCloseBtn.click();
    return 'closed-chat';
  }

  const routerIdx = Number(window.history.state?.idx ?? 0);
  if (routerIdx > 0 || (canGoBack && window.history.length > 1)) {
    window.history.back();
    return 'history-back';
  }

  const now = Date.now();
  if (now - lastRootBackAt < 2000) {
    lastRootBackAt = 0;
    onMinimize?.();
    return 'minimized';
  }
  lastRootBackAt = now;
  showExitHintToast();
  return 'exit-prompt';
}

/**
 * Unified Lifecycle, Keyboard, StatusBar, Network & PWA Shell Adapter.
 * - Web: Registers service worker (/sw.js) in production without touching mobile code.
 * - Android/iOS: Disables web service worker, sets platform CSS classes & safe-area hooks,
 *   manages StatusBar/SplashScreen, tracks virtual keyboard height, syncs network status,
 *   and handles Android hardware Back button + foreground resume events.
 */
export async function initializePlatformShell() {
  if (typeof window === 'undefined' || shellInitialized) {
    return;
  }
  shellInitialized = true;

  const platform = getPlatform();
  const native = isNativePlatform();

  if (typeof document !== 'undefined') {
    document.documentElement.dataset.platform = platform;
    document.documentElement.dataset.native = native ? 'true' : 'false';
  }

  if (!native) {
    if (import.meta.env.PROD && 'serviceWorker' in navigator) {
      window.addEventListener('load', () => {
        navigator.serviceWorker.register('/sw.js').catch(() => {});
      });
    }
    return;
  }

  // On Native APK/IPA, assets are bundled locally; ensure no stale Service Worker intercepts WebView
  if ('serviceWorker' in navigator) {
    navigator.serviceWorker
      .getRegistrations()
      .then((regs) => regs.forEach((r) => r.unregister()))
      .catch(() => {});
  }

  // StatusBar & SplashScreen setup
  try {
    const { StatusBar, Style } = await import('@capacitor/status-bar');
    await StatusBar.setOverlaysWebView({ overlay: false }).catch(() => {});
    await StatusBar.setBackgroundColor({ color: '#007d9c' }).catch(() => {});
    await StatusBar.setStyle({ style: Style.Dark }).catch(() => {});
  } catch {
    // Ignore on unsupported devices
  }

  try {
    const { SplashScreen } = await import('@capacitor/splash-screen');
    await SplashScreen.hide().catch(() => {});
  } catch {
    // Ignore
  }

  // Virtual Keyboard tracking for chat composer & forms on small screens
  try {
    const { Keyboard } = await import('@capacitor/keyboard');
    await Keyboard.addListener('keyboardWillShow', (info) => {
      const height = Number(info?.keyboardHeight || 0);
      document.documentElement.style.setProperty('--hh-keyboard-height', `${height}px`);
      document.documentElement.dataset.keyboardOpen = 'true';
    });
    await Keyboard.addListener('keyboardWillHide', () => {
      document.documentElement.style.setProperty('--hh-keyboard-height', '0px');
      document.documentElement.dataset.keyboardOpen = 'false';
    });
  } catch {
    // Ignore
  }

  // Native Network status bridge -> standard window online/offline events
  try {
    const { Network } = await import('@capacitor/network');
    const initialStatus = await Network.getStatus().catch(() => null);
    if (initialStatus && initialStatus.connected === false) {
      window.dispatchEvent(new Event('offline'));
    }
    await Network.addListener('networkStatusChange', (status) => {
      window.dispatchEvent(new Event(status?.connected ? 'online' : 'offline'));
    });
  } catch {
    // Ignore
  }

  // App foreground resume & Android hardware back button handling
  try {
    const { App: CapApp } = await import('@capacitor/app');
    await CapApp.addListener('appStateChange', ({ isActive }) => {
      if (isActive) {
        window.dispatchEvent(new Event('online'));
        window.dispatchEvent(new Event('homehub:app-resumed'));
        window.dispatchEvent(new Event('homehub:notifications-updated'));
      }
    });

    await CapApp.addListener('backButton', ({ canGoBack }) => {
      handleAndroidHardwareBack({
        canGoBack,
        onMinimize: () => {
          CapApp.minimizeApp().catch(() => {});
        },
      });
    });

    await CapApp.addListener('appUrlOpen', ({ url }) => {
      if (!url || typeof window === 'undefined') return;
      try {
        const parsed = new URL(url);
        let path = `${parsed.pathname || ''}${parsed.search || ''}${parsed.hash || ''}`;
        if (parsed.protocol === 'com.homehub.buildingcare:' && parsed.host) {
          path = `/${parsed.host}${path === '/' ? '' : path}`;
        }
        if (path && path.startsWith('/')) {
          window.dispatchEvent(new CustomEvent('homehub:deep-link', { detail: { path } }));
        }
      } catch {
        // Ignore malformed deep link URLs
      }
    });
  } catch {
    // Ignore
  }
}
