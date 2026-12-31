import { useCallback, useEffect, useMemo, useState } from 'react';
import { AlertTriangle, Camera, Droplets, Send, Zap } from 'lucide-react';
import { utilityApi } from '../../services/endpoints';
import { useToast } from '../../contexts/toast-context';
import { extractApiError, formatDateTime } from '../../utils/formatters';
import {
  Badge,
  Button,
  Card,
  EmptyState,
  ErrorState,
  Input,
  LoadingState,
  Select,
} from '../../components/ui';
import { Pagination } from '../../components/data-table';
import { useMediaQuery } from '../../hooks/use-media-query';
import { READING_STATUS_META, paginateRows } from '../../components/utility/utility-constants';
import { UtilityAiScanModal } from '../../components/utility/utility-ai-scan-modal';

export function TechnicianUtilityPage() {
  const isDesktop = useMediaQuery('(min-width: 768px)');
  const toast = useToast();
  const now = new Date();
  const [year, setYear] = useState(now.getFullYear());
  const [month, setMonth] = useState(now.getMonth() + 1);
  const [utilityType, setUtilityType] = useState('ELECTRICITY');
  const [keyword, setKeyword] = useState('');
  const [rows, setRows] = useState([]);
  const [edits, setEdits] = useState({});
  const [loading, setLoading] = useState(true);
  const [submittingId, setSubmittingId] = useState(null);
  const [error, setError] = useState('');
  const [scanRow, setScanRow] = useState(null);
  const [page, setPage] = useState(0);

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await utilityApi.technicianTasks({ year, month, utilityType });
      setRows(data || []);
      const nextEdits = {};
      (data || []).forEach((r) => {
        nextEdits[r.apartmentId] = {
          previousIndex: r.previousIndex ?? 0,
          currentIndex: r.currentIndex ?? r.aiDetectedIndex ?? '',
          note: r.note || '',
        };
      });
      setEdits(nextEdits);
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  }, [year, month, utilityType]);

  useEffect(() => {
    load();
  }, [load]);

  const filteredRows = useMemo(() => {
    const q = keyword.trim().toLowerCase();
    if (!q) return rows;
    return rows.filter(
      (r) =>
        r.apartmentCode?.toLowerCase().includes(q) || r.buildingName?.toLowerCase().includes(q),
    );
  }, [rows, keyword]);

  useEffect(() => {
    setPage(0);
  }, [year, month, utilityType, keyword]);

  const paginatedRows = useMemo(() => paginateRows(filteredRows, page), [filteredRows, page]);

  const updateCell = (apartmentId, field, value) => {
    setEdits((prev) => ({
      ...prev,
      [apartmentId]: {
        ...(prev[apartmentId] || { previousIndex: 0, currentIndex: '', note: '' }),
        [field]: value,
      },
    }));
  };

  const handleSubmitRow = async (row) => {
    const cell = edits[row.apartmentId];
    if (
      !cell ||
      cell.currentIndex === '' ||
      Number.isNaN(Number(cell.currentIndex)) ||
      Number(cell.currentIndex) < 0
    ) {
      toast.error('Vui lòng nhập chỉ số hợp lệ (>= 0)');
      return;
    }
    setSubmittingId(row.apartmentId);
    try {
      await utilityApi.technicianSubmit({
        apartmentId: row.apartmentId,
        utilityType,
        billingYear: Number(year),
        billingMonth: Number(month),
        previousIndex: Number(cell.previousIndex || 0),
        currentIndex: Number(cell.currentIndex),
        note: cell.note || null,
      });
      toast.success(`Đã gửi chỉ số căn hộ ${row.apartmentCode} chờ Quản lý/Kế toán xác nhận`);
      await load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmittingId(null);
    }
  };

  const unitLabel = utilityType === 'ELECTRICITY' ? 'kWh' : 'm³';

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold text-ocean-text">
          Ghi chỉ số Điện / Nước (Kỹ thuật)
        </h1>
        <p className="text-sm text-ocean-text/65 mt-1">
          Chụp ảnh đồng hồ để AI đọc chỉ số hoặc nhập tay và gửi về Quản lý / Kế toán xác nhận
        </p>
      </div>

      <Card>
        <div className="grid grid-cols-1 sm:grid-cols-4 gap-3 mb-5">
          <Select
            label="Loại đồng hồ"
            value={utilityType}
            onChange={(e) => setUtilityType(e.target.value)}
          >
            <option value="ELECTRICITY">Điện sinh hoạt (kWh)</option>
            <option value="WATER">Nước sinh hoạt (m³)</option>
          </Select>
          <Select label="Tháng" value={month} onChange={(e) => setMonth(Number(e.target.value))}>
            {Array.from({ length: 12 }, (_, i) => i + 1).map((m) => (
              <option key={m} value={m}>
                Tháng {m}
              </option>
            ))}
          </Select>
          <Input
            label="Năm"
            type="number"
            min={2020}
            max={2100}
            value={year}
            onChange={(e) => setYear(Number(e.target.value) || now.getFullYear())}
          />
          <Input
            label="Tìm căn hộ"
            placeholder="VD: A0101..."
            value={keyword}
            onChange={(e) => setKeyword(e.target.value)}
          />
        </div>

        {loading ? (
          <LoadingState />
        ) : error ? (
          <ErrorState message={error} onRetry={load} />
        ) : filteredRows.length === 0 ? (
          <EmptyState
            title="Chưa có nhiệm vụ ghi chỉ số nào trong kỳ"
            description="Quản lý cần tạo kỳ ghi hoặc phân công bạn phụ trách để danh sách căn hộ hiển thị tại đây."
          />
        ) : !isDesktop ? (
          <div className="space-y-3">
            {paginatedRows.items.map((row) => {
              const cell = edits[row.apartmentId] || {
                previousIndex: 0,
                currentIndex: '',
                note: '',
              };
              const locked = row.status === 'CONFIRMED' || row.status === 'BILLED';
              const statusMeta = READING_STATUS_META[row.status] || {
                label: row.status,
                variant: 'neutral',
              };
              const prevId = `tech-card-prev-${row.apartmentId}`;
              const currId = `tech-card-curr-${row.apartmentId}`;
              const noteId = `tech-card-note-${row.apartmentId}`;

              return (
                <div
                  key={row.apartmentId}
                  data-hh-tech-utility-card="true"
                  className="rounded-xl border border-ocean-border/15 bg-white p-3.5 shadow-sm space-y-3"
                >
                  <div className="flex items-start justify-between gap-2 border-b border-ocean-border/10 pb-2.5">
                    <div>
                      <div className="flex items-center gap-1.5 font-semibold text-ocean-text">
                        {utilityType === 'ELECTRICITY' ? (
                          <Zap className="h-3.5 w-3.5 text-amber-500 shrink-0" />
                        ) : (
                          <Droplets className="h-3.5 w-3.5 text-sky-500 shrink-0" />
                        )}
                        <span>{row.apartmentCode}</span>
                      </div>
                      <div className="text-[11px] text-ocean-text/55">Tầng {row.floorNumber}</div>
                    </div>
                    <div className="space-y-1 text-right">
                      <div className="flex flex-wrap items-center justify-end gap-1">
                        <Badge variant={statusMeta.variant}>{statusMeta.label}</Badge>
                        {row.anomalyFlag && (
                          <Badge variant="danger">
                            <AlertTriangle className="h-3 w-3 inline mr-0.5" /> Bất thường
                          </Badge>
                        )}
                      </div>
                      {row.recordedAt && (
                        <div className="text-[11px] text-ocean-text/50">
                          {formatDateTime(row.recordedAt)}
                        </div>
                      )}
                    </div>
                  </div>

                  <div className="grid grid-cols-2 gap-2.5">
                    <div className="space-y-1 min-w-0">
                      <label
                        htmlFor={prevId}
                        className="block text-xs font-medium text-ocean-text/75"
                      >
                        Chỉ số cũ ({unitLabel})
                      </label>
                      <input
                        id={prevId}
                        type="number"
                        inputMode="decimal"
                        step="0.01"
                        min="0"
                        disabled={locked}
                        value={cell.previousIndex}
                        onChange={(e) =>
                          updateCell(row.apartmentId, 'previousIndex', e.target.value)
                        }
                        className="w-full rounded-lg border border-ocean-border/25 px-2.5 py-2 text-base disabled:bg-slate-100"
                      />
                    </div>
                    <div className="space-y-1 min-w-0">
                      <label
                        htmlFor={currId}
                        className="block text-xs font-medium text-ocean-text/75"
                      >
                        Chỉ số mới ({unitLabel})
                      </label>
                      <input
                        id={currId}
                        type="number"
                        inputMode="decimal"
                        step="0.01"
                        min="0"
                        disabled={locked}
                        placeholder="Nhập chỉ số"
                        value={cell.currentIndex}
                        onChange={(e) =>
                          updateCell(row.apartmentId, 'currentIndex', e.target.value)
                        }
                        className="w-full rounded-lg border border-ocean-border/25 px-2.5 py-2 text-base disabled:bg-slate-100"
                      />
                    </div>
                  </div>

                  <div className="space-y-1">
                    <label
                      htmlFor={noteId}
                      className="block text-xs font-medium text-ocean-text/75"
                    >
                      Ghi chú
                    </label>
                    <input
                      id={noteId}
                      type="text"
                      disabled={locked}
                      value={cell.note}
                      placeholder="Ghi chú..."
                      onChange={(e) => updateCell(row.apartmentId, 'note', e.target.value)}
                      className="w-full rounded-lg border border-ocean-border/20 px-2.5 py-2 text-base disabled:bg-slate-100"
                    />
                  </div>

                  <div className="flex flex-wrap items-center gap-2 border-t border-ocean-border/10 pt-2.5">
                    <Button size="sm" variant="secondary" onClick={() => setScanRow(row)}>
                      <Camera className="h-3.5 w-3.5" /> Chụp / AI Scan
                    </Button>
                    {!locked && (
                      <Button
                        size="sm"
                        loading={submittingId === row.apartmentId}
                        onClick={() => handleSubmitRow(row)}
                      >
                        <Send className="h-3.5 w-3.5" /> Gửi chỉ số
                      </Button>
                    )}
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
                  <th className="py-2.5 px-3">Căn hộ</th>
                  <th className="py-2.5 px-3">Chỉ số cũ ({unitLabel})</th>
                  <th className="py-2.5 px-3">Chỉ số mới ({unitLabel})</th>
                  <th className="py-2.5 px-3">Trạng thái</th>
                  <th className="py-2.5 px-3">Ghi chú</th>
                  <th className="py-2.5 px-3 text-right">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-ocean-border/10">
                {paginatedRows.items.map((row) => {
                  const cell = edits[row.apartmentId] || {
                    previousIndex: 0,
                    currentIndex: '',
                    note: '',
                  };
                  const locked = row.status === 'CONFIRMED' || row.status === 'BILLED';
                  const statusMeta = READING_STATUS_META[row.status] || {
                    label: row.status,
                    variant: 'neutral',
                  };
                  return (
                    <tr key={row.apartmentId} className="hover:bg-ocean-surface/50">
                      <td className="py-2.5 px-3 font-semibold text-ocean-text">
                        <div className="flex items-center gap-1.5">
                          {utilityType === 'ELECTRICITY' ? (
                            <Zap className="h-3.5 w-3.5 text-amber-500" />
                          ) : (
                            <Droplets className="h-3.5 w-3.5 text-sky-500" />
                          )}
                          <span>{row.apartmentCode}</span>
                        </div>
                        <div className="text-[11px] font-normal text-ocean-text/55">
                          Tầng {row.floorNumber}
                        </div>
                      </td>
                      <td className="py-2.5 px-3 w-32">
                        <input
                          id={`tech-table-prev-${row.apartmentId}`}
                          aria-label={`Chỉ số cũ ${row.apartmentCode}`}
                          type="number"
                          inputMode="decimal"
                          step="0.01"
                          min="0"
                          disabled={locked}
                          value={cell.previousIndex}
                          onChange={(e) =>
                            updateCell(row.apartmentId, 'previousIndex', e.target.value)
                          }
                          className="w-full rounded-lg border border-ocean-border/25 px-2.5 py-1.5 text-sm disabled:bg-slate-100"
                        />
                      </td>
                      <td className="py-2.5 px-3 w-36">
                        <input
                          id={`tech-table-curr-${row.apartmentId}`}
                          aria-label={`Chỉ số mới ${row.apartmentCode}`}
                          type="number"
                          inputMode="decimal"
                          step="0.01"
                          min="0"
                          disabled={locked}
                          placeholder="Nhập chỉ số"
                          value={cell.currentIndex}
                          onChange={(e) =>
                            updateCell(row.apartmentId, 'currentIndex', e.target.value)
                          }
                          className="w-full rounded-lg border border-ocean-border/25 px-2.5 py-1.5 text-sm disabled:bg-slate-100"
                        />
                      </td>
                      <td className="py-2.5 px-3 space-y-1">
                        <div className="flex flex-wrap items-center gap-1">
                          <Badge variant={statusMeta.variant}>{statusMeta.label}</Badge>
                          {row.anomalyFlag && (
                            <Badge variant="danger">
                              <AlertTriangle className="h-3 w-3 inline mr-0.5" /> Bất thường
                            </Badge>
                          )}
                        </div>
                        {row.recordedAt && (
                          <div className="text-[11px] text-ocean-text/50">
                            {formatDateTime(row.recordedAt)}
                          </div>
                        )}
                      </td>
                      <td className="py-2.5 px-3">
                        <input
                          id={`tech-table-note-${row.apartmentId}`}
                          aria-label={`Ghi chú ${row.apartmentCode}`}
                          type="text"
                          disabled={locked}
                          value={cell.note}
                          title={cell.note || ''}
                          placeholder="Ghi chú..."
                          onChange={(e) => updateCell(row.apartmentId, 'note', e.target.value)}
                          className="w-full min-w-[180px] rounded-lg border border-ocean-border/20 px-2.5 py-1.5 text-sm disabled:bg-slate-100"
                        />
                      </td>
                      <td className="py-2.5 px-3 text-right whitespace-nowrap">
                        <div className="inline-flex items-center gap-1.5">
                          <Button size="sm" variant="secondary" onClick={() => setScanRow(row)}>
                            <Camera className="h-3.5 w-3.5" /> Chụp / AI Scan
                          </Button>
                          {!locked && (
                            <Button
                              size="sm"
                              loading={submittingId === row.apartmentId}
                              onClick={() => handleSubmitRow(row)}
                            >
                              <Send className="h-3.5 w-3.5" /> Gửi chỉ số
                            </Button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
        {!loading && !error && filteredRows.length > 0 && (
          <Pagination
            page={paginatedRows.page}
            totalPages={paginatedRows.totalPages}
            totalElements={paginatedRows.totalElements}
            onPageChange={setPage}
          />
        )}
      </Card>

      <UtilityAiScanModal
        open={Boolean(scanRow)}
        onClose={() => setScanRow(null)}
        row={scanRow}
        utilityType={utilityType}
        billingYear={year}
        billingMonth={month}
        canConfirm={false}
        technicianMode
        onCompleted={load}
      />
    </div>
  );
}
