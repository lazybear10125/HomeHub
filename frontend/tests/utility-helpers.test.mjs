import test from 'node:test';
import assert from 'node:assert/strict';
import {
  PERIOD_STATUS_META,
  READING_STATUS_META,
  UTILITY_PAGE_SIZE,
  paginateRows,
  parseBreakdownJson,
} from '../src/components/utility/utility-constants.js';

test('READING_STATUS_META covers all 6 workflow statuses', () => {
  const expected = [
    'NOT_RECORDED',
    'RECORDED',
    'PENDING_CONFIRMATION',
    'CONFIRMED',
    'ANOMALY',
    'BILLED',
  ];
  for (const key of expected) {
    assert.ok(READING_STATUS_META[key]?.label, `Missing label for ${key}`);
    assert.ok(READING_STATUS_META[key]?.variant, `Missing variant for ${key}`);
  }
});

test('PERIOD_STATUS_META covers OPEN, LOCKED, CLOSED', () => {
  for (const key of ['OPEN', 'LOCKED', 'CLOSED']) {
    assert.ok(PERIOD_STATUS_META[key]?.label);
    assert.ok(PERIOD_STATUS_META[key]?.variant);
  }
});

test('parseBreakdownJson parses valid JSON objects safely and returns null on malformed input', () => {
  const valid = JSON.stringify({
    tariffCode: 'ELEC-2026',
    pricingMethod: 'TIERED',
    totalAmount: 356400,
    tiers: [{ label: 'Bậc 1', unitsUsed: 50, unitPrice: 1800, amount: 90000 }],
  });
  const parsed = parseBreakdownJson(valid);
  assert.equal(parsed.tariffCode, 'ELEC-2026');
  assert.equal(parsed.tiers.length, 1);
  assert.equal(parseBreakdownJson('{broken-json'), null);
  assert.equal(parseBreakdownJson(null), null);
});

test('paginateRows splits utility readings into 10 items per page and clamps out-of-range pages', () => {
  assert.equal(UTILITY_PAGE_SIZE, 10);
  const rows = Array.from({ length: 23 }, (_, i) => ({ id: i + 1 }));

  const page0 = paginateRows(rows, 0);
  assert.equal(page0.page, 0);
  assert.equal(page0.totalPages, 3);
  assert.equal(page0.totalElements, 23);
  assert.deepEqual(page0.items.map((r) => r.id), [1, 2, 3, 4, 5, 6, 7, 8, 9, 10]);

  const page1 = paginateRows(rows, 1);
  assert.equal(page1.page, 1);
  assert.deepEqual(page1.items.map((r) => r.id), [11, 12, 13, 14, 15, 16, 17, 18, 19, 20]);

  const page2 = paginateRows(rows, 2);
  assert.equal(page2.page, 2);
  assert.deepEqual(page2.items.map((r) => r.id), [21, 22, 23]);

  const clamped = paginateRows(rows, 99);
  assert.equal(clamped.page, 2);
  assert.equal(clamped.items.length, 3);

  const empty = paginateRows([], 2);
  assert.equal(empty.page, 0);
  assert.equal(empty.totalPages, 1);
  assert.equal(empty.totalElements, 0);
  assert.deepEqual(empty.items, []);
});
