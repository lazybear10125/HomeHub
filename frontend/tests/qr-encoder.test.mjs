import test from 'node:test';
import assert from 'node:assert/strict';
import { generateQrMatrix } from '../src/utils/qr-encoder.js';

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
