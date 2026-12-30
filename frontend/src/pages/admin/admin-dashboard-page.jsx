import { useEffect, useState } from 'react';
import { Building2, CheckCircle2, Clock, CreditCard, Users, Wrench } from 'lucide-react';
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Legend,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { dashboardApi } from '../../services/endpoints';
import { extractApiError, formatCompactVnd, formatCurrency } from '../../utils/formatters';
import { Card, ErrorState, LoadingState, StatCard } from '../../components/ui';
import { DataTable } from '../../components/data-table';

const PIE_COLORS = ['#007d9c', '#164e63', '#0891b2', '#16A34A', '#D97706', '#DC2626'];

export function AdminDashboardPage() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await dashboardApi.admin();
      setData(res);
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
        <h1 className="text-2xl font-semibold text-ocean-text">Dashboard Ban Quản Lý</h1>
        <p className="text-sm text-ocean-text/65 mt-1">
          Tổng quan vận hành tòa nhà, phản ánh cư dân và tài chính
        </p>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        <Card className="p-4 border-l-4 border-l-emerald-500">
          <div className="text-xs font-semibold uppercase tracking-wide text-emerald-700">
            Khu căn hộ cư dân (Từ tầng 5 trở lên)
          </div>
          <div className="text-sm text-ocean-text mt-1">
            <strong>{data.residentialFloorsCount ?? 0}</strong> tầng cư dân ·{' '}
            <strong>{data.totalApartments}</strong> căn hộ · <strong>{data.totalResidents}</strong>{' '}
            cư dân
          </div>
        </Card>
        <Card className="p-4 border-l-4 border-l-amber-500">
          <div className="text-xs font-semibold uppercase tracking-wide text-amber-700">
            Khu thương mại & giải trí (Tầng 1–4)
          </div>
          <div className="text-sm text-ocean-text mt-1">
            <strong>{data.commercialFloorsCount ?? 0}</strong> tầng thương mại · Mô phỏng Smart HVAC
            AI: <strong>{data.hvacZoneLabel || 'Tầng 3 – Khu thương mại và giải trí'}</strong>
          </div>
        </Card>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <StatCard
          label="Tổng căn hộ"
          value={data.totalApartments}
          subtext={`Đang sử dụng: ${data.occupiedApartments} | Trống: ${data.emptyApartments} | Bảo trì: ${Math.max(0, (data.totalApartments || 0) - (data.occupiedApartments || 0) - (data.emptyApartments || 0))}`}
          icon={Building2}
          tone="blue"
        />
        <StatCard label="Tổng cư dân" value={data.totalResidents} icon={Users} tone="emerald" />
        <StatCard
          label="Phản ánh chờ / đang xử lý"
          value={`${data.pendingComplaints} / ${data.inProgressComplaints}`}
          subtext={`Hoàn thành: ${data.completedComplaints}`}
          icon={Wrench}
          tone="amber"
        />
        <StatCard
          label="Tổng doanh thu đã thu"
          value={formatCurrency(data.totalRevenue)}
          subtext={`Công nợ: ${formatCurrency(data.totalDebt)} (${data.totalInvoices} hóa đơn)`}
          icon={CreditCard}
          tone="rose"
        />
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card
          title="Doanh thu & Công nợ theo tháng"
          subtitle="So sánh tổng tiền hóa đơn và thực thu"
        >
          {data.monthlyRevenue?.length ? (
            <div className="h-72">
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
                    name="Tổng hóa đơn"
                    fill="#0891b2"
                    radius={[4, 4, 0, 0]}
                    isAnimationActive={false}
                  />
                  <Bar
                    dataKey="collectedAmount"
                    name="Đã thu"
                    fill="#007d9c"
                    radius={[4, 4, 0, 0]}
                    isAnimationActive={false}
                  />
                </BarChart>
              </ResponsiveContainer>
            </div>
          ) : (
            <p className="text-sm text-ocean-text/65 py-8 text-center">
              Chưa có dữ liệu hóa đơn theo tháng
            </p>
          )}
        </Card>

        <Card title="Phản ánh theo danh mục" subtitle="Phân bố số lượng phản ánh cư dân">
          {data.complaintsByCategory?.length ? (
            <div className="h-72">
              <ResponsiveContainer width="100%" height="100%">
                <PieChart>
                  <Pie
                    data={data.complaintsByCategory.map((item) => ({
                      ...item,
                      count: Number(item.count) || 0,
                    }))}
                    dataKey="count"
                    nameKey="categoryName"
                    cx="50%"
                    cy="48%"
                    outerRadius={74}
                    isAnimationActive={false}
                    label
                  >
                    {data.complaintsByCategory.map((_, i) => (
                      <Cell key={i} fill={PIE_COLORS[i % PIE_COLORS.length]} />
                    ))}
                  </Pie>
                  <Tooltip />
                  <Legend />
                </PieChart>
              </ResponsiveContainer>
            </div>
          ) : (
            <p className="text-sm text-ocean-text/65 py-8 text-center">Chưa có dữ liệu phản ánh</p>
          )}
        </Card>
      </div>

      <Card
        title="Hiệu suất nhân viên kỹ thuật"
        subtitle="Số lượng công việc đang phụ trách và đã hoàn thành"
      >
        <DataTable
          rowKey="technicianId"
          data={data.technicianPerformance || []}
          emptyTitle="Chưa có nhân viên kỹ thuật"
          columns={[
            { key: 'technicianName', title: 'Kỹ thuật viên' },
            { key: 'assignedCount', title: 'Tổng việc đang giao' },
            {
              key: 'inProgressCount',
              title: 'Đang xử lý',
              render: (r) => (
                <span className="inline-flex items-center gap-1 text-amber-800 font-medium">
                  <Clock className="h-3.5 w-3.5" /> {r.inProgressCount}
                </span>
              ),
            },
            {
              key: 'resolvedOrClosedCount',
              title: 'Đã hoàn thành',
              render: (r) => (
                <span className="inline-flex items-center gap-1 text-green-700 font-medium">
                  <CheckCircle2 className="h-3.5 w-3.5" /> {r.resolvedOrClosedCount}
                </span>
              ),
            },
          ]}
        />
      </Card>
    </div>
  );
}
