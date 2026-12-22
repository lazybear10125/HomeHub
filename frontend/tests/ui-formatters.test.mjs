import test from 'node:test';
import assert from 'node:assert/strict';
import {
  formatCompactVnd,
  localizeSlaPriorityText,
  PAYMENT_METHOD_LABELS,
  FEE_CATEGORY_LABELS,
  FEE_CALC_METHOD_LABELS,
  ANNOUNCEMENT_TYPE_LABELS,
  COMMON_STATUS_META,
  SYNC_SOURCE_LABELS,
} from '../src/utils/formatters.js';

test('formatCompactVnd formats VND amounts compactly for chart Y-axis', () => {
  assert.equal(formatCompactVnd(0), '0');
  assert.equal(formatCompactVnd(500), '500');
  assert.equal(formatCompactVnd(150000), '150k');
  assert.equal(formatCompactVnd(15000000), '15 tr');
  assert.equal(formatCompactVnd(60500000), '60.5 tr');
  assert.equal(formatCompactVnd(1200000000), '1.2 tỷ');
});

test('localizeSlaPriorityText replaces raw English priority enums with Vietnamese', () => {
  assert.equal(
    localizeSlaPriorityText('Phản ánh PA-01 mức HIGH đã quá hạn'),
    'Phản ánh PA-01 mức Cao đã quá hạn',
  );
  assert.equal(
    localizeSlaPriorityText('Cảnh báo SLA mức MEDIUM và mức LOW, mức URGENT'),
    'Cảnh báo SLA mức Trung bình và mức Thấp, mức Khẩn cấp',
  );
});

test('Vietnamese label maps cover core backend enums', () => {
  assert.equal(PAYMENT_METHOD_LABELS.CASH, 'Tiền mặt');
  assert.equal(PAYMENT_METHOD_LABELS.BANK_TRANSFER, 'Chuyển khoản');
  assert.equal(FEE_CATEGORY_LABELS.ELECTRICITY, 'Tiền điện');
  assert.equal(FEE_CALC_METHOD_LABELS.PER_VEHICLE, 'Theo xe');
  assert.equal(ANNOUNCEMENT_TYPE_LABELS.BILLING, 'Hóa đơn & Phí');
  assert.equal(COMMON_STATUS_META.ACTIVE.label, 'Hoạt động');
  assert.equal(SYNC_SOURCE_LABELS.DB_OVERRIDE, 'Cấu hình trên hệ thống');
});
