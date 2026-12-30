import { Capacitor } from '@capacitor/core';

/**
 * Unified Platform Runtime Detector (Web, Android, iOS, and Node test runner).
 */
export function getPlatform(overridePlatform) {
  if (overridePlatform) {
    return String(overridePlatform).toLowerCase();
  }
  if (typeof window === 'undefined') {
    return 'web';
  }
  try {
    const detected = Capacitor.getPlatform();
    if (detected === 'android' || detected === 'ios') {
      return detected;
    }
  } catch {
    // Fallback below
  }
  try {
    const winDetected = window.Capacitor?.getPlatform?.();
    if (winDetected === 'android' || winDetected === 'ios') {
      return winDetected;
    }
  } catch {
    // Fallback below
  }
  const protocol = window.location?.protocol || '';
  if (protocol === 'capacitor:' || protocol === 'ionic:') {
    return 'ios';
  }
  return 'web';
}

export function isNativePlatform(overridePlatform) {
  const platform = getPlatform(overridePlatform);
  if (platform === 'android' || platform === 'ios') {
    return true;
  }
  if (typeof window !== 'undefined') {
    try {
      return Boolean(Capacitor.isNativePlatform());
    } catch {
      return false;
    }
  }
  return false;
}

export function isAndroid() {
  return getPlatform() === 'android';
}

export function isIOS() {
  return getPlatform() === 'ios';
}

export function isWeb() {
  return !isNativePlatform();
}

export function getAppEnvironment(envOverride) {
  const env = envOverride || import.meta?.env || {};
  const explicit = String(env.VITE_APP_ENV || '')
    .trim()
    .toLowerCase();
  if (explicit === 'production' || explicit === 'development') {
    return explicit;
  }
  return env.PROD ? 'production' : 'development';
}

export function isNativeWebViewLocation(loc) {
  if (!loc) return false;
  const protocol = String(loc.protocol || '').toLowerCase();
  if (protocol === 'capacitor:' || protocol === 'ionic:') {
    return true;
  }
  return isNativePlatform();
}
