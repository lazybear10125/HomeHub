import { useEffect, useState } from 'react';
import { AlertTriangle, Camera, CheckCircle2, Sparkles, Upload } from 'lucide-react';
import { utilityApi } from '../../services/endpoints';
import { useToast } from '../../contexts/toast-context';
import { extractApiError, formatCurrency, resolveMediaUrl } from '../../utils/formatters';
import { formatAiErrorMessage } from '../../utils/ai-complaint-helpers';
import { mediaAdapter } from '../../platform';
import { Badge, Button, Checkbox, Input, Textarea } from '../ui';
import { Modal } from '../modal';
import { parseBreakdownJson, READING_STATUS_META } from './utility-constants';

export function UtilityAiScanModal({
  open,
  onClose,
  row,
  utilityType,
  billingYear,
  billingMonth,
  canConfirm = true,
  technicianMode = false,
  onCompleted,
}) {
  const toast = useToast();
  const [file, setFile] = useState(null);
  const [scanning, setScanning] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const [scanResult, setScanResult] = useState(null);

  const [readingId, setReadingId] = useState(null);
  const [previousIndex, setPreviousIndex] = useState('0');
  const [confirmedIndex, setConfirmedIndex] = useState('');
  const [note, setNote] = useState('');
  const [resolveDecreaseAnomaly, setResolveDecreaseAnomaly] = useState(false);
  const [anomalyResolutionNote, setAnomalyResolutionNote] = useState('');

  useEffect(() => {
    if (open && row) {
      setFile(null);
      setScanResult(null);
      setReadingId(row.readingId || null);
      setPreviousIndex(String(row.previousIndex ?? 0));
      setConfirmedIndex(
        row.currentIndex != null
          ? String(row.currentIndex)
          : row.aiDetectedIndex != null
            ? String(row.aiDetectedIndex)
            : '',
      );
      setNote(row.note || '');
      setResolveDecreaseAnomaly(false);
      setAnomalyResolutionNote('');
    }
  }, [open, row]);

  if (!row) return null;

  const unitLabel = utilityType === 'ELECTRICITY' ? 'kWh' : 'm³';
  const prevNum = Number(previousIndex || 0);
  const currNum = confirmedIndex !== '' ? Number(confirmedIndex) : null;
  const isDecrease = currNum !== null && !Number.isNaN(currNum) && currNum < prevNum;
  const imageUrl = scanResult?.meterImageUrl || row.meterImageUrl;
  const breakdown = parseBreakdownJson(row.tariffBreakdownJson);

  const handleScan = async () => {
    if (!file) {
      toast.error('Vui lòng chọn hoặc chụp ảnh đồng hồ');
      return;
    }
    setScanning(true);
    try {
      const res = await utilityApi.aiScan({
        apartmentId: row.apartmentId,
        utilityType,
        billingYear,
        billingMonth,
        file,
      });
      setScanResult(res);
      setReadingId(res.readingId);
      if (res.previousIndex != null) setPreviousIndex(String(res.previousIndex));
      if (res.aiDetectedIndex != null) setConfirmedIndex(String(res.aiDetectedIndex));
      if (res.aiAvailable && res.readable) {
        toast.success('AI đã nhận diện chỉ số đồng hồ');
      } else {
        toast.info(res.message || 'Vui lòng kiểm tra ảnh và nhập thủ công');
      }
      onCompleted?.();
    } catch (err) {
      toast.error(formatAiErrorMessage(err));
    } finally {
      setScanning(false);
    }
  };

  const handleConfirmOrSubmit = async (e) => {
    e.preventDefault();
    if (
      confirmedIndex === '' ||
      Number.isNaN(Number(confirmedIndex)) ||
      Number(confirmedIndex) < 0
    ) {
      toast.error('Vui lòng nhập chỉ số hợp lệ (>= 0)');
      return;
    }
    setConfirming(true);
    try {
      if (technicianMode) {
        await utilityApi.technicianSubmit({
          apartmentId: row.apartmentId,
          utilityType,
          billingYear,
          billingMonth,
          previousIndex: prevNum,
          currentIndex: Number(confirmedIndex),
          note: note || null,
        });
        toast.success('Đã gửi chỉ số chờ Quản lý/Kế toán xác nhận');
      } else {
        let targetId = readingId;
        if (!targetId) {
          const savedRows = await utilityApi.saveBatch({
            utilityType,
            billingYear,
            billingMonth,
            readings: [
              {
                apartmentId: row.apartmentId,
                previousIndex: prevNum,
                currentIndex: Number(confirmedIndex),
                note: note || null,
              },
            ],
          });
          targetId = savedRows?.[0]?.readingId;
        }
        if (targetId && (scanResult || row.status !== 'CONFIRMED' || isDecrease)) {
          await utilityApi.confirmReading(targetId, {
            confirmedIndex: Number(confirmedIndex),
            previousIndex: prevNum,
            note: note || null,
            resolveDecreaseAnomaly: isDecrease ? resolveDecreaseAnomaly : false,
            anomalyResolutionNote: isDecrease ? anomalyResolutionNote : null,
          });
        }
        toast.success(`Đã xác nhận chỉ số căn hộ ${row.apartmentCode}`);
      }
      onCompleted?.();
      onClose();
    } catch (err) {
      toast.error(formatAiErrorMessage(err));
    } finally {
      setConfirming(false);
    }
  };

  const statusMeta = READING_STATUS_META[scanResult?.status || row.status] || {
    label: row.status,
    variant: 'neutral',
  };

  return (
    <Modal
      open={open}
      onClose={onClose}
      maxWidth="max-w-2xl"
      title={`Đồng hồ ${utilityType === 'ELECTRICITY' ? 'Điện' : 'Nước'} — Căn hộ ${row.apartmentCode}`}
    >
      <div className="space-y-4 text-sm">
        <div className="flex flex-wrap items-center justify-between gap-2 bg-ocean-surface p-3 rounded-lg">
          <div>
            Kỳ:{' '}
            <strong>
              {billingMonth}/{billingYear}
            </strong>{' '}
            · Trạng thái: <Badge variant={statusMeta.variant}>{statusMeta.label}</Badge>
          </div>
          {row.aiConfidence != null && (
            <div className="text-xs text-ocean-text/75">
              Độ tin cậy AI: <strong>{Math.round(Number(row.aiConfidence) * 100)}%</strong> (
              {row.aiModel || 'Vision'})
            </div>
          )}
        </div>

        {/* Upload & AI Vision Scan */}
        <div className="rounded-lg border border-ocean-border/20 p-3.5 space-y-3 bg-white">
          <div className="font-medium text-ocean-text flex items-center gap-1.5">
            <Sparkles className="h-4 w-4 text-ocean-primary" /> Nhận diện chỉ số từ ảnh (AI Vision)
          </div>
          <div className="flex flex-wrap items-center gap-2">
            {mediaAdapter.isNativeMediaSupported() ? (
              <button
                type="button"
                onClick={async () => {
                  try {
                    const picked = await mediaAdapter.captureOrPickSingleImage({
                      preferCamera: false,
                    });
                    if (picked) setFile(picked);
                  } catch (err) {
                    toast.error(extractApiError(err, 'Không thể truy cập Camera'));
                  }
                }}
                className="inline-flex items-center gap-2 px-3 py-2 rounded-lg border border-ocean-border/25 bg-ocean-surface hover:bg-ocean-surface-muted text-xs font-medium"
              >
                <Camera className="h-4 w-4 text-ocean-primary" />
                <span>{file ? file.name : 'Chọn / Chụp ảnh đồng hồ'}</span>
              </button>
            ) : (
              <label className="inline-flex items-center gap-2 px-3 py-2 rounded-lg border border-ocean-border/25 bg-ocean-surface hover:bg-ocean-surface-muted cursor-pointer text-xs font-medium">
                <Camera className="h-4 w-4 text-ocean-primary" />
                <span>{file ? file.name : 'Chọn / Chụp ảnh đồng hồ'}</span>
                <input
                  type="file"
                  accept="image/jpeg,image/png,image/webp"
                  capture="environment"
                  className="hidden"
                  onChange={(e) => setFile(e.target.files?.[0] || null)}
                />
              </label>
            )}
            <Button size="sm" onClick={handleScan} loading={scanning} disabled={!file}>
              <Upload className="h-3.5 w-3.5" /> Tải ảnh & Nhận diện AI
            </Button>
          </div>

          {scanResult && (
            <div
              className={`rounded-lg p-3 text-xs border ${
                scanResult.anomalyFlag || !scanResult.readable
                  ? 'bg-amber-50 border-amber-200 text-amber-900'
                  : 'bg-emerald-50 border-emerald-200 text-emerald-900'
              }`}
            >
              <div className="font-semibold flex items-center gap-1.5">
                {scanResult.anomalyFlag || !scanResult.readable ? (
                  <AlertTriangle className="h-4 w-4 text-amber-600" />
                ) : (
                  <CheckCircle2 className="h-4 w-4 text-emerald-600" />
                )}
                <span>{scanResult.message}</span>
              </div>
              {scanResult.aiAvailable && (
                <div className="mt-1 space-x-3">
                  <span>
                    Chất lượng: <strong>{scanResult.imageQuality}</strong>
                  </span>
                  {scanResult.confidence != null && (
                    <span>
                      Độ tin cậy:{' '}
                      <strong>{Math.round(Number(scanResult.confidence) * 100)}%</strong>
                    </span>
                  )}
                  {scanResult.aiDetectedIndex != null && (
                    <span>
                      AI đề xuất:{' '}
                      <strong>
                        {scanResult.aiDetectedIndex} {unitLabel}
                      </strong>
                    </span>
                  )}
                </div>
              )}
            </div>
          )}

          {imageUrl && (
            <div className="pt-1">
              <div className="text-xs text-ocean-text/65 mb-1">Ảnh đồng hồ đã lưu:</div>
              <img
                src={resolveMediaUrl(imageUrl)}
                alt={`Đồng hồ ${row.apartmentCode}`}
                className="max-h-48 rounded-lg border border-ocean-border/20 object-contain bg-slate-50"
              />
            </div>
          )}
        </div>

        {row.anomalyFlag && row.anomalyReason && !scanResult && (
          <div className="rounded-lg border border-red-200 bg-red-50 p-3 text-xs text-red-800 flex items-start gap-2">
            <AlertTriangle className="h-4 w-4 shrink-0 mt-0.5" />
            <div>
              <strong>Cảnh báo bất thường:</strong> {row.anomalyReason}
            </div>
          </div>
        )}

        {/* Staff confirmation form */}
        <form onSubmit={handleConfirmOrSubmit} className="space-y-3">
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <Input
              label={`Chỉ số cũ (${unitLabel})`}
              type="number"
              step="0.01"
              min="0"
              value={previousIndex}
              onChange={(e) => setPreviousIndex(e.target.value)}
              disabled={row.status === 'BILLED'}
            />
            <Input
              label={`Chỉ số xác nhận (${unitLabel})`}
              type="number"
              step="0.01"
              min="0"
              required
              placeholder="Nhập chỉ số"
              value={confirmedIndex}
              onChange={(e) => setConfirmedIndex(e.target.value)}
              disabled={row.status === 'BILLED'}
            />
            <div className="space-y-2">
              <label className="block text-sm font-medium text-ocean-text">Tiêu thụ dự kiến</label>
              <div className="rounded-lg border border-ocean-border/20 bg-ocean-surface px-3 py-2 font-semibold">
                {currNum === null || Number.isNaN(currNum)
                  ? '—'
                  : `${(currNum - prevNum).toFixed(2)} ${unitLabel}`}
              </div>
            </div>
          </div>

          {isDecrease && !technicianMode && (
            <div className="rounded-lg border border-amber-300 bg-amber-50 p-3 space-y-2">
              <div className="text-xs font-semibold text-amber-900">
                Chỉ số mới nhỏ hơn chỉ số cũ! Hệ thống không tự động tính tiền. Vui lòng kiểm tra
                đồng hồ trước khi xác nhận xử lý.
              </div>
              <Checkbox
                label="Tôi đã kiểm tra thực tế và xác nhận xử lý trường hợp chỉ số giảm / quay vòng"
                checked={resolveDecreaseAnomaly}
                onChange={(e) => setResolveDecreaseAnomaly(e.target.checked)}
              />
              {resolveDecreaseAnomaly && (
                <Input
                  label="Biên bản / Lý do xử lý *"
                  required
                  value={anomalyResolutionNote}
                  onChange={(e) => setAnomalyResolutionNote(e.target.value)}
                  placeholder="VD: Thay đồng hồ mới ngày 15, chốt tiêu thụ kỳ này = 0"
                />
              )}
            </div>
          )}

          <Textarea
            label="Ghi chú"
            rows={2}
            value={note}
            onChange={(e) => setNote(e.target.value)}
            disabled={row.status === 'BILLED'}
          />

          {breakdown && (
            <div className="rounded-lg border border-ocean-border/20 bg-ocean-surface/60 p-3 space-y-2">
              <div className="flex items-center justify-between text-xs font-semibold text-ocean-primary-strong">
                <span>
                  Chi tiết tính tiền ({breakdown.tariffCode} — {breakdown.pricingMethod})
                </span>
                <span>Tổng: {formatCurrency(breakdown.totalAmount)}</span>
              </div>
              {Array.isArray(breakdown.tiers) && breakdown.tiers.length > 0 && (
                <div className="space-y-1 text-xs">
                  {breakdown.tiers.map((t, idx) => (
                    <div key={idx} className="flex justify-between text-ocean-text/80">
                      <span>
                        {t.label} ({t.unitsUsed} {unitLabel} × {formatCurrency(t.unitPrice)})
                      </span>
                      <strong>{formatCurrency(t.amount)}</strong>
                    </div>
                  ))}
                </div>
              )}
              <div className="border-t border-ocean-border/15 pt-1.5 flex flex-wrap justify-between text-xs text-ocean-text/75">
                <span>Tiền hàng: {formatCurrency(breakdown.subtotal)}</span>
                <span>
                  VAT ({breakdown.vatPercent}%): {formatCurrency(breakdown.vatAmount)}
                </span>
                <span>Phụ phí: {formatCurrency(breakdown.surchargeAmount)}</span>
              </div>
            </div>
          )}

          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={onClose}>
              Đóng
            </Button>
            {row.status !== 'BILLED' && (canConfirm || technicianMode) && (
              <Button type="submit" loading={confirming}>
                <CheckCircle2 className="h-4 w-4" />
                {technicianMode ? 'Gửi chờ xác nhận' : 'Xác nhận chỉ số'}
              </Button>
            )}
          </div>
        </form>
      </div>
    </Modal>
  );
}
