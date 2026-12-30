import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  AlertTriangle,
  BarChart3,
  CalendarClock,
  Camera,
  CheckCircle2,
  Droplets,
  Gauge,
  Receipt,
  Save,
  SlidersHorizontal,
  Sparkles,
  Zap,
} from 'lucide-react';
import { useAuth } from '../../contexts/auth-context';
import { useToast } from '../../contexts/toast-context';
import { usersApi, utilityApi } from '../../services/endpoints';
import { confirmAction } from '../../utils/swal';
import {
  extractApiError,
  formatCurrency,
  formatDate,
  formatDateTime,
} from '../../utils/formatters';
import {
  Badge,
  Button,
  Card,
  EmptyState,
  ErrorState,
  Input,
  LoadingState,
  Select,
  StatCard,
} from '../../components/ui';
import { Pagination } from '../../components/data-table';
import { Modal } from '../../components/modal';
import {
  PERIOD_STATUS_META,
  READING_STATUS_META,
  paginateRows,
} from '../../components/utility/utility-constants';
import { UtilityAiScanModal } from '../../components/utility/utility-ai-scan-modal';
import { UtilityPeriodModal } from '../../components/utility/utility-period-modal';
import { UtilityTariffPanel } from '../../components/utility/utility-tariff-panel';
import { UtilityReportPanel } from '../../components/utility/utility-report-panel';

const TABS = [
  { key: 'OVERVIEW', label: 'Tổng quan kỳ ghi', icon: Gauge },
  { key: 'READINGS', label: 'Ghi & Xác nhận chỉ số', icon: Sparkles },
  { key: 'TARIFFS', label: 'Biểu giá Điện / Nước', icon: SlidersHorizontal },
  { key: 'REPORT', label: 'Báo cáo & Xuất Excel', icon: BarChart3 },
];

export function UtilityReadingsPage() {
  const toast = useToast();
  const { hasAnyRole } = useAuth();
  const canManagePeriod = hasAnyRole(['ADMIN', 'MANAGER']);
  const canConfirm = hasAnyRole(['ADMIN', 'MANAGER', 'ACCOUNTANT']);
  const canGenerateInvoice = hasAnyRole(['ADMIN', 'ACCOUNTANT']);

  const now = new Date();
  const [activeTab, setActiveTab] = useState('READINGS');
  const [year, setYear] = useState(now.getFullYear());
  const [month, setMonth] = useState(now.getMonth() + 1);
  const [utilityType, setUtilityType] = useState('ELECTRICITY');
  const [floorFilter, setFloorFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [keyword, setKeyword] = useState('');
  const keywordRef = useRef('');
  keywordRef.current = keyword;

  const [overview, setOverview] = useState(null);
  const [rows, setRows] = useState([]);
  const [edits, setEdits] = useState({});
  const [staffOptions, setStaffOptions] = useState([]);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [billing, setBilling] = useState(false);
  const [confirmingId, setConfirmingId] = useState(null);
  const [error, setError] = useState('');

  const [scanModalRow, setScanModalRow] = useState(null);
  const [anomalyAnalysis, setAnomalyAnalysis] = useState(null);
  const [analyzingId, setAnalyzingId] = useState(null);
  const [periodModalOpen, setPeriodModalOpen] = useState(false);
  const [page, setPage] = useState(0);

  const handleAnalyzeAnomaly = async (row) => {
    if (!row?.readingId) return;
    setAnalyzingId(row.readingId);
    try {
      const res = await utilityApi.aiAnalyzeAnomaly(row.readingId);
      setAnomalyAnalysis(res);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setAnalyzingId(null);
    }
  };

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [overviewData, readingRows] = await Promise.all([
        utilityApi.overview({ year, month, utilityType }),
        utilityApi.periodReadings({
          year,
          month,
          utilityType,
          floorNumber: floorFilter ? Number(floorFilter) : undefined,
          status: statusFilter || undefined,
          keyword: keywordRef.current.trim() || undefined,
        }),
      ]);
      setOverview(overviewData || null);
      setRows(readingRows || []);
      const initialEdits = {};
      (readingRows || []).forEach((row) => {
        initialEdits[row.apartmentId] = {
          previousIndex: row.previousIndex ?? 0,
          currentIndex: row.currentIndex ?? '',
          note: row.note || '',
        };
      });
      setEdits(initialEdits);
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  }, [year, month, utilityType, floorFilter, statusFilter]);

  useEffect(() => {
    load();
  }, [load]);

  useEffect(() => {
    if (!canManagePeriod) return;
    usersApi
      .technicians()
      .then((list) => setStaffOptions(list || []))
      .catch(() => setStaffOptions([]));
  }, [canManagePeriod]);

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
  }, [year, month, utilityType, floorFilter, statusFilter, keyword]);

  const paginatedRows = useMemo(() => paginateRows(filteredRows, page), [filteredRows, page]);

  const availableFloors = useMemo(() => {
    const set = new Set();
    rows.forEach((r) => {
      if (r.floorNumber != null) set.add(r.floorNumber);
    });
    return Array.from(set).sort((a, b) => a - b);
  }, [rows]);

  const updateCell = (apartmentId, field, value) => {
    setEdits((prev) => ({
      ...prev,
      [apartmentId]: {
        ...(prev[apartmentId] || { previousIndex: 0, currentIndex: '', note: '' }),
        [field]: value,
      },
    }));
  };

  const handleSaveBatch = async () => {
    const readings = [];
    for (const row of rows) {
      if (row.status === 'BILLED') continue;
      const cell = edits[row.apartmentId];
      if (
        !cell ||
        cell.currentIndex === '' ||
        cell.currentIndex === null ||
        cell.currentIndex === undefined
      ) {
        continue;
      }
      const prevIdx = Number(cell.previousIndex || 0);
      const currIdx = Number(cell.currentIndex);
      if (Number.isNaN(prevIdx) || Number.isNaN(currIdx) || prevIdx < 0 || currIdx < 0) {
        toast.error(`Căn hộ ${row.apartmentCode}: Chỉ số không được âm`);
        return;
      }
      readings.push({
        apartmentId: row.apartmentId,
        previousIndex: prevIdx,
        currentIndex: currIdx,
        note: cell.note || null,
      });
    }

    if (readings.length === 0) {
      toast.info('Vui lòng nhập ít nhất một chỉ số mới trước khi lưu');
      return;
    }

    setSaving(true);
    try {
      await utilityApi.saveBatch({
        utilityType,
        billingMonth: Number(month),
        billingYear: Number(year),
        readings,
      });
      toast.success(
        `Đã lưu ${readings.length} chỉ số ${utilityType === 'ELECTRICITY' ? 'Điện' : 'Nước'} kỳ ${month}/${year}`,
      );
      await load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSaving(false);
    }
  };

  const handleQuickConfirm = async (row) => {
    const cell = edits[row.apartmentId];
    const currVal =
      cell?.currentIndex !== '' && cell?.currentIndex != null
        ? Number(cell.currentIndex)
        : row.currentIndex;
    const prevVal =
      cell?.previousIndex != null ? Number(cell.previousIndex) : (row.previousIndex ?? 0);
    if (currVal == null || Number.isNaN(Number(currVal))) {
      toast.error('Vui lòng nhập chỉ số mới trước khi xác nhận');
      return;
    }
    if (Number(currVal) < Number(prevVal)) {
      setScanModalRow(row);
      return;
    }
    setConfirmingId(row.apartmentId);
    try {
      let targetId = row.readingId;
      if (!targetId) {
        const saved = await utilityApi.saveBatch({
          utilityType,
          billingYear: Number(year),
          billingMonth: Number(month),
          readings: [
            {
              apartmentId: row.apartmentId,
              previousIndex: prevVal,
              currentIndex: Number(currVal),
              note: cell?.note || null,
            },
          ],
        });
        targetId = saved?.[0]?.readingId;
      }
      if (!targetId) {
        toast.error('Không tìm thấy mã bản ghi chỉ số để xác nhận');
        return;
      }
      await utilityApi.confirmReading(targetId, {
        previousIndex: prevVal,
        confirmedIndex: Number(currVal),
        note: cell?.note || row.note || null,
        resolveDecreaseAnomaly: false,
      });
      toast.success(`Đã xác nhận chỉ số căn hộ ${row.apartmentCode}`);
      await load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setConfirmingId(null);
    }
  };

  const handleGenerateInvoices = async () => {
    const ok = await confirmAction({
      title: `Lập hóa đơn Điện/Nước kỳ ${month}/${year}?`,
      text: 'Hệ thống sẽ tính tiền và lập hóa đơn cho các chỉ số đã xác nhận (CONFIRMED) chưa từng xuất hóa đơn trong kỳ.',
      confirmText: 'Lập hóa đơn',
    });
    if (!ok) return;

    setBilling(true);
    try {
      const res = await utilityApi.generateInvoices({
        billingMonth: Number(month),
        billingYear: Number(year),
      });
      toast.success(
        `Đã lập ${res?.createdCount ?? 0} hóa đơn (bỏ qua ${res?.skippedCount ?? 0} căn hộ chưa xác nhận hoặc đã xuất)`,
      );
      await load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setBilling(false);
    }
  };

  const unitLabel = utilityType === 'ELECTRICITY' ? 'kWh' : 'm³';
  const periodMeta = overview?.period
    ? PERIOD_STATUS_META[overview.period.status] || {
        label: overview.period.status,
        variant: 'neutral',
      }
    : null;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Chỉ số Điện / Nước hàng tháng</h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Nhận diện đồng hồ AI Vision, quản lý kỳ ghi, biểu giá bậc thang và tự động lập hóa đơn
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {canManagePeriod && (
            <Button variant="secondary" onClick={() => setPeriodModalOpen(true)}>
              <CalendarClock className="h-4 w-4" /> Cấu hình kỳ &amp; Danh sách căn hộ
            </Button>
          )}
          {activeTab === 'READINGS' && canGenerateInvoice && (
            <Button variant="secondary" onClick={handleGenerateInvoices} loading={billing}>
              <Receipt className="h-4 w-4" /> Lập hóa đơn kỳ {month}/{year}
            </Button>
          )}
          {activeTab === 'READINGS' && (
            <Button
              onClick={handleSaveBatch}
              loading={saving}
              disabled={loading || rows.length === 0}
            >
              <Save className="h-4 w-4" /> Lưu tất cả chỉ số đã nhập
            </Button>
          )}
        </div>
      </div>

      {/* Navigation tabs */}
      <div className="flex flex-wrap gap-2 border-b border-ocean-border/15 pb-3">
        {TABS.map((t) => {
          const Icon = t.icon;
          const active = activeTab === t.key;
          return (
            <button
              key={t.key}
              type="button"
              onClick={() => setActiveTab(t.key)}
              className={`inline-flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-medium transition-colors ${
                active
                  ? 'bg-ocean-primary text-white shadow-sm'
                  : 'bg-white text-ocean-text/75 border border-ocean-border/20 hover:bg-ocean-surface'
              }`}
            >
              <Icon className="h-4 w-4" />
              <span>{t.label}</span>
            </button>
          );
        })}
      </div>

      {/* Shared Period Filters for Overview/Readings/Report */}
      {activeTab !== 'TARIFFS' && (
        <Card>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-6 gap-3">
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
            {activeTab === 'READINGS' && (
              <>
                <Select
                  label="Tầng"
                  value={floorFilter}
                  onChange={(e) => setFloorFilter(e.target.value)}
                >
                  <option value="">Tất cả tầng</option>
                  {availableFloors.map((f) => (
                    <option key={f} value={f}>
                      Tầng {f}
                    </option>
                  ))}
                </Select>
                <Select
                  label="Trạng thái"
                  value={statusFilter}
                  onChange={(e) => setStatusFilter(e.target.value)}
                >
                  <option value="">Tất cả trạng thái</option>
                  {Object.entries(READING_STATUS_META).map(([k, v]) => (
                    <option key={k} value={k}>
                      {v.label}
                    </option>
                  ))}
                </Select>
                <Input
                  label="Tìm căn hộ"
                  placeholder="VD: A0101..."
                  value={keyword}
                  onChange={(e) => setKeyword(e.target.value)}
                />
              </>
            )}
          </div>
        </Card>
      )}

      {/* TAB: OVERVIEW */}
      {activeTab === 'OVERVIEW' &&
        (loading ? (
          <LoadingState />
        ) : error ? (
          <ErrorState message={error} onRetry={load} />
        ) : overview ? (
          <div className="space-y-6">
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-6 gap-4">
              <StatCard label="Tổng căn hộ" value={overview.totalApartments ?? 0} tone="blue" />
              <StatCard label="Đã ghi" value={overview.recordedCount ?? 0} tone="emerald" />
              <StatCard label="Chưa ghi" value={overview.notRecordedCount ?? 0} tone="slate" />
              <StatCard
                label="Chờ xác nhận"
                value={overview.pendingConfirmationCount ?? 0}
                tone="amber"
              />
              <StatCard label="Bất thường" value={overview.anomalyCount ?? 0} tone="rose" />
              <StatCard
                label="Tổng tiêu thụ"
                value={`${Number(overview.totalConsumption || 0).toLocaleString('vi-VN')} ${unitLabel}`}
                tone="blue"
              />
            </div>

            <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
              <Card
                title={`Kỳ ghi ${utilityType === 'ELECTRICITY' ? 'Điện' : 'Nước'} ${month}/${year}`}
                subtitle="Tiến độ thực hiện và phân công phụ trách"
              >
                {overview.period ? (
                  <div className="space-y-3 text-sm">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <span>Trạng thái kỳ:</span>
                      <Badge variant={periodMeta.variant}>{periodMeta.label}</Badge>
                    </div>
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <span className="text-ocean-text/65">Thời gian ghi:</span>
                      <strong>
                        {formatDate(overview.period.startDate)} →{' '}
                        {formatDate(overview.period.endDate)}
                      </strong>
                    </div>
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <span className="text-ocean-text/65">Nhắc ghi / Tự động khóa:</span>
                      <span>
                        {overview.period.reminderAt
                          ? formatDateTime(overview.period.reminderAt)
                          : '—'}{' '}
                        / {overview.period.lockAt ? formatDateTime(overview.period.lockAt) : '—'}
                      </span>
                    </div>
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <span className="text-ocean-text/65">Nhân sự phụ trách:</span>
                      <strong>{overview.period.assignedUserName || 'Chưa phân công'}</strong>
                    </div>
                    <div className="flex flex-wrap items-center justify-between gap-2 pt-2 border-t border-ocean-border/10">
                      <span className="text-ocean-text/65">Đã xác nhận / Đã xuất hóa đơn:</span>
                      <strong>
                        {overview.confirmedCount} xác nhận · {overview.billedCount} đã tính phí
                      </strong>
                    </div>
                  </div>
                ) : (
                  <div className="space-y-3 text-sm text-ocean-text/70">
                    <p>
                      Chưa cấu hình kỳ ghi riêng cho tháng {month}/{year}. Bạn có thể tạo danh sách
                      căn hộ tự động ngay.
                    </p>
                    {canManagePeriod && (
                      <Button size="sm" onClick={() => setPeriodModalOpen(true)}>
                        <CalendarClock className="h-4 w-4" /> Tạo kỳ ghi &amp; Sinh danh sách căn hộ
                      </Button>
                    )}
                  </div>
                )}
              </Card>

              <Card
                title="Biểu giá & Doanh thu ước tính"
                subtitle="Tính theo biểu giá hiệu lực trong kỳ"
              >
                {overview.activeTariff ? (
                  <div className="space-y-3 text-sm">
                    <div className="flex items-center justify-between gap-2">
                      <span className="text-ocean-text/65">Biểu giá đang áp dụng:</span>
                      <Badge variant="info">
                        {overview.activeTariff.code} — {overview.activeTariff.name}
                      </Badge>
                    </div>
                    <div className="flex items-center justify-between gap-2">
                      <span className="text-ocean-text/65">Phương pháp / VAT:</span>
                      <span>
                        <strong>
                          {overview.activeTariff.pricingMethod === 'TIERED'
                            ? 'Bậc thang'
                            : 'Đơn giá cố định'}
                        </strong>{' '}
                        · VAT {overview.activeTariff.vatPercent || 0}%
                      </span>
                    </div>
                    <div className="flex items-center justify-between gap-2">
                      <span className="text-ocean-text/65">Tổng tiền đã xác nhận / ước tính:</span>
                      <strong className="text-ocean-primary-strong text-base">
                        {formatCurrency(overview.totalEstimatedAmount || 0)}
                      </strong>
                    </div>
                    <div className="pt-2 flex gap-2">
                      <Button size="sm" variant="secondary" onClick={() => setActiveTab('TARIFFS')}>
                        Quản lý biểu giá
                      </Button>
                      <Button size="sm" onClick={() => setActiveTab('READINGS')}>
                        Mở bảng ghi chỉ số
                      </Button>
                    </div>
                  </div>
                ) : (
                  <div className="space-y-3 text-sm text-amber-800 bg-amber-50 rounded-lg p-3 border border-amber-200">
                    <p>
                      Chưa có biểu giá chính thức hiệu lực cho loại dịch vụ này trong kỳ {month}/
                      {year}. Quản trị viên hoặc Kế toán cần cấu hình biểu giá trước khi tính tiền.
                    </p>
                    <Button size="sm" onClick={() => setActiveTab('TARIFFS')}>
                      Cấu hình biểu giá ngay
                    </Button>
                  </div>
                )}
              </Card>
            </div>
          </div>
        ) : null)}

      {/* TAB: READINGS */}
      {activeTab === 'READINGS' && (
        <Card>
          {loading ? (
            <LoadingState />
          ) : error ? (
            <ErrorState message={error} onRetry={load} />
          ) : filteredRows.length === 0 ? (
            <EmptyState title="Không có căn hộ phù hợp" />
          ) : (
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
                  {paginatedRows.items.map((row) => {
                    const cell = edits[row.apartmentId] || {
                      previousIndex: 0,
                      currentIndex: '',
                      note: '',
                    };
                    const hasCurr =
                      cell.currentIndex !== '' &&
                      cell.currentIndex !== null &&
                      cell.currentIndex !== undefined;
                    const diff = hasCurr
                      ? Number(cell.currentIndex) - Number(cell.previousIndex || 0)
                      : null;
                    const invalidDecrease = diff !== null && diff < 0;
                    const statusMeta = READING_STATUS_META[row.status] || {
                      label: row.status || 'Chưa ghi',
                      variant: 'neutral',
                    };
                    const lockedRow =
                      row.status === 'BILLED' ||
                      overview?.period?.status === 'LOCKED' ||
                      overview?.period?.status === 'CLOSED';

                    return (
                      <tr key={row.apartmentId} className="hover:bg-ocean-surface/50 align-top">
                        <td className="py-2.5 px-3 font-semibold text-ocean-text">
                          <div className="flex items-center gap-1.5">
                            {utilityType === 'ELECTRICITY' ? (
                              <Zap className="h-3.5 w-3.5 text-amber-500 shrink-0" />
                            ) : (
                              <Droplets className="h-3.5 w-3.5 text-sky-500 shrink-0" />
                            )}
                            <span>{row.apartmentCode}</span>
                          </div>
                          <div className="text-[11px] font-normal text-ocean-text/55 whitespace-nowrap">
                            {row.buildingName ? `${row.buildingName} · ` : ''}Tầng {row.floorNumber}
                          </div>
                        </td>

                        <td className="py-2.5 px-3 w-32">
                          <input
                            type="number"
                            step="0.01"
                            min="0"
                            disabled={lockedRow}
                            value={cell.previousIndex}
                            onChange={(e) =>
                              updateCell(row.apartmentId, 'previousIndex', e.target.value)
                            }
                            className="w-full rounded-lg border border-ocean-border/25 px-2.5 py-1.5 text-sm disabled:bg-slate-100"
                          />
                        </td>

                        <td className="py-2.5 px-3 w-36">
                          <input
                            type="number"
                            step="0.01"
                            min="0"
                            disabled={lockedRow}
                            placeholder="Nhập chỉ số"
                            value={cell.currentIndex}
                            onChange={(e) =>
                              updateCell(row.apartmentId, 'currentIndex', e.target.value)
                            }
                            className={`w-full rounded-lg border px-2.5 py-1.5 text-sm disabled:bg-slate-100 ${
                              invalidDecrease
                                ? 'border-semantic-danger bg-red-50'
                                : 'border-ocean-border/25'
                            }`}
                          />
                        </td>

                        <td className="py-2.5 px-3 min-w-[130px]">
                          {diff === null ? (
                            <span className="text-ocean-text/45">—</span>
                          ) : invalidDecrease ? (
                            <Badge variant="danger">Giảm chỉ số ({diff.toFixed(2)})</Badge>
                          ) : (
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
                          )}
                        </td>

                        <td className="py-2.5 px-3 min-w-[165px] space-y-1">
                          <div className="flex flex-wrap items-center gap-1">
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
                              {row.aiConfidence != null
                                ? `(${Math.round(Number(row.aiConfidence) * 100)}%)`
                                : ''}
                            </div>
                          )}
                          {row.anomalyReason && (
                            <div
                              className="text-[11px] text-red-700 max-w-[200px] truncate"
                              title={row.anomalyReason}
                            >
                              {row.anomalyReason}
                            </div>
                          )}
                          {row.confirmedAt && (
                            <div className="text-[11px] text-ocean-text/50">
                              XN: {formatDateTime(row.confirmedAt)}
                            </div>
                          )}
                        </td>

                        <td className="py-2.5 px-3">
                          <input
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
                          <div className="inline-flex items-center gap-1.5">
                            {row.readingId && (row.anomalyFlag || row.status === 'ANOMALY') && (
                              <Button
                                size="sm"
                                variant="danger"
                                loading={analyzingId === row.readingId}
                                onClick={() => handleAnalyzeAnomaly(row)}
                                title="Dùng AI phân tích nguyên nhân tiêu thụ bất thường"
                              >
                                <Sparkles className="h-3.5 w-3.5" /> Phân tích AI
                              </Button>
                            )}
                            <Button
                              size="sm"
                              variant="secondary"
                              onClick={() => setScanModalRow(row)}
                              title="Tải ảnh & Nhận diện AI / Chi tiết"
                            >
                              <Camera className="h-3.5 w-3.5" /> AI / Ảnh
                            </Button>
                            {canConfirm &&
                              row.status !== 'BILLED' &&
                              row.status !== 'CONFIRMED' && (
                                <Button
                                  size="sm"
                                  loading={confirmingId === row.apartmentId}
                                  disabled={diff === null}
                                  onClick={() => handleQuickConfirm(row)}
                                >
                                  <CheckCircle2 className="h-3.5 w-3.5" /> Xác nhận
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
      )}

      {/* TAB: TARIFFS */}
      {activeTab === 'TARIFFS' && <UtilityTariffPanel onTariffChanged={load} />}

      {/* TAB: REPORT */}
      {activeTab === 'REPORT' && (
        <UtilityReportPanel year={year} month={month} utilityType={utilityType} />
      )}

      <UtilityAiScanModal
        open={Boolean(scanModalRow)}
        onClose={() => setScanModalRow(null)}
        row={scanModalRow}
        utilityType={utilityType}
        billingYear={year}
        billingMonth={month}
        canConfirm={canConfirm}
        onCompleted={load}
      />

      {canManagePeriod && (
        <UtilityPeriodModal
          open={periodModalOpen}
          onClose={() => setPeriodModalOpen(false)}
          utilityType={utilityType}
          billingYear={year}
          billingMonth={month}
          existingPeriod={overview?.period || null}
          staffOptions={staffOptions}
          onSaved={load}
        />
      )}

      <Modal
        open={Boolean(anomalyAnalysis)}
        onClose={() => setAnomalyAnalysis(null)}
        maxWidth="max-w-xl"
        title={
          anomalyAnalysis
            ? `Phân tích AI bất thường — ${anomalyAnalysis.apartmentCode} (${anomalyAnalysis.billingPeriod})`
            : 'Phân tích AI bất thường'
        }
      >
        {anomalyAnalysis && (
          <div className="space-y-4 text-sm">
            <div className="flex flex-wrap items-center gap-2">
              <Badge
                variant={
                  anomalyAnalysis.severity === 'HIGH'
                    ? 'danger'
                    : anomalyAnalysis.severity === 'MEDIUM'
                      ? 'warning'
                      : 'neutral'
                }
              >
                Mức độ: {anomalyAnalysis.severity}
              </Badge>
              <Badge variant={anomalyAnalysis.sourceEngine === 'GEMINI' ? 'info' : 'neutral'}>
                {anomalyAnalysis.sourceEngine === 'GEMINI' ? 'Gemini AI' : 'Rule-based Fallback'}
              </Badge>
            </div>

            <div className="grid grid-cols-3 gap-3 rounded-lg bg-ocean-surface p-3 text-xs">
              <div>
                <div className="text-ocean-text/60">Tiêu thụ kỳ này</div>
                <div className="font-bold text-ocean-text text-sm">
                  {anomalyAnalysis.currentConsumption}{' '}
                  {anomalyAnalysis.utilityType === 'ELECTRICITY' ? 'kWh' : 'm³'}
                </div>
              </div>
              <div>
                <div className="text-ocean-text/60">TB 6 kỳ trước</div>
                <div className="font-bold text-ocean-text text-sm">
                  {anomalyAnalysis.averageConsumption}{' '}
                  {anomalyAnalysis.utilityType === 'ELECTRICITY' ? 'kWh' : 'm³'}
                </div>
              </div>
              <div>
                <div className="text-ocean-text/60">Tỷ lệ tăng</div>
                <div className="font-bold text-red-700 text-sm">{anomalyAnalysis.spikeRatio}x</div>
              </div>
            </div>

            <div>
              <div className="font-semibold text-ocean-text mb-1">Đánh giá tổng quan</div>
              <p className="text-ocean-text/80">{anomalyAnalysis.summary}</p>
            </div>

            {anomalyAnalysis.possibleCauses?.length > 0 && (
              <div>
                <div className="font-semibold text-ocean-text mb-1">Nguyên nhân có thể</div>
                <ul className="list-disc pl-5 space-y-1 text-ocean-text/80">
                  {anomalyAnalysis.possibleCauses.map((cause, idx) => (
                    <li key={idx}>{cause}</li>
                  ))}
                </ul>
              </div>
            )}

            <div className="rounded-lg border border-amber-200 bg-amber-50 p-3">
              <div className="font-semibold text-amber-900 text-xs uppercase mb-1">
                Khuyến nghị xử lý
              </div>
              <p className="text-amber-950">{anomalyAnalysis.recommendation}</p>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
}
