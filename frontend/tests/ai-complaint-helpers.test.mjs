import test from 'node:test';
import assert from 'node:assert/strict';
import {
  AI_DRAFT_STORAGE_PREFIX,
  HOMEHUB_AI_QA_STORAGE_PREFIX,
  clearAiDraftSession,
  clearHomeHubAiSession,
  createEmptyDraft,
  extractFallbackDescription,
  formatAiErrorMessage,
  getAiDraftStorageKey,
  getHomeHubAiStorageKey,
  mergeAiDraftResponse,
  readAiDraftSession,
  validateAiDraft,
  writeAiDraftSession,
} from '../src/utils/ai-complaint-helpers.js';

function createMemoryStorage() {
  const map = new Map();
  return {
    getItem: (k) => (map.has(k) ? map.get(k) : null),
    setItem: (k, v) => map.set(k, String(v)),
    removeItem: (k) => map.delete(k),
    key: (i) => Array.from(map.keys())[i] ?? null,
    get length() {
      return map.size;
    },
  };
}

test('sessionStorage scopes by userId and clears only current user on logout', () => {
  const storage = createMemoryStorage();
  assert.equal(getAiDraftStorageKey(42), `${AI_DRAFT_STORAGE_PREFIX}42`);
  assert.equal(getAiDraftStorageKey(null), null);

  writeAiDraftSession(42, { conversationId: 'c1', draft: { title: 'Rò nước' } }, storage);
  writeAiDraftSession(99, { conversationId: 'c2', draft: { title: 'Hỏng đèn' } }, storage);

  assert.equal(readAiDraftSession(42, storage).draft.title, 'Rò nước');
  assert.equal(readAiDraftSession(99, storage).draft.title, 'Hỏng đèn');

  clearAiDraftSession(42, storage);
  assert.equal(readAiDraftSession(42, storage), null);
  assert.equal(readAiDraftSession(99, storage).draft.title, 'Hỏng đèn');

  // Corrupted JSON returns null safely
  storage.setItem(getAiDraftStorageKey(42), '{invalid-json');
  assert.equal(readAiDraftSession(42, storage), null);
});

test('mergeAiDraftResponse merges AI suggestions while preserving existing manual values', () => {
  const initial = {
    ...createEmptyDraft('10'),
    title: 'Tiêu đề cũ',
    locationDetail: 'Phòng bếp',
  };

  const merged = mergeAiDraftResponse(initial, {
    categoryId: 5,
    categoryCode: 'UTILITIES',
    categoryName: 'Điện nước',
    title: 'Rò rỉ nước bồn rửa',
    description: 'Nước chảy ra sàn bếp từ sáng nay.',
    locationDetail: null,
    prioritySuggestion: 'HIGH',
    suggestedDepartment: 'Bộ phận Điện nước',
    aiSummary: 'Ống nước bồn rửa bếp bị rò rỉ.',
    confidence: 0.9,
  });

  assert.equal(merged.apartmentId, '10');
  assert.equal(merged.categoryId, '5');
  assert.equal(merged.categoryCode, 'UTILITIES');
  assert.equal(merged.title, 'Rò rỉ nước bồn rửa');
  assert.equal(merged.locationDetail, 'Phòng bếp');
  assert.equal(merged.priority, 'HIGH');
  assert.equal(merged.aiSuggestedPriority, 'HIGH');
  assert.equal(merged.suggestedDepartment, 'Bộ phận Điện nước');

  // Manually edited fields must NOT be overwritten by subsequent AI draft suggestions
  const mergedWithManualEdits = mergeAiDraftResponse(
    { ...merged, title: 'Tiêu đề cư dân đã tự chỉnh', locationDetail: 'Tầng 5' },
    {
      categoryId: 6,
      title: 'Tiêu đề AI mới ghi đè',
      locationDetail: 'Tầng 1',
      description: 'Mô tả mới từ AI',
      prioritySuggestion: 'LOW',
    },
    { title: true, locationDetail: true, priority: true }
  );
  assert.equal(mergedWithManualEdits.title, 'Tiêu đề cư dân đã tự chỉnh');
  assert.equal(mergedWithManualEdits.locationDetail, 'Tầng 5');
  assert.equal(mergedWithManualEdits.priority, 'HIGH');
  assert.equal(mergedWithManualEdits.description, 'Mô tả mới từ AI');
});

test('validateAiDraft checks required fields and max lengths', () => {
  const invalid = validateAiDraft({
    apartmentId: '',
    categoryId: '',
    title: 'ab',
    description: '1234',
    locationDetail: 'x'.repeat(256),
  });
  assert.ok(invalid.apartmentId);
  assert.ok(invalid.categoryId);
  assert.ok(invalid.title);
  assert.ok(invalid.description);
  assert.ok(invalid.locationDetail);

  const valid = validateAiDraft({
    apartmentId: '1',
    categoryId: '2',
    title: 'Hỏng đèn hành lang',
    description: 'Đèn nhấp nháy liên tục từ tối qua',
    locationDetail: 'Hành lang tầng 5',
  });
  assert.deepEqual(valid, {});
});

test('extractFallbackDescription never loses resident text', () => {
  assert.equal(
    extractFallbackDescription({ description: 'Mô tả từ draft' }, [], 'đang gõ'),
    'Mô tả từ draft'
  );
  assert.equal(
    extractFallbackDescription({ description: '' }, [{ role: 'user', content: 'Tin 1' }], 'Đang gõ dở'),
    'Đang gõ dở'
  );
  assert.equal(
    extractFallbackDescription(
      { description: '' },
      [
        { role: 'user', content: 'Nhà bị rò nước' },
        { role: 'assistant', content: 'Ở đâu?' },
        { role: 'user', content: 'Dưới bồn rửa' },
      ],
      ''
    ),
    'Nhà bị rò nước\nDưới bồn rửa'
  );
});

test('formatAiErrorMessage handles 400, 401, 403, 429, 500, 503, timeout and network errors', () => {
  assert.match(formatAiErrorMessage({ code: 'ECONNABORTED' }), /quá thời gian/);
  assert.match(formatAiErrorMessage({}), /Mất kết nối/);
  assert.match(formatAiErrorMessage({ response: { status: 400, data: { message: 'Dữ liệu lỗi' } } }), /Dữ liệu lỗi/);
  assert.match(formatAiErrorMessage({ response: { status: 401 } }), /hết hạn/);
  assert.match(formatAiErrorMessage({ response: { status: 403 } }), /không có quyền/);
  assert.match(formatAiErrorMessage({ response: { status: 429 } }), /quá nhiều yêu cầu/);
  assert.match(formatAiErrorMessage({ response: { status: 500 } }), /tạm thời không khả dụng/);
  assert.match(formatAiErrorMessage({ response: { status: 503 } }), /tạm thời không khả dụng/);
});

test('clearHomeHubAiSession clears Q&A history per userId without affecting other users', () => {
  const storage = createMemoryStorage();
  const key1 = getHomeHubAiStorageKey(11);
  const key2 = getHomeHubAiStorageKey(22);
  assert.equal(key1, `${HOMEHUB_AI_QA_STORAGE_PREFIX}11`);

  storage.setItem(key1, JSON.stringify([{ role: 'user', content: 'Hỏi 1' }]));
  storage.setItem(key2, JSON.stringify([{ role: 'user', content: 'Hỏi 2' }]));

  clearHomeHubAiSession(11, storage);
  assert.equal(storage.getItem(key1), null);
  assert.ok(storage.getItem(key2));

  clearHomeHubAiSession(null, storage);
  assert.equal(storage.getItem(key2), null);
});
