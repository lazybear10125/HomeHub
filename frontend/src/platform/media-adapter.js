import { isNativePlatform } from './runtime.js';

function isUserCancellationError(err) {
  const msg = String(err?.message || err || '').toLowerCase();
  return (
    msg.includes('cancel') ||
    msg.includes('no image picked') ||
    (msg.includes('user denied') === false && msg.includes('dismissed'))
  );
}

function normalizeMimeFromFormat(format) {
  const fmt = String(format || 'jpeg').toLowerCase();
  if (fmt === 'png') return { mime: 'image/png', ext: 'png' };
  if (fmt === 'webp') return { mime: 'image/webp', ext: 'webp' };
  return { mime: 'image/jpeg', ext: 'jpg' };
}

async function nativePhotoToFile(photo, index = 0) {
  if (!photo?.webPath) {
    throw new Error('Không thể đọc dữ liệu ảnh từ thiết bị');
  }
  const response = await fetch(photo.webPath);
  const blob = await response.blob();
  const { mime, ext } = normalizeMimeFromFormat(photo.format);
  const contentType = blob.type && blob.type.startsWith('image/') ? blob.type : mime;
  const fileName = `homehub_${Date.now()}_${index}.${ext}`;
  return new File([blob], fileName, { type: contentType });
}

/**
 * Camera & Photo Library Platform Adapter.
 * - Checks and requests Camera/Photos permissions on Android & iOS before opening picker/camera.
 * - Returns standard Web File objects so upload services and Gemini AI Vision work identically.
 * - On Web, returns null from native helpers so callers use standard <input type="file"> smoothly.
 */
export const mediaAdapter = {
  isNativeMediaSupported() {
    return isNativePlatform();
  },

  async ensurePermissions(required = ['camera', 'photos']) {
    if (!isNativePlatform()) {
      if (
        required.includes('camera') &&
        typeof navigator !== 'undefined' &&
        navigator.permissions?.query
      ) {
        try {
          const status = await navigator.permissions.query({ name: 'camera' });
          if (status.state === 'denied') {
            throw new Error(
              'Quyền truy cập Camera đã bị chặn trên trình duyệt. Vui lòng cấp quyền trong cài đặt trang web.',
            );
          }
        } catch (err) {
          if (String(err?.message || '').includes('Quyền truy cập Camera')) {
            throw err;
          }
        }
      }
      return true;
    }

    const { Camera } = await import('@capacitor/camera');
    let perms = await Camera.checkPermissions();

    const needsRequest = required.some((key) => {
      const state = perms?.[key];
      return state !== 'granted' && state !== 'limited';
    });

    if (needsRequest) {
      perms = await Camera.requestPermissions({ permissions: required });
    }

    const denied = required.some((key) => {
      const state = perms?.[key];
      return state !== 'granted' && state !== 'limited';
    });

    if (denied) {
      throw new Error(
        'Ứng dụng chưa được cấp quyền Camera hoặc Thư viện ảnh. Vui lòng bật quyền trong Cài đặt thiết bị.',
      );
    }
    return true;
  },

  async captureOrPickSingleImage({ preferCamera = false, quality = 85 } = {}) {
    if (!isNativePlatform()) {
      return null;
    }
    await this.ensurePermissions(preferCamera ? ['camera'] : ['camera', 'photos']);
    const { Camera, CameraResultType, CameraSource } = await import('@capacitor/camera');
    try {
      const photo = await Camera.getPhoto({
        quality,
        allowEditing: false,
        resultType: CameraResultType.Uri,
        source: preferCamera ? CameraSource.Camera : CameraSource.Prompt,
        promptLabelHeader: 'Chọn hình ảnh',
        promptLabelPhoto: 'Chọn từ thư viện ảnh',
        promptLabelPicture: 'Chụp ảnh bằng Camera',
        promptLabelCancel: 'Hủy',
      });
      return await nativePhotoToFile(photo, 0);
    } catch (err) {
      if (isUserCancellationError(err)) {
        return null;
      }
      throw err;
    }
  },

  async pickMultipleImages({ limit = 5, quality = 85 } = {}) {
    if (!isNativePlatform()) {
      return null;
    }
    await this.ensurePermissions(['photos']);
    const { Camera } = await import('@capacitor/camera');
    try {
      const result = await Camera.pickImages({
        quality,
        limit: Math.max(1, limit),
      });
      const photos = result?.photos || [];
      if (photos.length === 0) {
        return [];
      }
      const sliced = photos.slice(0, limit);
      const files = [];
      for (let i = 0; i < sliced.length; i += 1) {
        files.push(await nativePhotoToFile(sliced[i], i));
      }
      return files;
    } catch (err) {
      if (isUserCancellationError(err)) {
        return [];
      }
      throw err;
    }
  },
};
