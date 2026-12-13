import test from 'node:test';
import assert from 'node:assert/strict';
import {
  buildChatWebSocketUrl,
  normalizeApiBaseUrl,
  PRODUCTION_BACKEND_API_URL,
} from '../src/services/api.js';
import {
  getAppEnvironment,
  getPlatform,
  isNativePlatform,
} from '../src/platform/runtime.js';
import { getPrimaryBottomTabSpecs } from '../src/platform/navigation-tabs.js';
import {
  inferMimeTypeFromFileName,
  sanitizeDocumentFileName,
} from '../src/platform/file-adapter.js';
import {
  extractApiError,
  isAuthExpiredError,
  isNetworkConnectionError,
} from '../src/utils/formatters.js';

test('Platform runtime detects web by default and honors android/ios overrides', () => {
  assert.equal(getPlatform(), 'web');
  assert.equal(isNativePlatform(), false);
  assert.equal(getPlatform('android'), 'android');
  assert.equal(getPlatform('ios'), 'ios');
  assert.equal(isNativePlatform('android'), true);
  assert.equal(isNativePlatform('ios'), true);
  assert.equal(getAppEnvironment({ VITE_APP_ENV: 'production', PROD: false }), 'production');
  assert.equal(getAppEnvironment({ VITE_APP_ENV: 'development', PROD: true }), 'development');
});

test('normalizeApiBaseUrl never leaks localhost or /api on Native Production even when WebView hostname is localhost', () => {
  assert.equal(
    normalizeApiBaseUrl('', { isProd: true, isNative: true, hostname: 'localhost' }),
    PRODUCTION_BACKEND_API_URL
  );
  assert.equal(
    normalizeApiBaseUrl('/api', { isProd: true, isNative: true, hostname: 'localhost' }),
    PRODUCTION_BACKEND_API_URL
  );
  assert.equal(
    normalizeApiBaseUrl('http://localhost:8080/api', {
      isProd: true,
      isNative: true,
      hostname: 'localhost',
    }),
    PRODUCTION_BACKEND_API_URL
  );
  assert.equal(
    normalizeApiBaseUrl('http://10.0.2.2:8080/api', {
      isProd: true,
      isNative: true,
      hostname: 'localhost',
    }),
    PRODUCTION_BACKEND_API_URL
  );

  assert.equal(
    normalizeApiBaseUrl('', {
      isProd: false,
      isNative: true,
      hostname: 'localhost',
      env: { VITE_NATIVE_DEV_API_BASE_URL: 'http://10.0.2.2:8080/api' },
    }),
    'http://10.0.2.2:8080/api'
  );
});

test('buildChatWebSocketUrl resolves wss:// endpoint for Render production across Web, Android, and iOS', () => {
  assert.equal(
    buildChatWebSocketUrl(PRODUCTION_BACKEND_API_URL, {
      protocol: 'capacitor:',
      host: 'localhost',
    }),
    'wss://buildingcare-backend.onrender.com/ws-chat'
  );
  assert.equal(
    buildChatWebSocketUrl(PRODUCTION_BACKEND_API_URL, {
      protocol: 'https:',
      host: 'localhost',
    }),
    'wss://buildingcare-backend.onrender.com/ws-chat'
  );
});

test('getPrimaryBottomTabSpecs returns role-appropriate 4 primary tabs for every HomeHub role', () => {
  assert.equal(getPrimaryBottomTabSpecs(['ADMIN']).length, 4);
  assert.equal(getPrimaryBottomTabSpecs(['ADMIN'])[0].to, '/admin/dashboard');
  assert.equal(getPrimaryBottomTabSpecs(['ACCOUNTANT'])[1].to, '/accountant/utility-readings');
  assert.equal(getPrimaryBottomTabSpecs(['TECHNICIAN'])[1].to, '/technician/tasks');
  assert.equal(getPrimaryBottomTabSpecs(['RESIDENT'])[3].to, '/resident/ai-assistant');
});

test('fileAdapter helpers sanitize filenames and infer MIME types safely', () => {
  assert.equal(
    sanitizeDocumentFileName('Hop_dong:A0101?.pdf', 'application/pdf'),
    'Hop_dong_A0101_.pdf'
  );
  assert.equal(
    sanitizeDocumentFileName('HOADON_2026', 'application/pdf'),
    'HOADON_2026.pdf'
  );
  assert.equal(
    sanitizeDocumentFileName('bao-cao', 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'),
    'bao-cao.xlsx'
  );
  assert.equal(inferMimeTypeFromFileName('phieu-thu.pdf'), 'application/pdf');
  assert.equal(
    inferMimeTypeFromFileName('export.xlsx'),
    'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'
  );
});

test('extractApiError cleanly distinguishes network outages, timeouts, 401 expired sessions, and 5xx server errors', () => {
  const networkErr = { code: 'ERR_NETWORK', message: 'Network Error' };
  assert.equal(isNetworkConnectionError(networkErr), true);
  assert.equal(isAuthExpiredError(networkErr), false);
  assert.match(extractApiError(networkErr), /kết nối/i);

  const timeoutErr = { code: 'ECONNABORTED', message: 'timeout of 60000ms exceeded' };
  assert.equal(isNetworkConnectionError(timeoutErr), true);
  assert.match(extractApiError(timeoutErr), /quá thời gian/i);

  const authErr = { response: { status: 401, data: {} } };
  assert.equal(isNetworkConnectionError(authErr), false);
  assert.equal(isAuthExpiredError(authErr), true);
  assert.match(extractApiError(authErr), /hết hạn/i);

  const serverErr = { response: { status: 503, data: {} } };
  assert.equal(isNetworkConnectionError(serverErr), false);
  assert.match(extractApiError(serverErr), /Máy chủ/i);

  const customServerErr = { response: { status: 400, data: { message: 'Mã căn hộ đã tồn tại' } } };
  assert.equal(extractApiError(customServerErr), 'Mã căn hộ đã tồn tại');
});
