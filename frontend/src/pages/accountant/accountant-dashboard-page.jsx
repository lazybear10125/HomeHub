import { useEffect, useState } from 'react';
import { AlertTriangle, CheckCircle2, Clock, CreditCard, FileText } from 'lucide-react';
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
import { dashboardApi } from '../../services/endpoints';
import { extractApiError, formatCompactVnd, formatCurrency } from '../../utils/formatters';
import { Card, ErrorState, LoadingState, StatCard } from '../../components/ui';

export function AccountantDashboardPage() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      setData(await dashboardApi.accountant());
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  if (loading) return <LoadingState />;
  if (error) return <ErrorState message={error} onRetry={load} />;
  if (!data) return null;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold text-ocean-text">Dashboard Kế Toán</h1>
        <p className="text-sm text-ocean-text/65 mt-1">
          Theo dõi doanh thu, công nợ, hóa đơn quá hạn và giao dịch chờ đối soát
        </p>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
        <StatCard label="Tổng hóa đơn" value={data.totalInvoices} icon={FileText} tone="blue" />
        <StatCard
          label="Tổng tiền cần thu"
          value={formatCurrency(data.totalBilled)}
          icon={CreditCard}
          tone="slate"
        />
        <StatCard
          label="Tổng tiền đã thu"
          value={formatCurrency(data.totalCollected)}
          icon={CheckCircle2}
          tone="emerald"
        />
        <StatCard
          label="Tổng công nợ"
          value={formatCurrency(data.totalDebt)}
          icon={AlertTriangle}
          tone="rose"
        />
        <StatCard
          label="Hóa đơn quá hạn"
          value={data.overdueInvoices}
          icon={AlertTriangle}
          tone="amber"
        />
        <StatCard
          label="Thanh toán chờ xác nhận"
          value={data.pendingPayments}
          icon={Clock}
          tone="blue"
        />
      </div>

      <Card title="Biểu đồ doanh thu theo tháng">
        {data.monthlyRevenue?.length ? (
          <div className="h-80">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart
                data={data.monthlyRevenue}
                margin={{ top: 8, right: 12, left: 4, bottom: 0 }}
              >
                <CartesianGrid strokeDasharray="3 3" stroke="#d4f3f8" />
                <XAxis dataKey="period" tick={{ fontSize: 12 }} />
                <YAxis width={64} tick={{ fontSize: 12 }} tickFormatter={formatCompactVnd} />
                <Tooltip formatter={(v) => formatCurrency(v)} />
                <Legend />
                <Bar
                  dataKey="billedAmount"
                  name="Cần thu"
                  fill="#0891b2"
                  radius={[4, 4, 0, 0]}
                  isAnimationActive={false}
                />
                <Bar
                  dataKey="collectedAmount"
                  name="Đã thu"
                  fill="#16A34A"
                  radius={[4, 4, 0, 0]}
                  isAnimationActive={false}
                />
              </BarChart>
            </ResponsiveContainer>
          </div>
        ) : (
          <p className="text-sm text-ocean-text/65 py-8 text-center">Chưa có dữ liệu doanh thu</p>
        )}
      </Card>
    </div>
  );
}
