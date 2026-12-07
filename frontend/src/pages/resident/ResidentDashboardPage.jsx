import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Bell, Building2, CreditCard, FileText, MessageSquareWarning, Plus } from 'lucide-react';
import { dashboardApi } from '../../services/endpoints';
import { extractApiError, formatCurrency } from '../../utils/formatters';
import { Button, Card, ErrorState, LoadingState, StatCard } from '../../components/ui';

export function ResidentDashboardPage() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      setData(await dashboardApi.resident());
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
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Trang chủ Cư Dân</h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Căn hộ đang cư trú: <strong>{data.apartmentCodes?.join(', ') || 'Chưa liên kết'}</strong>
          </p>
        </div>
        <Link to="/resident/complaints/create">
          <Button>
            <Plus className="h-4 w-4" /> Gửi phản ánh
          </Button>
        </Link>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <StatCard
          label="Căn hộ của tôi"
          value={data.apartmentCodes?.join(', ') || '—'}
          icon={Building2}
          tone="blue"
        />
        <StatCard
          label="Hóa đơn chưa thanh toán"
          value={data.unpaidInvoicesCount}
          subtext={`Tổng nợ: ${formatCurrency(data.totalDebt)}`}
          icon={FileText}
          tone="rose"
        />
        <StatCard
          label="Phản ánh đang xử lý"
          value={data.activeComplaintsCount}
          icon={MessageSquareWarning}
          tone="amber"
        />
        <StatCard
          label="Thông báo chưa đọc"
          value={data.unreadNotificationsCount}
          icon={Bell}
          tone="emerald"
        />
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
        <Card title="Truy cập nhanh" subtitle="Các thao tác thường dùng cho cư dân">
          <div className="grid grid-cols-2 gap-3">
            <Link to="/resident/invoices" className="rounded-lg border border-ocean-border/15 p-4 hover:bg-ocean-surface transition-colors">
              <CreditCard className="h-5 w-5 text-ocean-primary mb-2" />
              <div className="font-semibold text-sm text-ocean-text">Thanh toán hóa đơn</div>
              <div className="text-xs text-ocean-text/65 mt-0.5">Xem chi tiết & chuyển khoản</div>
            </Link>
            <Link to="/resident/complaints/create" className="rounded-lg border border-ocean-border/15 p-4 hover:bg-ocean-surface transition-colors">
              <MessageSquareWarning className="h-5 w-5 text-semantic-warning mb-2" />
              <div className="font-semibold text-sm text-ocean-text">Gửi phản ánh mới</div>
              <div className="text-xs text-ocean-text/65 mt-0.5">Báo sự cố kỹ thuật, vệ sinh</div>
            </Link>
          </div>
        </Card>
      </div>
    </div>
  );
}
