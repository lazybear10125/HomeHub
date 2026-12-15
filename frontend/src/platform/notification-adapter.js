import { registerPlugin } from '@capacitor/core';
import { getPlatform, isNativePlatform } from './runtime.js';

const HomeHubDocument = registerPlugin('HomeHubDocument');

let pushInitialized = false;
let latestPushToken = null;
const cleanups = [];

async function isNativePushConfigured() {
  if (getPlatform() !== 'android') {
    return true;
  }
  try {
    const res = await HomeHubDocument.isPushConfigured();
    return Boolean(res?.configured);
  } catch {
    return false;
  }
}

function nextNotificationId() {
  return Math.floor((Date.now() % 2000000000) + Math.random() * 1000);
}

/**
 * Unified Notification Platform Adapter (Push + Local/Browser Notifications).
 * - On Android & iOS: Checks/requests permissions and configures @capacitor/push-notifications
 *   + @capacitor/local-notifications. Degrades gracefully if FCM google-services.json / APNs
 *   entitlement is not provisioned in local debug builds.
 * - On Web: Uses the standard Browser Notification API safely.
 */
export const notificationAdapter = {
  getPushToken() {
    return latestPushToken;
  },

  async checkPermission() {
    if (isNativePlatform()) {
      try {
        const { LocalNotifications } = await import('@capacitor/local-notifications');
        const status = await LocalNotifications.checkPermissions();
        return status?.display || 'prompt';
      } catch {
        return 'prompt';
      }
    }
    if (typeof window === 'undefined' || !('Notification' in window)) {
      return 'unavailable';
    }
    return window.Notification.permission;
  },

  async requestPermission() {
    if (isNativePlatform()) {
      let granted = false;
      try {
        const { LocalNotifications } = await import('@capacitor/local-notifications');
        const localPerm = await LocalNotifications.requestPermissions();
        granted = localPerm?.display === 'granted';
      } catch {
        // Ignore if plugin unavailable
      }
      try {
        if (await isNativePushConfigured()) {
          const { PushNotifications } = await import('@capacitor/push-notifications');
          const pushPerm = await PushNotifications.requestPermissions();
          if (pushPerm?.receive === 'granted') {
            granted = true;
            await PushNotifications.register().catch(() => {});
          }
        }
      } catch {
        // FCM/APNs config may be absent in debug builds; local notifications remain active
      }
      return granted ? 'granted' : 'denied';
    }

    if (typeof window === 'undefined' || !('Notification' in window)) {
      return 'unavailable';
    }
    if (window.Notification.permission === 'granted') {
      return 'granted';
    }
    try {
      return await window.Notification.requestPermission();
    } catch {
      return window.Notification.permission;
    }
  },

  async initialize({ onPushNotification, onNotificationTap } = {}) {
    if (!isNativePlatform() || pushInitialized) {
      return;
    }
    pushInitialized = true;

    try {
      const { LocalNotifications } = await import('@capacitor/local-notifications');
      const tapSub = await LocalNotifications.addListener(
        'localNotificationActionPerformed',
        (action) => {
          onNotificationTap?.(action?.notification?.extra || {});
        }
      );
      cleanups.push(() => tapSub.remove());
    } catch {
      // Ignore
    }

    try {
      if (await isNativePushConfigured()) {
        const { PushNotifications } = await import('@capacitor/push-notifications');
        const perm = await PushNotifications.checkPermissions();
        if (perm?.receive === 'granted') {
          await PushNotifications.register().catch(() => {});
        }

        const regSub = await PushNotifications.addListener('registration', (token) => {
          latestPushToken = token?.value || null;
        });
        const recvSub = await PushNotifications.addListener(
          'pushNotificationReceived',
          (notification) => {
            onPushNotification?.(notification);
          }
        );
        const actSub = await PushNotifications.addListener(
          'pushNotificationActionPerformed',
          (action) => {
            onNotificationTap?.(action?.notification?.data || {});
          }
        );
        cleanups.push(
          () => regSub.remove(),
          () => recvSub.remove(),
          () => actSub.remove()
        );
      }
    } catch {
      // Graceful fallback when native push service credentials are not bundled yet
    }
  },

  async showAlertNotification({ title, body, extra = {}, onlyWhenBackground = true } = {}) {
    if (!title && !body) return;
    const isHidden =
      typeof document !== 'undefined' && document.visibilityState === 'hidden';
    if (onlyWhenBackground && !isHidden && !isNativePlatform()) {
      return;
    }

    if (isNativePlatform()) {
      if (onlyWhenBackground && !isHidden) {
        return;
      }
      try {
        const { LocalNotifications } = await import('@capacitor/local-notifications');
        const perm = await LocalNotifications.checkPermissions();
        if (perm?.display !== 'granted') return;
        await LocalNotifications.schedule({
          notifications: [
            {
              id: nextNotificationId(),
              title: title || 'HomeHub',
              body: body || '',
              extra,
            },
          ],
        });
      } catch {
        // Ignore notification errors
      }
      return;
    }

    if (
      typeof window !== 'undefined' &&
      'Notification' in window &&
      window.Notification.permission === 'granted'
    ) {
      try {
        const notif = new window.Notification(title || 'HomeHub', {
          body: body || '',
          icon: '/logo-homehub.svg',
        });
        notif.onclick = () => {
          window.focus?.();
          if (extra?.roomId) {
            window.dispatchEvent(
              new CustomEvent('homehub:open-chat-room', { detail: { roomId: extra.roomId } })
            );
          }
        };
      } catch {
        // Ignore browser notification errors
      }
    }
  },

  async dispose() {
    while (cleanups.length > 0) {
      const fn = cleanups.pop();
      try {
        await fn?.();
      } catch {
        // Ignore
      }
    }
    pushInitialized = false;
  },
};
