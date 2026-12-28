import test from 'node:test';
import assert from 'node:assert/strict';
import { normalizeApiBaseUrl } from '../src/services/api.js';

const PROD_BACKEND = 'https://buildingcare-backend.onrender.com/api';

test('normalizeApiBaseUrl enforces production backend URL and prevents /api or localhost fallback in production', () => {
  assert.equal(
    normalizeApiBaseUrl('', { isProd: true, hostname: 'frontend-tiktok-ui.vercel.app' }),
    PROD_BACKEND
  );
  assert.equal(
    normalizeApiBaseUrl('/api', { isProd: true, hostname: 'frontend-tiktok-ui.vercel.app' }),
    PROD_BACKEND
  );
  assert.equal(
    normalizeApiBaseUrl('http://localhost:8080/api', { isProd: true, hostname: 'frontend-tiktok-ui.vercel.app' }),
    PROD_BACKEND
  );
  assert.equal(
    normalizeApiBaseUrl('http://127.0.0.1:8080/api', { isProd: true, hostname: 'home-hub-tiktok-ui.vercel.app' }),
    PROD_BACKEND
  );
  assert.equal(
    normalizeApiBaseUrl('buildingcare-backend.onrender.com', { isProd: true, hostname: 'frontend-tiktok-ui.vercel.app' }),
    PROD_BACKEND
  );
  assert.equal(
    normalizeApiBaseUrl('https://buildingcare-backend.onrender.com/api/', { isProd: true, hostname: 'frontend-tiktok-ui.vercel.app' }),
    PROD_BACKEND
  );
});

test('normalizeApiBaseUrl preserves local dev configuration on localhost', () => {
  assert.equal(
    normalizeApiBaseUrl('http://localhost:8080/api', { isProd: false, hostname: 'localhost' }),
    'http://localhost:8080/api'
  );
  assert.equal(
    normalizeApiBaseUrl('', { isProd: false, hostname: 'localhost' }),
    '/api'
  );
});

test('normalizeApiBaseUrl preserves /api for Docker self-hosted web on custom IP/domain without breaking Native APK', () => {
  assert.equal(
    normalizeApiBaseUrl('/api', {
      isProd: true,
      isNative: false,
      hostname: '192.168.1.50',
      env: { VITE_SELF_HOSTED: 'true' },
    }),
    '/api'
  );
  assert.equal(
    normalizeApiBaseUrl('/api', {
      isProd: true,
      isNative: true,
      hostname: 'localhost',
      env: { VITE_SELF_HOSTED: 'true' },
    }),
    PROD_BACKEND
  );
});
