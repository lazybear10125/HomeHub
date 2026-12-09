import test from 'node:test';
import assert from 'node:assert/strict';
import { generateQrMatrix } from '../src/utils/qr-encoder.js';
import {
  buildPaymentQrUrl,
  DEFAULT_QR_TEMPLATE_URL,
  resolveMediaUrl,
  resolveQrTemplateUrl,
} from '../src/utils/formatters.js';

function assertFinderPattern(matrix, top, left) {
  for (let r = 0; r < 7; r++) {
    for (let c = 0; c < 7; c++) {
      const expected =
        r === 0 ||
        r === 6 ||
        c === 0 ||
        c === 6 ||
        (r >= 2 && r <= 4 && c >= 2 && c <= 4);
      assert.equal(matrix[top + r][left + c], expected, `Finder mismatch at (${top + r}, ${left + c})`);
    }
  }
}

test('generateQrMatrix produces valid QR structure for HomeHub asset URLs', () => {
  const url = 'https://homehub.example/technician/maintenance?assetId=42';
  const matrix = generateQrMatrix(url);

  assert.ok(Array.isArray(matrix));
  const n = matrix.length;
  assert.ok(n >= 21 && (n - 21) % 4 === 0, `Invalid QR dimension: ${n}`);
  assert.ok(matrix.every((row) => row.length === n));

  // Verify 3 finder patterns
  assertFinderPattern(matrix, 0, 0);
  assertFinderPattern(matrix, 0, n - 7);
  assertFinderPattern(matrix, n - 7, 0);

  // Verify timing patterns and dark module
  for (let i = 8; i < n - 8; i++) {
    assert.equal(matrix[6][i], i % 2 === 0);
    assert.equal(matrix[i][6], i % 2 === 0);
  }
  assert.equal(matrix[n - 8][8], true);
});

test('payment QR template helpers default to /img/QR.jpg and keep frontend asset path intact', () => {
  assert.equal(DEFAULT_QR_TEMPLATE_URL, '/img/QR.jpg');
  assert.equal(resolveMediaUrl('/img/QR.jpg'), '/img/QR.jpg');
  assert.equal(resolveQrTemplateUrl(''), '/img/QR.jpg');
  assert.equal(resolveQrTemplateUrl(null), '/img/QR.jpg');
  assert.equal(resolveQrTemplateUrl('./src/img/QR.jpg'), '/img/QR.jpg');
  assert.equal(
    buildPaymentQrUrl('', 1500000, 'HD A0101'),
    '/img/QR.jpg?amount=1500000&addInfo=HD%20A0101'
  );
  assert.equal(
    buildPaymentQrUrl('https://img.vietqr.io/image/VCB-123.png?accountName=ABC', 250000, 'TEST'),
    'https://img.vietqr.io/image/VCB-123.png?accountName=ABC&amount=250000&addInfo=TEST'
  );
});
