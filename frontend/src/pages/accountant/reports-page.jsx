import { useEffect, useState } from 'react';
import { Download } from 'lucide-react';
import { dashboardApi } from '../../services/endpoints';
import { useToast } from '../../contexts/toast-context';
import { extractApiError, formatCurrency } from '../../utils/formatters';
import { Button, Card, ErrorState, LoadingState, StatCard } from '../../components/ui';
import { DataTable } from '../../components/data-table';

export function ReportsPage() {
  const toast = useToast();
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      setData(await dashboardApi.financialReport());
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const handleExportCsv = async () => {
    try {
      const blob = await dashboardApi.exportInvoicesCsv();
      const url = window.URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = 'bao-cao-hoa-don.csv';
      a.click();
      window.URL.revokeObjectURL(url);
      toast.success('Đã xuất báo cáo CSV');
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  if (loading) return <LoadingState />;
  if (error) return <ErrorState message={error} onRetry={load} />;
  if (!data) return null;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Báo cáo tài chính</h1>
          <p className="text-sm text-ocean-text/65 mt-1">Tổng hợp doanh thu, công nợ và xuất dữ liệu hóa đơn</p>
        </div>
        <Button onClick={handleExportCsv}>
          <Download className="h-4 w-4" /> Xuất CSV hóa đơn
        </Button>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <StatCard label="Tổng tiền hóa đơn" value={formatCurrency(data.totalBilled)} tone="blue" />
        <StatCard label="Tổng đã thu" value={formatCurrency(data.totalCollected)} tone="emerald" />
        <StatCard label="Tổng công nợ" value={formatCurrency(data.totalDebt)} tone="rose" />
      </div>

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
    </div>
  );
}
