import test from 'node:test';
import assert from 'node:assert/strict';
import {
  HVAC_EQUIPMENT_TYPE_LABELS,
  HVAC_OPERATING_STATUS_META,
  HVAC_SCENARIO_LABELS,
  HVAC_OPERATING_MODE_LABELS,
  HVAC_CONTROL_MODE_META,
  HVAC_MAINTENANCE_STATUS_META,
  HVAC_ANOMALY_SEVERITY_META,
  formatShortTime,
} from '../src/utils/hvac-helpers.js';

test('HVAC equipment types, statuses, scenarios and control modes are localized cleanly', () => {
  assert.equal(HVAC_EQUIPMENT_TYPE_LABELS.CHILLER, 'Chiller trung tâm');
  assert.equal(HVAC_EQUIPMENT_TYPE_LABELS.AHU, 'AHU (Xử lý không khí)');
  assert.equal(HVAC_OPERATING_STATUS_META.RUNNING.label, 'Đang chạy');
  assert.equal(HVAC_OPERATING_STATUS_META.FAULT.variant, 'danger');
  assert.equal(HVAC_SCENARIO_LABELS.HIGH_OCCUPANCY, 'Đông người (Giờ cao điểm)');
  assert.equal(HVAC_OPERATING_MODE_LABELS.COOLING, 'Làm lạnh (COOLING)');
  assert.equal(HVAC_CONTROL_MODE_META.AI_AUTOMATIC.variant, 'success');
  assert.equal(HVAC_MAINTENANCE_STATUS_META.COMPLETED.label, 'Hoàn thành');
  assert.equal(HVAC_ANOMALY_SEVERITY_META.CRITICAL.variant, 'danger');
});

test('formatShortTime formats ISO timestamps and handles empty values safely', () => {
  assert.equal(formatShortTime(''), '');
  assert.equal(formatShortTime(null), '');
  const formatted = formatShortTime('2026-12-22T14:30:15');
  assert.match(formatted, /\d{2}:\d{2}:\d{2}/);
});
