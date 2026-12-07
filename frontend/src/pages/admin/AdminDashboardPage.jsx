import { useEffect, useState } from 'react';
import { Building2, CheckCircle2, Clock, CreditCard, FileText, Users, Wrench } from 'lucide-react';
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
import { extractApiError, formatCurrency } from '../../utils/formatters';
import { Card, ErrorState, LoadingState, StatCard } from '../../components/ui';
import { DataTable } from '../../components/DataTable';

const PIE_COLORS = ['#2563eb', '#0ea5e9', '#10b981', '#f59e0b', '#ef4444', '#6366f1'];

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
        <h1 className="text-2xl font-bold text-slate-900">Dashboard Ban Quản Lý</h1>
        <p className="text-sm text-slate-500 mt-1">Tổng quan vận hành tòa nhà, phản ánh cư dân và tài chính</p>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <StatCard
          label="Tổng căn hộ"
          value={data.totalApartments}
          subtext={`Đang sử dụng: ${data.occupiedApartments} | Trống: ${data.emptyApartments}`}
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
        <Card title="Doanh thu & Công nợ theo tháng" subtitle="So sánh tổng tiền hóa đơn và thực thu">
          {data.monthlyRevenue?.length ? (
            <div className="h-72">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={data.monthlyRevenue}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                  <XAxis dataKey="period" tick={{ fontSize: 12 }} />
                  <YAxis tick={{ fontSize: 12 }} />
                  <Tooltip formatter={(v) => formatCurrency(v)} />
                  <Legend />
                  <Bar dataKey="billedAmount" name="Tổng hóa đơn" fill="#93c5fd" radius={[4, 4, 0, 0]} />
                  <Bar dataKey="collectedAmount" name="Đã thu" fill="#2563eb" radius={[4, 4, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </div>
          ) : (
            <p className="text-sm text-slate-500 py-8 text-center">Chưa có dữ liệu hóa đơn theo tháng</p>
          )}
        </Card>

        <Card title="Phản ánh theo danh mục" subtitle="Phân bố số lượng phản ánh cư dân">
          {data.complaintsByCategory?.length ? (
            <div className="h-72">
              <ResponsiveContainer width="100%" height="100%">
                <PieChart>
                  <Pie
                    data={data.complaintsByCategory}
                    dataKey="count"
                    nameKey="categoryName"
                    cx="50%"
                    cy="50%"
                    outerRadius={95}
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
            <p className="text-sm text-slate-500 py-8 text-center">Chưa có dữ liệu phản ánh</p>
          )}
        </Card>
      </div>

      <Card title="Hiệu suất nhân viên kỹ thuật" subtitle="Số lượng công việc đang phụ trách và đã hoàn thành">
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
                <span className="inline-flex items-center gap-1 text-amber-700 font-medium">
                  <Clock className="h-3.5 w-3.5" /> {r.inProgressCount}
                </span>
              ),
            },
            {
              key: 'resolvedOrClosedCount',
              title: 'Đã hoàn thành',
              render: (r) => (
                <span className="inline-flex items-center gap-1 text-emerald-700 font-medium">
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
