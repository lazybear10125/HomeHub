import { registerPlugin } from '@capacitor/core';
import { getPlatform, isNativePlatform } from './runtime.js';

const HomeHubDocument = registerPlugin('HomeHubDocument');

const MIME_TO_EXT = {
  'application/pdf': '.pdf',
  'image/png': '.png',
  'image/jpeg': '.jpg',
  'image/jpg': '.jpg',
  'image/webp': '.webp',
  'text/csv': '.csv',
  'text/plain': '.txt',
  'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet': '.xlsx',
  'application/vnd.ms-excel': '.xls',
  'application/vnd.openxmlformats-officedocument.wordprocessingml.document': '.docx',
  'application/msword': '.doc',
};

export function sanitizeDocumentFileName(fileName, contentType = '') {
  const raw = String(fileName || '').trim() || `homehub-file-${Date.now()}`;
  const cleaned = raw
    .replace(/[\\/:"*?<>|]+/g, '_')
    .replace(/\s+/g, ' ')
    .trim();

  if (/\.[a-z0-9]{2,6}$/i.test(cleaned)) {
    return cleaned;
  }

  const normalizedMime = String(contentType || '')
    .split(';')[0]
    .trim()
    .toLowerCase();
  const ext = MIME_TO_EXT[normalizedMime] || '';
  return `${cleaned}${ext}`;
}

export function inferMimeTypeFromFileName(fileName, fallback = 'application/octet-stream') {
  const lower = String(fileName || '').toLowerCase();
  for (const [mime, ext] of Object.entries(MIME_TO_EXT)) {
    if (lower.endsWith(ext)) {
      return mime;
    }
  }
  return fallback;
}

function toBlob(data, contentType) {
  if (data instanceof Blob) {
    if (contentType && (!data.type || data.type === 'application/octet-stream')) {
      return new Blob([data], { type: contentType });
    }
    return data;
  }
  return new Blob([data], { type: contentType || 'application/octet-stream' });
}

function blobToBase64(blob) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onloadend = () => {
      const result = String(reader.result || '');
      const commaIdx = result.indexOf(',');
      if (commaIdx === -1) {
        reject(new Error('Không thể mã hóa dữ liệu tệp'));
        return;
      }
      resolve(result.slice(commaIdx + 1));
    };
    reader.onerror = () => reject(reader.error || new Error('Không thể đọc dữ liệu tệp'));
    reader.readAsDataURL(blob);
  });
}

function triggerWebDownload(blob, fileName) {
  const url = window.URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = fileName;
  link.rel = 'noopener noreferrer';
  document.body.appendChild(link);
  link.click();
  link.remove();
  window.setTimeout(() => window.URL.revokeObjectURL(url), 10000);
}

function isShareCancellation(err) {
  const msg = String(err?.message || err || '').toLowerCase();
  return msg.includes('cancel') || msg.includes('abort');
}

async function writeToDirectory(Filesystem, directory, path, base64Data) {
  return Filesystem.writeFile({
    directory,
    path,
    data: base64Data,
    recursive: true,
  });
}

export const fileAdapter = {
  isNativeFileHandler() {
    return isNativePlatform();
  },

  /**
   * Opens a Blob (e.g., PDF or contract attachment) using the native viewer on Android/iOS,
   * or triggers a Web browser download/open fallback.
   */
  async openBlobFile({ blob, data, fileName, contentType = 'application/pdf' }) {
    const safeName = sanitizeDocumentFileName(fileName, contentType);
    const resolvedMime = inferMimeTypeFromFileName(safeName, contentType);
    const normalizedBlob = toBlob(blob ?? data, resolvedMime);

    if (!isNativePlatform()) {
      const url = window.URL.createObjectURL(normalizedBlob);
      const opened = window.open(url, '_blank', 'noopener,noreferrer');
      if (!opened) {
        triggerWebDownload(normalizedBlob, safeName);
      }
      window.setTimeout(() => window.URL.revokeObjectURL(url), 30000);
      return { mode: 'web', fileName: safeName };
    }

    const [{ Filesystem, Directory }, { Share }] = await Promise.all([
      import('@capacitor/filesystem'),
      import('@capacitor/share'),
    ]);

    const base64Data = await blobToBase64(normalizedBlob);
    const cachePath = `homehub_docs/${Date.now()}_${safeName}`;
    await writeToDirectory(Filesystem, Directory.Cache, cachePath, base64Data);
    const { uri } = await Filesystem.getUri({ directory: Directory.Cache, path: cachePath });

    if (getPlatform() === 'android') {
      try {
        await HomeHubDocument.openDocument({
          uri,
          mimeType: resolvedMime,
          title: safeName,
        });
        return { mode: 'native-viewer', fileName: safeName, uri };
      } catch (err) {
        if (String(err?.message || '').includes('NO_VIEWER_FOUND')) {
          try {
            await Share.share({
              title: safeName,
              url: uri,
              dialogTitle: 'Chọn ứng dụng để mở tài liệu',
            });
            return { mode: 'native-share', fileName: safeName, uri };
          } catch (shareErr) {
            if (isShareCancellation(shareErr)) return { mode: 'cancelled', fileName: safeName };
            throw new Error(
              'Thiết bị chưa cài ứng dụng đọc PDF/tài liệu. Vui lòng lưu tệp hoặc cài trình xem PDF.'
            );
          }
        }
      }
    }

    try {
      await Share.share({
        title: safeName,
        url: uri,
        dialogTitle: 'Mở hoặc lưu tài liệu',
      });
      return { mode: 'native-share', fileName: safeName, uri };
    } catch (err) {
      if (isShareCancellation(err)) return { mode: 'cancelled', fileName: safeName };
      throw err;
    }
  },

  /**
   * Downloads a Blob reliably across Web (<a download>) and Android/iOS (Documents/HomeHub + Share sheet fallback).
   */
  async downloadBlobFile({
    blob,
    data,
    fileName,
    contentType = 'application/octet-stream',
    openPrompt = false,
  }) {
    const safeName = sanitizeDocumentFileName(fileName, contentType);
    const resolvedMime = inferMimeTypeFromFileName(safeName, contentType);
    const normalizedBlob = toBlob(blob ?? data, resolvedMime);

    if (!isNativePlatform()) {
      triggerWebDownload(normalizedBlob, safeName);
      return { mode: 'web', fileName: safeName };
    }

    const [{ Filesystem, Directory }, { Share }] = await Promise.all([
      import('@capacitor/filesystem'),
      import('@capacitor/share'),
    ]);

    const base64Data = await blobToBase64(normalizedBlob);
    const cachePath = `homehub_docs/${Date.now()}_${safeName}`;
    await writeToDirectory(Filesystem, Directory.Cache, cachePath, base64Data);
    const { uri: cacheUri } = await Filesystem.getUri({
      directory: Directory.Cache,
      path: cachePath,
    });

    let savedToDocuments = false;
    let documentsUri = cacheUri;
    try {
      const perm = await Filesystem.checkPermissions().catch(() => ({ publicStorage: 'granted' }));
      if (perm?.publicStorage !== 'granted') {
        await Filesystem.requestPermissions().catch(() => {});
      }
      const docPath = `HomeHub/${safeName}`;
      await writeToDirectory(Filesystem, Directory.Documents, docPath, base64Data);
      const docUriRes = await Filesystem.getUri({
        directory: Directory.Documents,
        path: docPath,
      }).catch(() => null);
      if (docUriRes?.uri) {
        documentsUri = docUriRes.uri;
      }
      savedToDocuments = true;
    } catch {
      savedToDocuments = false;
    }

    if (openPrompt || !savedToDocuments) {
      try {
        await Share.share({
          title: safeName,
          url: cacheUri,
          dialogTitle: savedToDocuments ? 'Mở hoặc chia sẻ tài liệu' : 'Lưu tài liệu về máy',
        });
      } catch (err) {
        if (!isShareCancellation(err) && !savedToDocuments) {
          throw new Error('Không thể lưu tài liệu. Vui lòng kiểm tra quyền bộ nhớ của ứng dụng.');
        }
      }
    }

    return {
      mode: 'native',
      fileName: safeName,
      savedToDocuments,
      savedLocation: savedToDocuments ? `Documents/HomeHub/${safeName}` : 'Bộ nhớ đệm ứng dụng',
      uri: documentsUri,
    };
  },

  async shareBlobFile({
    blob,
    data,
    fileName,
    contentType = 'application/octet-stream',
    title = '',
    text = '',
  }) {
    const safeName = sanitizeDocumentFileName(fileName, contentType);
    const resolvedMime = inferMimeTypeFromFileName(safeName, contentType);
    const normalizedBlob = toBlob(blob ?? data, resolvedMime);

    if (!isNativePlatform()) {
      const file = new File([normalizedBlob], safeName, { type: resolvedMime });
      if (navigator.share && navigator.canShare && navigator.canShare({ files: [file] })) {
        await navigator.share({ title, text, files: [file] });
        return { mode: 'web-share', fileName: safeName };
      }
      triggerWebDownload(normalizedBlob, safeName);
      return { mode: 'web-download-fallback', fileName: safeName };
    }

    const [{ Filesystem, Directory }, { Share }] = await Promise.all([
      import('@capacitor/filesystem'),
      import('@capacitor/share'),
    ]);
    const base64Data = await blobToBase64(normalizedBlob);
    const cachePath = `homehub_docs/${Date.now()}_${safeName}`;
    await writeToDirectory(Filesystem, Directory.Cache, cachePath, base64Data);
    const { uri } = await Filesystem.getUri({ directory: Directory.Cache, path: cachePath });

    try {
      await Share.share({
        title: title || safeName,
        text,
        files: [uri],
        dialogTitle: title || 'Chia sẻ tài liệu',
      });
      return { mode: 'native-share', fileName: safeName, uri };
    } catch (err) {
      if (isShareCancellation(err)) {
        return { mode: 'cancelled', fileName: safeName };
      }
      throw err;
    }
  },
};
