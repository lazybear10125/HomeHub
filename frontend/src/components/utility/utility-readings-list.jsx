import { AlertTriangle, Camera, CheckCircle2, Droplets, Sparkles, Zap } from 'lucide-react';
import { useMediaQuery } from '../../hooks/use-media-query';
import { formatCurrency, formatDateTime } from '../../utils/formatters';
import { READING_STATUS_META } from './utility-constants';
import { Badge, Button } from '../ui';

export function computeUtilityRowViewModel(row, edits, overview) {
  const cell = edits[row.apartmentId] || {
    previousIndex: 0,
    currentIndex: '',
    note: '',
  };
  const hasCurr =
    cell.currentIndex !== '' && cell.currentIndex !== null && cell.currentIndex !== undefined;
  const diff = hasCurr ? Number(cell.currentIndex) - Number(cell.previousIndex || 0) : null;
  const invalidDecrease = diff !== null && diff < 0;
  const statusMeta = READING_STATUS_META[row.status] || {
    label: row.status || 'Chưa ghi',
    variant: 'neutral',
  };
  const lockedRow =
    row.status === 'BILLED' ||
    overview?.period?.status === 'LOCKED' ||
    overview?.period?.status === 'CLOSED';

  return { cell, diff, invalidDecrease, statusMeta, lockedRow };
}

function ApartmentHeader({ row, utilityType, compactSub = false }) {
  return (
    <div>
      <div className="flex items-center gap-1.5 font-semibold text-ocean-text">
        {utilityType === 'ELECTRICITY' ? (
          <Zap className="h-3.5 w-3.5 text-amber-500 shrink-0" />
        ) : (
          <Droplets className="h-3.5 w-3.5 text-sky-500 shrink-0" />
        )}
        <span>{row.apartmentCode}</span>
      </div>
      <div
        className={`text-[11px] font-normal text-ocean-text/55 ${
          compactSub ? 'whitespace-nowrap' : ''
        }`}
      >
        {row.buildingName ? `${row.buildingName} · ` : ''}Tầng {row.floorNumber}
      </div>
    </div>
  );
}

function ConsumptionSummary({ row, diff, invalidDecrease, unitLabel }) {
  if (diff === null) {
    return <span className="text-ocean-text/45">—</span>;
  }
  if (invalidDecrease) {
    return <Badge variant="danger">Giảm chỉ số ({diff.toFixed(2)})</Badge>;
  }
  return (
    <div className="space-y-0.5">
      <Badge variant="info">
        {diff.toFixed(2)} {unitLabel}
      </Badge>
      {row.calculatedTotalAmount != null && (
        <div className="text-xs font-semibold text-ocean-primary-strong">
          {formatCurrency(row.calculatedTotalAmount)}
        </div>
      )}
    </div>
  );
}

function ReadingStatusBlock({ row, statusMeta, mobile = false }) {
  return (
    <div className="space-y-1">
      <div className={`flex flex-wrap items-center gap-1 ${mobile ? 'justify-end' : ''}`}>
        <Badge variant={statusMeta.variant}>{statusMeta.label}</Badge>
        {row.anomalyFlag && (
          <Badge variant="danger">
            <AlertTriangle className="h-3 w-3 inline mr-0.5" /> Cảnh báo
          </Badge>
        )}
      </div>
      {row.aiDetectedIndex != null && (
        <div className="text-[11px] text-ocean-text/70">
          AI: <strong>{row.aiDetectedIndex}</strong>{' '}
          {row.aiConfidence != null ? `(${Math.round(Number(row.aiConfidence) * 100)}%)` : ''}
        </div>
      )}
      {row.anomalyReason && (
        <div
          className={`text-[11px] text-red-700 ${
            mobile ? 'break-words' : 'max-w-[200px] truncate'
          }`}
          title={row.anomalyReason}
        >
          {row.anomalyReason}
        </div>
      )}
      {row.confirmedAt && (
        <div className="text-[11px] text-ocean-text/50">XN: {formatDateTime(row.confirmedAt)}</div>
      )}
    </div>
  );
}

function ReadingRowActions({
  row,
  diff,
  canConfirm,
  analyzingId,
  confirmingId,
  onAnalyzeAnomaly,
  onOpenScanModal,
  onQuickConfirm,
  mobile = false,
}) {
  return (
    <div
      className={`flex flex-wrap items-center gap-1.5 ${mobile ? 'justify-start' : 'justify-end'}`}
    >
      {row.readingId && (row.anomalyFlag || row.status === 'ANOMALY') && (
        <Button
          size="sm"
          variant="danger"
          loading={analyzingId === row.readingId}
          onClick={() => onAnalyzeAnomaly(row)}
          title="Dùng AI phân tích nguyên nhân tiêu thụ bất thường"
        >
          <Sparkles className="h-3.5 w-3.5" /> Phân tích AI
        </Button>
      )}
      <Button
        size="sm"
        variant="secondary"
        onClick={() => onOpenScanModal(row)}
        title="Tải ảnh & Nhận diện AI / Chi tiết"
      >
        <Camera className="h-3.5 w-3.5" /> AI / Ảnh
      </Button>
      {canConfirm && row.status !== 'BILLED' && row.status !== 'CONFIRMED' && (
        <Button
          size="sm"
          loading={confirmingId === row.apartmentId}
          disabled={diff === null}
          onClick={() => onQuickConfirm(row)}
        >
          <CheckCircle2 className="h-3.5 w-3.5" /> Xác nhận
        </Button>
      )}
    </div>
  );
}

export function UtilityReadingsList({
  items,
  edits,
  overview,
  utilityType,
  unitLabel,
  canConfirm,
  analyzingId,
  confirmingId,
  updateCell,
  onAnalyzeAnomaly,
  onOpenScanModal,
  onQuickConfirm,
}) {
  const isDesktop = useMediaQuery('(min-width: 768px)');

  if (!isDesktop) {
    return (
      <div className="space-y-3">
        {items.map((row) => {
          const { cell, diff, invalidDecrease, statusMeta, lockedRow } = computeUtilityRowViewModel(
            row,
            edits,
            overview,
          );
          const prevId = `utility-card-prev-${row.apartmentId}`;
          const currId = `utility-card-curr-${row.apartmentId}`;
          const noteId = `utility-card-note-${row.apartmentId}`;

          return (
            <div
              key={row.apartmentId}
              data-hh-utility-card="true"
              className="rounded-xl border border-ocean-border/15 bg-white p-3.5 shadow-sm space-y-3"
            >
              <div className="flex items-start justify-between gap-2 border-b border-ocean-border/10 pb-2.5">
                <ApartmentHeader row={row} utilityType={utilityType} />
                <ReadingStatusBlock row={row} statusMeta={statusMeta} mobile />
              </div>

              <div className="grid grid-cols-2 gap-2.5">
                <div className="space-y-1 min-w-0">
                  <label htmlFor={prevId} className="block text-xs font-medium text-ocean-text/75">
                    Chỉ số cũ ({unitLabel})
                  </label>
                  <input
                    id={prevId}
                    type="number"
                    inputMode="decimal"
                    step="0.01"
                    min="0"
                    disabled={lockedRow}
                    value={cell.previousIndex}
                    onChange={(e) => updateCell(row.apartmentId, 'previousIndex', e.target.value)}
                    className="w-full rounded-lg border border-ocean-border/25 px-2.5 py-2 text-base disabled:bg-slate-100"
                  />
                </div>
                <div className="space-y-1 min-w-0">
                  <label htmlFor={currId} className="block text-xs font-medium text-ocean-text/75">
                    Chỉ số mới ({unitLabel})
                  </label>
                  <input
                    id={currId}
                    type="number"
                    inputMode="decimal"
                    step="0.01"
                    min="0"
                    disabled={lockedRow}
                    placeholder="Nhập chỉ số"
                    value={cell.currentIndex}
                    onChange={(e) => updateCell(row.apartmentId, 'currentIndex', e.target.value)}
                    className={`w-full rounded-lg border px-2.5 py-2 text-base disabled:bg-slate-100 ${
                      invalidDecrease
                        ? 'border-semantic-danger bg-red-50'
                        : 'border-ocean-border/25'
                    }`}
                  />
                </div>
              </div>

              <div className="flex items-center justify-between gap-2 rounded-lg bg-ocean-surface/60 px-3 py-2 text-sm">
                <span className="text-xs font-medium text-ocean-text/70">Tiêu thụ &amp; Tiền</span>
                <div className="text-right">
                  <ConsumptionSummary
                    row={row}
                    diff={diff}
                    invalidDecrease={invalidDecrease}
                    unitLabel={unitLabel}
                  />
                </div>
              </div>

              <div className="space-y-1">
                <label htmlFor={noteId} className="block text-xs font-medium text-ocean-text/75">
                  Ghi chú
                </label>
                <input
                  id={noteId}
                  type="text"
                  disabled={lockedRow}
                  value={cell.note}
                  placeholder="Ghi chú..."
                  onChange={(e) => updateCell(row.apartmentId, 'note', e.target.value)}
                  className="w-full rounded-lg border border-ocean-border/20 px-2.5 py-2 text-base disabled:bg-slate-100"
                />
              </div>

              <div className="border-t border-ocean-border/10 pt-2.5">
                <ReadingRowActions
                  row={row}
                  diff={diff}
                  canConfirm={canConfirm}
                  analyzingId={analyzingId}
                  confirmingId={confirmingId}
                  onAnalyzeAnomaly={onAnalyzeAnomaly}
                  onOpenScanModal={onOpenScanModal}
                  onQuickConfirm={onQuickConfirm}
                  mobile
                />
              </div>
            </div>
          );
        })}
      </div>
    );
  }

  return (
    <div className="overflow-x-auto">
      <table className="w-full text-sm">
        <thead>
          <tr className="border-b border-ocean-border/15 text-left text-xs uppercase text-ocean-text/65">
            <th className="py-2.5 px-3">Căn hộ</th>
            <th className="py-2.5 px-3">Chỉ số cũ ({unitLabel})</th>
            <th className="py-2.5 px-3">Chỉ số mới ({unitLabel})</th>
            <th className="py-2.5 px-3">Tiêu thụ &amp; Tiền</th>
            <th className="py-2.5 px-3">Trạng thái / AI</th>
            <th className="py-2.5 px-3">Ghi chú</th>
            <th className="py-2.5 px-3 text-right">Thao tác</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-ocean-border/10">
          {items.map((row) => {
            const { cell, diff, invalidDecrease, statusMeta, lockedRow } =
              computeUtilityRowViewModel(row, edits, overview);

            return (
              <tr key={row.apartmentId} className="hover:bg-ocean-surface/50 align-top">
                <td className="py-2.5 px-3">
                  <ApartmentHeader row={row} utilityType={utilityType} compactSub />
                </td>

                <td className="py-2.5 px-3 w-32">
                  <input
                    id={`utility-table-prev-${row.apartmentId}`}
                    aria-label={`Chỉ số cũ ${row.apartmentCode}`}
                    type="number"
                    inputMode="decimal"
                    step="0.01"
                    min="0"
                    disabled={lockedRow}
                    value={cell.previousIndex}
                    onChange={(e) => updateCell(row.apartmentId, 'previousIndex', e.target.value)}
                    className="w-full rounded-lg border border-ocean-border/25 px-2.5 py-1.5 text-sm disabled:bg-slate-100"
                  />
                </td>

                <td className="py-2.5 px-3 w-36">
                  <input
                    id={`utility-table-curr-${row.apartmentId}`}
                    aria-label={`Chỉ số mới ${row.apartmentCode}`}
                    type="number"
                    inputMode="decimal"
                    step="0.01"
                    min="0"
                    disabled={lockedRow}
                    placeholder="Nhập chỉ số"
                    value={cell.currentIndex}
                    onChange={(e) => updateCell(row.apartmentId, 'currentIndex', e.target.value)}
                    className={`w-full rounded-lg border px-2.5 py-1.5 text-sm disabled:bg-slate-100 ${
                      invalidDecrease
                        ? 'border-semantic-danger bg-red-50'
                        : 'border-ocean-border/25'
                    }`}
                  />
                </td>

                <td className="py-2.5 px-3 min-w-[130px]">
                  <ConsumptionSummary
                    row={row}
                    diff={diff}
                    invalidDecrease={invalidDecrease}
                    unitLabel={unitLabel}
                  />
                </td>

                <td className="py-2.5 px-3 min-w-[165px]">
                  <ReadingStatusBlock row={row} statusMeta={statusMeta} />
                </td>

                <td className="py-2.5 px-3">
                  <input
                    id={`utility-table-note-${row.apartmentId}`}
                    aria-label={`Ghi chú ${row.apartmentCode}`}
                    type="text"
                    disabled={lockedRow}
                    value={cell.note}
                    title={cell.note || ''}
                    placeholder="Ghi chú..."
                    onChange={(e) => updateCell(row.apartmentId, 'note', e.target.value)}
                    className="w-full min-w-[175px] rounded-lg border border-ocean-border/20 px-2.5 py-1.5 text-sm disabled:bg-slate-100"
                  />
                </td>

                <td className="py-2.5 px-3 text-right whitespace-nowrap">
                  <ReadingRowActions
                    row={row}
                    diff={diff}
                    canConfirm={canConfirm}
                    analyzingId={analyzingId}
                    confirmingId={confirmingId}
                    onAnalyzeAnomaly={onAnalyzeAnomaly}
                    onOpenScanModal={onOpenScanModal}
                    onQuickConfirm={onQuickConfirm}
                  />
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
