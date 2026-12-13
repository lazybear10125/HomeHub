import { isNativePlatform } from './runtime.js';

const WEB_SESSION_HINT_KEY = 'bc_has_session';
const SECURE_KEY_PREFIX = 'homehub_secure_';
const REFRESH_TOKEN_KEY = 'refresh_token';

let secureStorageInitPromise = null;

async function getNativeSecureStorage() {
  if (!isNativePlatform()) {
    return null;
  }
  if (!secureStorageInitPromise) {
    secureStorageInitPromise = import('@aparajita/capacitor-secure-storage')
      .then(async ({ SecureStorage, KeychainAccess }) => {
        await SecureStorage.setKeyPrefix(SECURE_KEY_PREFIX);
        await SecureStorage.setSynchronize(false);
        await SecureStorage.setDefaultKeychainAccess(
          KeychainAccess.afterFirstUnlockThisDeviceOnly
        );
        // Wrap Capacitor Proxy in a plain object so Promise resolution never probes Proxy.then()
        return { plugin: SecureStorage };
      })
      .catch((err) => {
        secureStorageInitPromise = null;
        throw err;
      });
  }
  return secureStorageInitPromise;
}

function scrubSensitiveWebStorageOnNative() {
  if (!isNativePlatform() || typeof window === 'undefined') {
    return;
  }
  try {
    window.localStorage.removeItem(WEB_SESSION_HINT_KEY);
    window.localStorage.removeItem('refreshToken');
    window.localStorage.removeItem('accessToken');
    window.localStorage.removeItem('bc_refresh_token');
  } catch {
    // Ignore storage access errors in restricted WebViews
  }
}

/**
 * Auth Secret & Session Hint Adapter:
 * - Native (Android/iOS): Stores refresh token in hardware-backed Secure Storage
 *   (Android Keystore / iOS Keychain) and NEVER stores auth tokens in localStorage.
 * - Web: Uses HttpOnly cookie managed by Spring Boot; only stores a non-sensitive
 *   boolean hint ('bc_has_session' = '1') in localStorage to avoid noisy 401s for guests.
 */
export const secureAuthStorage = {
  async getRefreshToken() {
    if (!isNativePlatform()) {
      return null;
    }
    scrubSensitiveWebStorageOnNative();
    try {
      const { plugin: store } = (await getNativeSecureStorage()) || {};
      const token = await store?.getItem(REFRESH_TOKEN_KEY);
      return token && String(token).trim() ? String(token).trim() : null;
    } catch {
      return null;
    }
  },

  async setRefreshToken(token) {
    if (!isNativePlatform()) {
      return;
    }
    scrubSensitiveWebStorageOnNative();
    const { plugin: store } = (await getNativeSecureStorage()) || {};
    if (!store) return;
    if (!token || !String(token).trim()) {
      await store.removeItem(REFRESH_TOKEN_KEY).catch(() => {});
      return;
    }
    await store.setItem(REFRESH_TOKEN_KEY, String(token).trim());
  },

  async hasActiveSession() {
    if (isNativePlatform()) {
      const refresh = await this.getRefreshToken();
      return Boolean(refresh);
    }
    if (typeof window === 'undefined') {
      return false;
    }
    try {
      return window.localStorage.getItem(WEB_SESSION_HINT_KEY) === '1';
    } catch {
      return false;
    }
  },

  async markWebSessionHint(active) {
    if (isNativePlatform()) {
      scrubSensitiveWebStorageOnNative();
      return;
    }
    if (typeof window === 'undefined') {
      return;
    }
    try {
      if (active) {
        window.localStorage.setItem(WEB_SESSION_HINT_KEY, '1');
      } else {
        window.localStorage.removeItem(WEB_SESSION_HINT_KEY);
      }
    } catch {
      // Ignore quota/privacy mode errors
    }
  },

  async clearAllAuthSecrets() {
    if (isNativePlatform()) {
      scrubSensitiveWebStorageOnNative();
      try {
        const { plugin: store } = (await getNativeSecureStorage()) || {};
        await store?.removeItem(REFRESH_TOKEN_KEY);
      } catch {
        // Ignore missing key errors
      }
      return;
    }
    await this.markWebSessionHint(false);
  },
};

/**
 * Non-sensitive UI Preferences Adapter (e.g., remembered username, UI toggles).
 * Never pass tokens or credentials to appPreferences.
 */
export const appPreferences = {
  async get(key) {
    if (!key) return null;
    if (isNativePlatform()) {
      try {
        const { Preferences } = await import('@capacitor/preferences');
        const { value } = await Preferences.get({ key });
        return value ?? null;
      } catch {
        return null;
      }
    }
    if (typeof window === 'undefined') return null;
    try {
      return window.localStorage.getItem(key);
    } catch {
      return null;
    }
  },

  async set(key, value) {
    if (!key) return;
    if (isNativePlatform()) {
      try {
        const { Preferences } = await import('@capacitor/preferences');
        if (value === null || value === undefined || value === '') {
          await Preferences.remove({ key });
        } else {
          await Preferences.set({ key, value: String(value) });
        }
      } catch {
        // Ignore
      }
      return;
    }
    if (typeof window === 'undefined') return;
    try {
      if (value === null || value === undefined || value === '') {
        window.localStorage.removeItem(key);
      } else {
        window.localStorage.setItem(key, String(value));
      }
    } catch {
      // Ignore
    }
  },

  async remove(key) {
    return this.set(key, null);
  },
};
