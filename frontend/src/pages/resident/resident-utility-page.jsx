import { useEffect, useMemo, useState } from 'react';
import { AlertTriangle, Droplets, Eye, Image as ImageIcon, Zap } from 'lucide-react';
import { utilityApi } from '../../services/endpoints';
import {
  extractApiError,
  formatCurrency,
  formatDateTime,
  resolveMediaUrl,
} from '../../utils/formatters';
import {
  Badge,
  Button,
  Card,
  EmptyState,
  ErrorState,
  LoadingState,
  Select,
} from '../../components/ui';
import { Pagination } from '../../components/data-table';
import { useMediaQuery } from '../../hooks/use-media-query';
import { Modal } from '../../components/modal';
import {
  parseBreakdownJson,
  READING_STATUS_META,
  paginateRows,
} from '../../components/utility/utility-constants';

export function ResidentUtilityPage() {
  const isDesktop = useMediaQuery('(min-width: 768px)');
  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [utilityFilter, setUtilityFilter] = useState('ALL');
  const [selectedRow, setSelectedRow] = useState(null);
  const [page, setPage] = useState(0);

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      setRows((await utilityApi.myReadings()) || []);
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const filtered = useMemo(() => {
    if (utilityFilter === 'ALL') return rows;
    return rows.filter((r) => r.utilityType === utilityFilter);
  }, [rows, utilityFilter]);

  useEffect(() => {
    setPage(0);
  }, [utilityFilter]);

  const paginatedRows = useMemo(() => paginateRows(filtered, page), [filtered, page]);
  const anomalyRows = useMemo(() => rows.filter((r) => r.anomalyFlag), [rows]);

  const breakdown = selectedRow ? parseBreakdownJson(selectedRow.tariffBreakdownJson) : null;

  return (
    <div className="space-y-6">
      {anomalyRows.length > 0 && (
        <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-900 flex items-start gap-2.5">
          <AlertTriangle className="h-5 w-5 text-red-600 shrink-0 mt-0.5" />
          <div>
            <div className="font-semibold">
              Cảnh báo tiêu thụ điện / nước bất thường ({anomalyRows.length} kỳ ghi)
            </div>
            <div className="text-xs mt-0.5 text-red-800">
              {anomalyRows[0].anomalyReason ||
                'Hệ thống phát hiện sản lượng tăng đột biến. Vui lòng kiểm tra đồng hồ hoặc liên hệ Ban quản lý.'}
            </div>
          </div>
        </div>
      )}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Chỉ số Điện / Nước căn hộ</h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Theo dõi lịch sử tiêu thụ, ảnh đồng hồ đối chứng và chi tiết cách tính phí theo từng kỳ
            (chỉ xem)
          </p>
        </div>
        <div className="w-52">
          <Select value={utilityFilter} onChange={(e) => setUtilityFilter(e.target.value)}>
            <option value="ALL">Tất cả (Điện &amp; Nước)</option>
            <option value="ELECTRICITY">Điện sinh hoạt</option>
            <option value="WATER">Nước sinh hoạt</option>
          </Select>
        </div>
      </div>

      <Card>
        {loading ? (
          <LoadingState />
        ) : error ? (
          <ErrorState message={error} onRetry={load} />
        ) : filtered.length === 0 ? (
          <EmptyState
            title="Chưa có dữ liệu chỉ số"
            description="Khi Ban quản lý ghi nhận và xác nhận chỉ số căn hộ của bạn, lịch sử tiêu thụ sẽ hiển thị tại đây."
          />
        ) : !isDesktop ? (
          <div className="space-y-3">
            {paginatedRows.items.map((row) => {
              const unit = row.utilityType === 'ELECTRICITY' ? 'kWh' : 'm³';
              const statusMeta = READING_STATUS_META[row.status] || {
                label: row.status,
                variant: 'neutral',
              };
              return (
                <div
                  key={`${row.readingId || row.apartmentId}-${row.utilityType}-${row.billingYear}-${row.billingMonth}`}
                  data-hh-resident-utility-card="true"
                  className="rounded-xl border border-ocean-border/15 bg-white p-3.5 shadow-sm space-y-2.5"
                >
                  <div className="flex items-start justify-between gap-2 border-b border-ocean-border/10 pb-2">
                    <div>
                      <div className="flex items-center gap-1.5 font-semibold text-ocean-text">
                        {row.utilityType === 'ELECTRICITY' ? (
                          <Zap className="h-3.5 w-3.5 text-amber-500 shrink-0" />
                        ) : (
                          <Droplets className="h-3.5 w-3.5 text-sky-500 shrink-0" />
                        )}
                        <span>
                          {row.apartmentCode} ·{' '}
                          {row.utilityType === 'ELECTRICITY' ? 'Điện' : 'Nước'}
                        </span>
                      </div>
                      <div className="text-xs text-ocean-text/60">
                        Kỳ {String(row.billingMonth).padStart(2, '0')}/{row.billingYear}
                      </div>
                    </div>
                    <div className="flex flex-wrap items-center justify-end gap-1">
                      <Badge variant={statusMeta.variant}>{statusMeta.label}</Badge>
                      {row.anomalyFlag && row.status !== 'ANOMALY' && (
                        <Badge variant="danger">
                          <AlertTriangle className="h-3 w-3 inline mr-0.5" /> Bất thường
                        </Badge>
                      )}
                    </div>
                  </div>

                  <dl className="space-y-1.5 text-sm">
                    <div className="flex items-center justify-between gap-2">
                      <dt className="text-xs text-ocean-text/60">Chỉ số cũ → mới</dt>
                      <dd className="text-ocean-text">
                        {row.previousIndex ?? 0} → <strong>{row.currentIndex ?? '—'}</strong> {unit}
                      </dd>
                    </div>
                    <div className="flex items-center justify-between gap-2">
                      <dt className="text-xs text-ocean-text/60">Tiêu thụ</dt>
                      <dd>
                        {row.consumption != null ? (
                          <Badge variant="info">
                            {row.consumption} {unit}
                          </Badge>
                        ) : (
                          '—'
                        )}
                      </dd>
                    </div>
                    <div className="flex items-center justify-between gap-2">
                      <dt className="text-xs text-ocean-text/60">Thành tiền</dt>
                      <dd className="font-semibold text-ocean-primary-strong">
                        {row.calculatedTotalAmount != null
                          ? formatCurrency(row.calculatedTotalAmount)
                          : '—'}
                      </dd>
                    </div>
                  </dl>

                  {row.anomalyReason && (
                    <div className="text-xs text-red-700 break-words">{row.anomalyReason}</div>
                  )}

                  <div className="border-t border-ocean-border/10 pt-2">
                    <Button size="sm" variant="secondary" onClick={() => setSelectedRow(row)}>
                      <Eye className="h-3.5 w-3.5" /> Xem
                    </Button>
                  </div>
                </div>
              );
            })}
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="border-b border-ocean-border/15 text-left text-xs uppercase text-ocean-text/65">
                  <th className="py-2.5 px-3">Kỳ</th>
                  <th className="py-2.5 px-3">Căn hộ</th>
                  <th className="py-2.5 px-3">Loại</th>
                  <th className="py-2.5 px-3">Chỉ số cũ → mới</th>
                  <th className="py-2.5 px-3">Tiêu thụ</th>
                  <th className="py-2.5 px-3">Thành tiền</th>
                  <th className="py-2.5 px-3">Trạng thái</th>
                  <th className="py-2.5 px-3 text-right">Chi tiết</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-ocean-border/10">
                {paginatedRows.items.map((row) => {
                  const unit = row.utilityType === 'ELECTRICITY' ? 'kWh' : 'm³';
                  const statusMeta = READING_STATUS_META[row.status] || {
                    label: row.status,
                    variant: 'neutral',
                  };
                  return (
                    <tr
                      key={`${row.readingId || row.apartmentId}-${row.utilityType}-${row.billingYear}-${row.billingMonth}`}
                      className="hover:bg-ocean-surface/50"
                    >
                      <td className="py-2.5 px-3 font-medium">
                        {String(row.billingMonth).padStart(2, '0')}/{row.billingYear}
                      </td>
                      <td className="py-2.5 px-3 font-semibold text-ocean-text">
                        {row.apartmentCode}
                      </td>
                      <td className="py-2.5 px-3">
                        <span className="inline-flex items-center gap-1.5">
                          {row.utilityType === 'ELECTRICITY' ? (
                            <Zap className="h-3.5 w-3.5 text-amber-500" />
                          ) : (
                            <Droplets className="h-3.5 w-3.5 text-sky-500" />
                          )}
                          {row.utilityType === 'ELECTRICITY' ? 'Điện' : 'Nước'}
                        </span>
                      </td>
                      <td className="py-2.5 px-3">
                        {row.previousIndex ?? 0} → <strong>{row.currentIndex ?? '—'}</strong> {unit}
                      </td>
                      <td className="py-2.5 px-3">
                        {row.consumption != null ? (
                          <Badge variant="info">
                            {row.consumption} {unit}
                          </Badge>
                        ) : (
                          '—'
                        )}
                      </td>
                      <td className="py-2.5 px-3 font-semibold text-ocean-primary-strong">
                        {row.calculatedTotalAmount != null
                          ? formatCurrency(row.calculatedTotalAmount)
                          : '—'}
                      </td>
                      <td className="py-2.5 px-3 space-y-1">
                        <div className="flex flex-wrap items-center gap-1">
                          <Badge variant={statusMeta.variant}>{statusMeta.label}</Badge>
                          {row.anomalyFlag && row.status !== 'ANOMALY' && (
                            <Badge variant="danger">
                              <AlertTriangle className="h-3 w-3 inline mr-0.5" /> Bất thường
                            </Badge>
                          )}
                        </div>
                        {row.anomalyReason && (
                          <div
                            className="text-[11px] text-red-700 max-w-[180px] truncate"
                            title={row.anomalyReason}
                          >
                            {row.anomalyReason}
                          </div>
                        )}
                      </td>
                      <td className="py-2.5 px-3 text-right">
                        <Button size="sm" variant="secondary" onClick={() => setSelectedRow(row)}>
                          <Eye className="h-3.5 w-3.5" /> Xem
                        </Button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
        {!loading && !error && filtered.length > 0 && (
          <Pagination
            page={paginatedRows.page}
            totalPages={paginatedRows.totalPages}
            totalElements={paginatedRows.totalElements}
            onPageChange={setPage}
          />
        )}
      </Card>

      <Modal
        open={Boolean(selectedRow)}
        onClose={() => setSelectedRow(null)}
        maxWidth="max-w-xl"
        title={
          selectedRow
            ? `Chi tiết chỉ số ${selectedRow.utilityType === 'ELECTRICITY' ? 'Điện' : 'Nước'} kỳ ${selectedRow.billingMonth}/${selectedRow.billingYear} — ${selectedRow.apartmentCode}`
            : ''
        }
      >
        {selectedRow && (
          <div className="space-y-4 text-sm">
            <div className="grid grid-cols-2 gap-3 bg-ocean-surface p-3 rounded-lg">
              <div>
                <div className="text-xs text-ocean-text/65">Chỉ số cũ → mới</div>
                <div className="font-semibold">
                  {selectedRow.previousIndex ?? 0} → {selectedRow.currentIndex ?? '—'}{' '}
                  {selectedRow.utilityType === 'ELECTRICITY' ? 'kWh' : 'm³'}
                </div>
              </div>
              <div>
                <div className="text-xs text-ocean-text/65">Tổng tiêu thụ</div>
                <div className="font-semibold text-ocean-primary-strong">
                  {selectedRow.consumption ?? 0}{' '}
                  {selectedRow.utilityType === 'ELECTRICITY' ? 'kWh' : 'm³'}
                </div>
              </div>
              <div>
                <div className="text-xs text-ocean-text/65">Người xác nhận</div>
                <div>{selectedRow.confirmedByName || 'Đang chờ'}</div>
              </div>
              <div>
                <div className="text-xs text-ocean-text/65">Thời gian xác nhận</div>
                <div>{selectedRow.confirmedAt ? formatDateTime(selectedRow.confirmedAt) : '—'}</div>
              </div>
            </div>

            {selectedRow.meterImageUrl && (
              <div>
                <div className="flex items-center gap-1.5 text-xs font-medium text-ocean-text/75 mb-1.5">
                  <ImageIcon className="h-3.5 w-3.5" /> Ảnh đồng hồ đối chứng
                </div>
                <img
                  src={resolveMediaUrl(selectedRow.meterImageUrl)}
                  alt={`Đồng hồ ${selectedRow.apartmentCode}`}
                  className="max-h-56 rounded-lg border border-ocean-border/20 object-contain bg-slate-50"
                />
              </div>
            )}

            {breakdown && (
              <div className="rounded-lg border border-ocean-border/20 p-3.5 space-y-2 bg-ocean-surface/50">
                <div className="flex items-center justify-between font-semibold text-ocean-primary-strong">
                  <span>Cách tính phí ({breakdown.tariffName || breakdown.tariffCode})</span>
                  <span>{formatCurrency(breakdown.totalAmount)}</span>
                </div>
                {Array.isArray(breakdown.tiers) && breakdown.tiers.length > 0 && (
                  <div className="space-y-1 text-xs">
                    {breakdown.tiers.map((t, idx) => (
                      <div key={idx} className="flex justify-between">
                        <span>
                          {t.label}: {t.unitsUsed} × {formatCurrency(t.unitPrice)}
                        </span>
                        <strong>{formatCurrency(t.amount)}</strong>
                      </div>
                    ))}
                  </div>
                )}
                <div className="border-t border-ocean-border/15 pt-2 flex flex-wrap justify-between text-xs text-ocean-text/75">
                  <span>Tạm tính: {formatCurrency(breakdown.subtotal)}</span>
                  <span>
                    VAT ({breakdown.vatPercent}%): {formatCurrency(breakdown.vatAmount)}
                  </span>
                  <span>Phụ phí: {formatCurrency(breakdown.surchargeAmount)}</span>
                </div>
              </div>
            )}
          </div>
        )}
      </Modal>
    </div>
  );
}
