import { useCallback, useEffect, useMemo, useState } from 'react';
import { Download } from 'lucide-react';
import {
  Bar,
  BarChart,
  CartesianGrid,
  Legend,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { utilityApi } from '../../services/endpoints';
import { useToast } from '../../contexts/toast-context';
import { fileAdapter } from '../../platform';
import { extractApiError, formatCurrency } from '../../utils/formatters';
import { Badge, Button, Card, ErrorState, LoadingState, StatCard } from '../ui';
import { DataTable, Pagination } from '../data-table';
import { READING_STATUS_META, paginateRows } from './utility-constants';

export function UtilityReportPanel({ year, month, utilityType }) {
  const toast = useToast();
  const [report, setReport] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [exporting, setExporting] = useState(false);
  const [floorPage, setFloorPage] = useState(0);
  const [apartmentPage, setApartmentPage] = useState(0);

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      setReport(await utilityApi.report({ year, month, utilityType }));
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  }, [year, month, utilityType]);

  useEffect(() => {
    setFloorPage(0);
    setApartmentPage(0);
    load();
  }, [load]);

  const paginatedFloors = useMemo(
    () => paginateRows(report?.floorSummaries, floorPage),
    [report?.floorSummaries, floorPage],
  );
  const paginatedApartments = useMemo(
    () => paginateRows(report?.apartmentRows, apartmentPage),
    [report?.apartmentRows, apartmentPage],
  );

  const handleExportExcel = async () => {
    setExporting(true);
    try {
      const blob = await utilityApi.exportXlsx({ year, month, utilityType });
      const res = await fileAdapter.downloadBlobFile({
        blob,
        fileName: `bao-cao-chi-so-${utilityType.toLowerCase()}-${month}-${year}.xlsx`,
        contentType: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
        openPrompt: fileAdapter.isNativeFileHandler(),
      });
      toast.success(
        res?.mode === 'native' && res?.savedToDocuments
          ? `Đã lưu Excel vào ${res.savedLocation}`
          : 'Đã xuất báo cáo Excel',
      );
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setExporting(false);
    }
  };

  if (loading) return <LoadingState />;
  if (error) return <ErrorState message={error} onRetry={load} />;
  if (!report) return null;

  const unitLabel = utilityType === 'ELECTRICITY' ? 'kWh' : 'm³';

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h3 className="text-lg font-semibold text-ocean-text">
            Báo cáo tiêu thụ & Doanh thu Điện / Nước
          </h3>
          <p className="text-xs text-ocean-text/65">
            Kỳ {month}/{year} — tổng hợp theo căn hộ, tầng và so sánh 6 tháng
          </p>
        </div>
        <Button size="sm" onClick={handleExportExcel} loading={exporting}>
          <Download className="h-4 w-4" /> Xuất Excel (.xlsx)
        </Button>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <StatCard
          label="Tổng Điện tiêu thụ"
          value={`${Number(report.totalElectricityConsumption || 0).toLocaleString('vi-VN')} kWh`}
          tone="amber"
        />
        <StatCard
          label="Doanh thu Điện (ước/lập)"
          value={formatCurrency(report.totalElectricityAmount)}
          tone="blue"
        />
        <StatCard
          label="Tổng Nước tiêu thụ"
          value={`${Number(report.totalWaterConsumption || 0).toLocaleString('vi-VN')} m³`}
          tone="blue"
        />
        <StatCard
          label="Doanh thu Nước (ước/lập)"
          value={formatCurrency(report.totalWaterAmount)}
          tone="emerald"
        />
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card title="So sánh tiêu thụ 6 tháng gần nhất" subtitle="Điện (kWh) và Nước (m³)">
          {report.monthlyComparison?.length ? (
            <div className="h-72">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={report.monthlyComparison}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#d4f3f8" />
                  <XAxis dataKey="period" tick={{ fontSize: 12 }} />
                  <YAxis tick={{ fontSize: 12 }} />
                  <Tooltip />
                  <Legend />
                  <Bar
                    dataKey="electricityConsumption"
                    name="Điện (kWh)"
                    fill="#D97706"
                    radius={[4, 4, 0, 0]}
                  />
                  <Bar
                    dataKey="waterConsumption"
                    name="Nước (m³)"
                    fill="#0891b2"
                    radius={[4, 4, 0, 0]}
                  />
                </BarChart>
              </ResponsiveContainer>
            </div>
          ) : (
            <p className="text-sm text-ocean-text/60 py-6 text-center">Chưa có dữ liệu</p>
          )}
        </Card>

        <Card title={`Tổng hợp theo tầng (${utilityType === 'ELECTRICITY' ? 'Điện' : 'Nước'})`}>
          <DataTable
            data={paginatedFloors.items}
            rowKey="floorNumber"
            columns={[
              { key: 'floorNumber', title: 'Tầng', render: (f) => `Tầng ${f.floorNumber}` },
              { key: 'apartmentCount', title: 'Số căn' },
              {
                key: 'totalConsumption',
                title: `Tiêu thụ (${unitLabel})`,
                render: (f) => Number(f.totalConsumption || 0).toLocaleString('vi-VN'),
              },
              {
                key: 'totalAmount',
                title: 'Thành tiền',
                render: (f) => <strong>{formatCurrency(f.totalAmount)}</strong>,
              },
            ]}
          />
          <Pagination
            page={paginatedFloors.page}
            totalPages={paginatedFloors.totalPages}
            totalElements={paginatedFloors.totalElements}
            onPageChange={setFloorPage}
          />
        </Card>
      </div>

      <Card
        title={`Chi tiết tiêu thụ theo căn hộ (${utilityType === 'ELECTRICITY' ? 'Điện' : 'Nước'} ${month}/${year})`}
      >
        <DataTable
          data={paginatedApartments.items}
          rowKey="apartmentId"
          columns={[
            {
              key: 'apartmentCode',
              title: 'Căn hộ',
              render: (r) => <span className="font-semibold">{r.apartmentCode}</span>,
            },
            { key: 'floorNumber', title: 'Tầng' },
            { key: 'previousIndex', title: 'Chỉ số cũ', render: (r) => r.previousIndex ?? 0 },
            { key: 'currentIndex', title: 'Chỉ số mới', render: (r) => r.currentIndex ?? '—' },
            {
              key: 'consumption',
              title: `Tiêu thụ (${unitLabel})`,
              render: (r) => r.consumption ?? 0,
            },
            {
              key: 'calculatedTotalAmount',
              title: 'Thành tiền',
              render: (r) =>
                r.calculatedTotalAmount != null ? formatCurrency(r.calculatedTotalAmount) : '—',
            },
            {
              key: 'status',
              title: 'Trạng thái',
              render: (r) => {
                const m = READING_STATUS_META[r.status] || { label: r.status, variant: 'neutral' };
                return <Badge variant={m.variant}>{m.label}</Badge>;
              },
            },
          ]}
        />
        <Pagination
          page={paginatedApartments.page}
          totalPages={paginatedApartments.totalPages}
          totalElements={paginatedApartments.totalElements}
          onPageChange={setApartmentPage}
        />
      </Card>
    </div>
  );
}
