// Minimal ISO/IEC 18004 QR Code encoder (Byte mode, EC level M, Versions 1..6)
// Supports arbitrary UTF-8 payloads up to 106 bytes with valid Reed-Solomon EC and mask optimization.

const VERSION_SPECS = [
  null,
  { size: 21, dataCodewords: 16, ecCodewords: 10, align: [] }, // V1 (max 14 UTF-8 bytes)
  { size: 25, dataCodewords: 28, ecCodewords: 16, align: [6, 18] }, // V2 (max 26 bytes)
  { size: 29, dataCodewords: 44, ecCodewords: 26, align: [6, 22] }, // V3 (max 42 bytes)
  { size: 33, dataCodewords: 64, ecCodewords: 18, blocks: 2, align: [6, 26] }, // V4 (max 62 bytes, 2 blocks of 32 data + 18 ec)
  { size: 37, dataCodewords: 86, ecCodewords: 24, blocks: 2, align: [6, 30] }, // V5 (max 84 bytes, 2 blocks of 43 data + 24 ec)
  { size: 41, dataCodewords: 108, ecCodewords: 16, blocks: 4, align: [6, 34] }, // V6 (max 106 bytes, 4 blocks of 27 data + 16 ec)
];

const GF_EXP = new Uint8Array(512);
const GF_LOG = new Uint8Array(256);
(() => {
  let x = 1;
  for (let i = 0; i < 255; i++) {
    GF_EXP[i] = x;
    GF_LOG[x] = i;
    x <<= 1;
    if (x & 0x100) x ^= 0x11d;
  }
  for (let i = 255; i < 512; i++) {
    GF_EXP[i] = GF_EXP[i - 255];
  }
})();

function gfMul(a, b) {
  if (a === 0 || b === 0) return 0;
  return GF_EXP[GF_LOG[a] + GF_LOG[b]];
}

function buildGeneratorPoly(degree) {
  let poly = [1];
  for (let i = 0; i < degree; i++) {
    const next = new Array(poly.length + 1).fill(0);
    const factor = GF_EXP[i];
    for (let j = 0; j < poly.length; j++) {
      next[j] ^= poly[j];
      next[j + 1] ^= gfMul(poly[j], factor);
    }
    poly = next;
  }
  return poly;
}

function computeReedSolomon(data, ecCount) {
  const gen = buildGeneratorPoly(ecCount);
  const res = new Uint8Array(data.length + ecCount);
  res.set(data, 0);
  for (let i = 0; i < data.length; i++) {
    const coef = res[i];
    if (coef !== 0) {
      for (let j = 0; j < gen.length; j++) {
        res[i + j] ^= gfMul(gen[j], coef);
      }
    }
  }
  return res.slice(data.length);
}

function selectVersion(byteLength) {
  for (let v = 1; v < VERSION_SPECS.length; v++) {
    const maxBytes = VERSION_SPECS[v].dataCodewords - 2; // 4-bit mode + 8-bit length + 4-bit terminator = 2 bytes overhead
    if (byteLength <= maxBytes) return v;
  }
  throw new Error(`QR payload exceeds supported length (${byteLength} > 106 bytes)`);
}

function encodeCodewords(bytes, spec) {
  const bits = [];
  const pushBits = (val, len) => {
    for (let i = len - 1; i >= 0; i--) {
      bits.push((val >>> i) & 1);
    }
  };

  pushBits(0b0100, 4); // Byte mode
  pushBits(bytes.length, 8);
  for (const b of bytes) {
    pushBits(b, 8);
  }
  const totalBits = spec.dataCodewords * 8;
  const term = Math.min(4, totalBits - bits.length);
  pushBits(0, term);
  while (bits.length % 8 !== 0) bits.push(0);

  const data = [];
  for (let i = 0; i < bits.length; i += 8) {
    let byte = 0;
    for (let b = 0; b < 8; b++) byte = (byte << 1) | bits[i + b];
    data.push(byte);
  }
  const pads = [0xec, 0x11];
  let padIdx = 0;
  while (data.length < spec.dataCodewords) {
    data.push(pads[padIdx % 2]);
    padIdx++;
  }

  const blockCount = spec.blocks || 1;
  const blockLen = spec.dataCodewords / blockCount;
  const dataBlocks = [];
  const ecBlocks = [];
  for (let b = 0; b < blockCount; b++) {
    const slice = data.slice(b * blockLen, (b + 1) * blockLen);
    dataBlocks.push(slice);
    ecBlocks.push(Array.from(computeReedSolomon(slice, spec.ecCodewords)));
  }

  const interleaved = [];
  for (let i = 0; i < blockLen; i++) {
    for (let b = 0; b < blockCount; b++) interleaved.push(dataBlocks[b][i]);
  }
  for (let i = 0; i < spec.ecCodewords; i++) {
    for (let b = 0; b < blockCount; b++) interleaved.push(ecBlocks[b][i]);
  }

  const bitStream = [];
  for (const byte of interleaved) {
    for (let i = 7; i >= 0; i--) bitStream.push((byte >>> i) & 1);
  }
  return bitStream;
}

function createTemplate(spec) {
  const n = spec.size;
  const modules = Array.from({ length: n }, () => new Array(n).fill(false));
  const reserved = Array.from({ length: n }, () => new Array(n).fill(false));

  const setFixed = (r, c, val) => {
    if (r >= 0 && r < n && c >= 0 && c < n) {
      modules[r][c] = Boolean(val);
      reserved[r][c] = true;
    }
  };

  const drawFinder = (top, left) => {
    for (let dr = -1; dr <= 7; dr++) {
      for (let dc = -1; dc <= 7; dc++) {
        const r = top + dr;
        const c = left + dc;
        if (r < 0 || r >= n || c < 0 || c >= n) continue;
        const inBorder = dr >= 0 && dr <= 6 && dc >= 0 && dc <= 6;
        const val =
          inBorder &&
          (dr === 0 ||
            dr === 6 ||
            dc === 0 ||
            dc === 6 ||
            (dr >= 2 && dr <= 4 && dc >= 2 && dc <= 4));
        setFixed(r, c, val);
      }
    }
  };

  drawFinder(0, 0);
  drawFinder(0, n - 7);
  drawFinder(n - 7, 0);

  if (spec.align.length >= 2) {
    const pos = spec.align[1];
    for (let dr = -2; dr <= 2; dr++) {
      for (let dc = -2; dc <= 2; dc++) {
        const val = Math.max(Math.abs(dr), Math.abs(dc)) !== 1;
        setFixed(pos + dr, pos + dc, val);
      }
    }
  }

  for (let i = 8; i < n - 8; i++) {
    setFixed(6, i, i % 2 === 0);
    setFixed(i, 6, i % 2 === 0);
  }

  // Reserve format info cells & dark module
  for (let i = 0; i <= 8; i++) {
    if (!reserved[8][i]) reserved[8][i] = true;
    if (!reserved[i][8]) reserved[i][8] = true;
  }
  for (let i = n - 8; i < n; i++) {
    reserved[8][i] = true;
    reserved[i][8] = true;
  }
  setFixed(n - 8, 8, true);

  return { modules, reserved };
}

function applyFormatInfo(modules, maskPattern) {
  const n = modules.length;
  // EC Level M (00) + 3-bit maskPattern => 5 bits, BCH(15,5)
  const data = (0b00 << 3) | maskPattern;
  let rem = data;
  for (let i = 0; i < 10; i++) {
    rem = (rem << 1) ^ (((rem >>> 9) & 1) * 0x537);
  }
  const bits = ((data << 10) | (rem & 0x3ff)) ^ 0x5412;

  for (let i = 0; i < 15; i++) {
    const bit = ((bits >>> i) & 1) === 1;
    if (i < 6) modules[i][8] = bit;
    else if (i < 8) modules[i + 1][8] = bit;
    else modules[n - 15 + i][8] = bit;

    if (i < 8) modules[8][n - 1 - i] = bit;
    else if (i < 9) modules[8][15 - i] = bit;
    else modules[8][14 - i] = bit;
  }
}

function evaluatePenalty(modules) {
  const n = modules.length;
  let penalty = 0;
  for (let r = 0; r < n; r++) {
    let runRow = 1;
    let runCol = 1;
    for (let c = 1; c < n; c++) {
      if (modules[r][c] === modules[r][c - 1]) runRow++;
      else {
        if (runRow >= 5) penalty += 3 + (runRow - 5);
        runRow = 1;
      }
      if (modules[c][r] === modules[c - 1][r]) runCol++;
      else {
        if (runCol >= 5) penalty += 3 + (runCol - 5);
        runCol = 1;
      }
    }
    if (runRow >= 5) penalty += 3 + (runRow - 5);
    if (runCol >= 5) penalty += 3 + (runCol - 5);
  }
  for (let r = 0; r < n - 1; r++) {
    for (let c = 0; c < n - 1; c++) {
      const b = modules[r][c];
      if (modules[r][c + 1] === b && modules[r + 1][c] === b && modules[r + 1][c + 1] === b) {
        penalty += 3;
      }
    }
  }
  return penalty;
}

function maskBit(maskPattern, r, c) {
  switch (maskPattern) {
    case 0:
      return (r + c) % 2 === 0;
    case 1:
      return r % 2 === 0;
    case 2:
      return c % 3 === 0;
    case 3:
      return (r + c) % 3 === 0;
    case 4:
      return (Math.floor(r / 2) + Math.floor(c / 3)) % 2 === 0;
    case 5:
      return ((r * c) % 2) + ((r * c) % 3) === 0;
    case 6:
      return (((r * c) % 2) + ((r * c) % 3)) % 2 === 0;
    default:
      return (((r + c) % 2) + ((r * c) % 3)) % 2 === 0;
  }
}

export function generateQrMatrix(text) {
  const payload = String(text || '');
  const utf8Bytes = new TextEncoder().encode(payload);
  const version = selectVersion(utf8Bytes.length);
  const spec = VERSION_SPECS[version];
  const bitStream = encodeCodewords(utf8Bytes, spec);
  const { modules: base, reserved } = createTemplate(spec);

  let bestMatrix = null;
  let bestScore = Infinity;

  for (let mask = 0; mask < 8; mask++) {
    const candidate = base.map((row) => [...row]);
    let bitIdx = 0;
    let upward = true;
    const n = spec.size;

    for (let right = n - 1; right >= 1; right -= 2) {
      if (right === 6) right = 5;
      for (let i = 0; i < n; i++) {
        const r = upward ? n - 1 - i : i;
        for (let dx = 0; dx < 2; dx++) {
          const c = right - dx;
          if (reserved[r][c]) continue;
          const bit = bitIdx < bitStream.length ? bitStream[bitIdx++] === 1 : false;
          candidate[r][c] = bit !== maskBit(mask, r, c);
        }
      }
      upward = !upward;
    }

    applyFormatInfo(candidate, mask);
    const score = evaluatePenalty(candidate);
    if (score < bestScore) {
      bestScore = score;
      bestMatrix = candidate;
    }
  }

  return bestMatrix;
}
