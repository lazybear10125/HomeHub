export {
  getAppEnvironment,
  getPlatform,
  isAndroid,
  isIOS,
  isNativePlatform,
  isNativeWebViewLocation,
  isWeb,
} from './runtime.js';
export { appPreferences, secureAuthStorage } from './secure-storage.js';
export { mediaAdapter } from './media-adapter.js';
export { fileAdapter } from './file-adapter.js';
export { notificationAdapter } from './notification-adapter.js';
export { initializePlatformShell } from './lifecycle-adapter.js';
