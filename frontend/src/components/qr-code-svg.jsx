import { useMemo } from 'react';
import { generateQrMatrix } from '../utils/qr-encoder';

export function QrCodeSvg({ value, size = 192, label = 'QR Code', className = '' }) {
  const { matrix, pathData, totalSize } = useMemo(() => {
    try {
      const mat = generateQrMatrix(value);
      const quiet = 3;
      const n = mat.length;
      const cmds = [];
      for (let r = 0; r < n; r++) {
        for (let c = 0; c < n; c++) {
          if (mat[r][c]) {
            cmds.push(`M${c + quiet},${r + quiet}h1v1h-1z`);
          }
        }
      }
      return { matrix: mat, pathData: cmds.join(''), totalSize: n + quiet * 2 };
    } catch {
      return { matrix: null, pathData: '', totalSize: 27 };
    }
  }, [value]);

  if (!matrix) {
    return (
      <div className="rounded-lg border border-ocean-border/20 p-4 text-xs text-ocean-text/60">
        Không thể tạo mã QR cho liên kết quá dài
      </div>
    );
  }

  return (
    <svg
      role="img"
      aria-label={label}
      width={size}
      height={size}
      viewBox={`0 0 ${totalSize} ${totalSize}`}
      shapeRendering="crispEdges"
      className={`rounded-lg border border-ocean-border/20 bg-white ${className}`}
    >
      <rect width={totalSize} height={totalSize} fill="#ffffff" />
      <path d={pathData} fill="#0f172a" />
    </svg>
  );
}
