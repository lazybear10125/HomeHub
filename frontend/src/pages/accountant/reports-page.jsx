import { useEffect, useState } from 'react';
import { Download, FileSpreadsheet } from 'lucide-react';
import { dashboardApi } from '../../services/endpoints';
import { useToast } from '../../contexts/toast-context';
import { useDebounce } from '../../hooks/use-debounce';
import { fileAdapter } from '../../platform';
import { extractApiError, formatCurrency } from '../../utils/formatters';
import { Badge, Button, Card, ErrorState, Input, LoadingState, Select, StatCard } from '../../components/ui';
import { DataTable } from '../../components/data-table';

const CATEGORY_LABELS = {
  MANAGEMENT: 'Phí quản lý',
  MOTORBIKE_PARKING: 'Gửi xe máy',
  CAR_PARKING: 'Gửi ô tô',
  ELECTRICITY: 'Tiền điện',
  WATER: 'Tiền nước',
  OTHER: 'Dịch vụ / Khác',
};

export function ReportsPage() {
  const toast = useToast();
  const [data, setData] = useState(null);
  const [year, setYear] = useState('');
  const [month, setMonth] = useState('');
  const debouncedYear = useDebounce(year, 350);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const buildParams = (targetYear = year) => ({
    year: targetYear ? Number(targetYear) : undefined,
    month: month ? Number(month) : undefined,
  });

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      setData(await dashboardApi.financialReport(buildParams(debouncedYear)));
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, [debouncedYear, month]);

  const triggerDownload = async (blob, filename, contentType) => {
    const result = await fileAdapter.downloadBlobFile({
      blob,
      fileName: filename,
      contentType,
      openPrompt: fileAdapter.isNativeFileHandler(),
    });
    return result;
  };

  const handleExportCsv = async () => {
    try {
      const blob = await dashboardApi.exportInvoicesCsv(buildParams());
      const res = await triggerDownload(blob, 'bao-cao-hoa-don.csv', 'text/csv');
      toast.success(
        res?.mode === 'native' && res?.savedToDocuments
          ? `Đã lưu CSV vào ${res.savedLocation}`
          : 'Đã xuất báo cáo CSV'
      );
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const handleExportXlsx = async () => {
    try {
      const blob = await dashboardApi.exportInvoicesXlsx(buildParams());
      const res = await triggerDownload(
        blob,
        'bao-cao-hoa-don.xlsx',
        'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'
      );
      toast.success(
        res?.mode === 'native' && res?.savedToDocuments
          ? `Đã lưu Excel vào ${res.savedLocation}`
          : 'Đã xuất báo cáo Excel (.xlsx)'
      );
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  if (loading && !data) return <LoadingState />;
  if (error) return <ErrorState message={error} onRetry={load} />;
  if (!data) return null;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Báo cáo tài chính</h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Tổng hợp doanh thu, công nợ theo căn hộ, cơ cấu loại phí và xuất CSV / Excel
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <Select value={month} onChange={(e) => setMonth(e.target.value)} className="w-36">
            <option value="">Tất cả tháng</option>
            {Array.from({ length: 12 }, (_, i) => i + 1).map((m) => (
              <option key={m} value={m}>Tháng {m}</option>
            ))}
          </Select>
          <Input
            type="number"
            placeholder="Năm (tất cả)"
            min={2020}
            max={2100}
            value={year}
            onChange={(e) => setYear(e.target.value)}
            className="w-36"
          />
          <Button variant="secondary" onClick={handleExportCsv}>
            <Download className="h-4 w-4" /> Xuất CSV
          </Button>
          <Button onClick={handleExportXlsx}>
            <FileSpreadsheet className="h-4 w-4" /> Xuất Excel (.xlsx)
          </Button>
        </div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-4 gap-4">
        <StatCard label="Tổng số hóa đơn" value={data.totalInvoices} tone="blue" />
        <StatCard label="Tổng tiền hóa đơn" value={formatCurrency(data.totalBilled)} tone="blue" />
        <StatCard label="Tổng đã thu" value={formatCurrency(data.totalCollected)} tone="emerald" />
        <StatCard label="Tổng công nợ" value={formatCurrency(data.totalDebt)} tone="rose" />
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card title="Bảng tổng hợp theo kỳ">
          <DataTable
            rowKey="period"
            data={data.monthlyRevenue || []}
            columns={[
              { key: 'period', title: 'Kỳ thanh toán', render: (r) => <strong>{r.period}</strong> },
              { key: 'billedAmount', title: 'Tổng cần thu', render: (r) => formatCurrency(r.billedAmount) },
              { key: 'collectedAmount', title: 'Đã thu', render: (r) => formatCurrency(r.collectedAmount) },
              {
                key: 'debt',
                title: 'Còn lại',
                render: (r) => formatCurrency(Number(r.billedAmount) - Number(r.collectedAmount)),
              },
            ]}
          />
        </Card>

        <Card title="Doanh thu theo loại phí">
          <DataTable
            rowKey="category"
            data={data.feeCategoryBreakdown || []}
            columns={[
              { key: 'category', title: 'Nhóm phí', render: (f) => <strong>{CATEGORY_LABELS[f.category] || f.category}</strong> },
              { key: 'itemCount', title: 'Số dòng' },
              { key: 'billedAmount', title: 'Tổng phát sinh', render: (f) => formatCurrency(f.billedAmount) },
            ]}
          />
        </Card>
      </div>

      <Card title="Công nợ theo từng căn hộ">
        <DataTable
          rowKey="apartmentId"
          data={data.apartmentDebts || []}
          columns={[
            { key: 'apartmentCode', title: 'Căn hộ', render: (d) => <strong>{d.apartmentCode}</strong> },
            { key: 'totalBilled', title: 'Tổng phát sinh', render: (d) => formatCurrency(d.totalBilled) },
            { key: 'totalPaid', title: 'Đã thanh toán', render: (d) => formatCurrency(d.totalPaid) },
            {
              key: 'remainingDebt',
              title: 'Còn nợ',
              render: (d) => (
                <span className={Number(d.remainingDebt) > 0 ? 'text-semantic-danger font-semibold' : 'text-semantic-success'}>
                  {formatCurrency(d.remainingDebt)}
                </span>
              ),
            },
            {
              key: 'overdueCount',
              title: 'Quá hạn',
              render: (d) =>
                d.overdueCount > 0 ? <Badge variant="danger">{d.overdueCount} HĐ</Badge> : <Badge variant="success">Không</Badge>,
            },
          ]}
        />
      </Card>
    </div>
  );
}
