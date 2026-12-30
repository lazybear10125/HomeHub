import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Bell,
  Bot,
  Building2,
  ClipboardCheck,
  CreditCard,
  FileText,
  Home,
  KeyRound,
  MessageSquareWarning,
  Plus,
  Users,
} from 'lucide-react';
import { dashboardApi, residencyApi } from '../../services/endpoints';
import { extractApiError, formatCurrency } from '../../utils/formatters';
import { buttonVariants, Card, ErrorState, LoadingState, StatCard } from '../../components/ui';

export function ResidentDashboardPage() {
  const [data, setData] = useState(null);
  const [requests, setRequests] = useState([]);
  const [invitations, setInvitations] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const [dash, myReqs, myInvs] = await Promise.all([
        dashboardApi.resident(),
        residencyApi.myRequests().catch(() => []),
        residencyApi.myInvitations().catch(() => []),
      ]);
      setData(dash);
      setRequests(myReqs || []);
      setInvitations(myInvs || []);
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

  const hasVerifiedApartments = (data.apartmentCodes?.length || 0) > 0;
  const pendingRequestsCount = requests.filter((r) => r.status === 'PENDING').length;
  const incomingInvitesCount = invitations.filter(
    (inv) => inv.incomingForCurrentUser && inv.status === 'PENDING',
  ).length;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Trang chủ Cư Dân</h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Căn hộ đã xác minh:{' '}
            <strong>{data.apartmentCodes?.join(', ') || 'Chưa liên kết'}</strong>
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Link
            to="/resident/apartment"
            className={buttonVariants({ variant: hasVerifiedApartments ? 'secondary' : 'primary' })}
          >
            <Building2 className="h-4 w-4" />
            {hasVerifiedApartments ? 'Quản lý căn hộ' : 'Khai báo căn hộ'}
          </Link>
          {hasVerifiedApartments && (
            <>
              <Link
                to="/resident/complaints/ai-assistant"
                className={buttonVariants({ variant: 'secondary' })}
              >
                <Bot className="h-4 w-4" /> Chat với HomeHub AI
              </Link>
              <Link to="/resident/complaints/create" className={buttonVariants()}>
                <Plus className="h-4 w-4" /> Gửi phản ánh
              </Link>
            </>
          )}
        </div>
      </div>

      {!hasVerifiedApartments && (
        <Card
          title="Hoàn tất khai báo quan hệ căn hộ"
          subtitle="Tài khoản của bạn chưa có căn hộ nào được Ban quản lý xác minh. Vui lòng chọn vai trò phù hợp để gửi hồ sơ."
          action={
            <Link to="/resident/apartment" className={buttonVariants({ size: 'sm' })}>
              Bắt đầu khai báo
            </Link>
          }
        >
          <div className="grid grid-cols-1 md:grid-cols-3 gap-4 text-sm">
            <Link
              to="/resident/apartment?type=OWNERSHIP"
              className="rounded-xl border border-ocean-border/15 bg-ocean-surface/40 p-4 hover:border-ocean-primary/40 hover:bg-ocean-surface transition-colors"
            >
              <Home className="h-5 w-5 text-ocean-primary mb-2" />
              <div className="font-semibold text-ocean-text">Tôi là chủ sở hữu căn hộ</div>
              <p className="text-xs text-ocean-text/70 mt-1">
                Khai báo một hoặc nhiều căn hộ sở hữu kèm hợp đồng mua bán / giấy chứng nhận.
              </p>
            </Link>

            <Link
              to="/resident/apartment?type=TENANCY"
              className="rounded-xl border border-ocean-border/15 bg-ocean-surface/40 p-4 hover:border-ocean-primary/40 hover:bg-ocean-surface transition-colors"
            >
              <KeyRound className="h-5 w-5 text-ocean-accent mb-2" />
              <div className="font-semibold text-ocean-text">Tôi là người thuê căn hộ</div>
              <p className="text-xs text-ocean-text/70 mt-1">
                Khai báo thông tin bên cho thuê, thời hạn và tải lên hợp đồng thuê căn hộ.
              </p>
            </Link>

            <Link
              to="/resident/apartment?type=FAMILY_MEMBER"
              className="rounded-xl border border-ocean-border/15 bg-ocean-surface/40 p-4 hover:border-ocean-primary/40 hover:bg-ocean-surface transition-colors"
            >
              <Users className="h-5 w-5 text-semantic-success mb-2" />
              <div className="font-semibold text-ocean-text">Thành viên gia đình</div>
              <p className="text-xs text-ocean-text/70 mt-1">
                Xác nhận lời mời từ chủ hộ hoặc gửi hồ sơ cư trú chờ Ban quản lý duyệt.
              </p>
            </Link>
          </div>
          {(pendingRequestsCount > 0 || incomingInvitesCount > 0) && (
            <div className="mt-4 flex flex-wrap gap-4 text-xs text-ocean-text/80 border-t border-ocean-border/10 pt-3">
              {pendingRequestsCount > 0 && (
                <span className="inline-flex items-center gap-1.5">
                  <ClipboardCheck className="h-4 w-4 text-semantic-warning" />
                  Đang có <strong>{pendingRequestsCount}</strong> yêu cầu chờ Ban quản lý xác minh.
                </span>
              )}
              {incomingInvitesCount > 0 && (
                <span className="inline-flex items-center gap-1.5">
                  <Users className="h-4 w-4 text-ocean-primary" />
                  Bạn có <strong>{incomingInvitesCount}</strong> lời mời tham gia căn hộ đang chờ
                  xác nhận.
                </span>
              )}
            </div>
          )}
        </Card>
      )}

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
            <Link
              to="/resident/apartment"
              className="rounded-lg border border-ocean-border/15 p-4 hover:bg-ocean-surface transition-colors"
            >
              <Building2 className="h-5 w-5 text-ocean-primary mb-2" />
              <div className="font-semibold text-sm text-ocean-text">Căn hộ & Hồ sơ</div>
              <div className="text-xs text-ocean-text/65 mt-0.5">Sở hữu, thuê, thành viên</div>
            </Link>
            <Link
              to="/resident/invoices"
              className="rounded-lg border border-ocean-border/15 p-4 hover:bg-ocean-surface transition-colors"
            >
              <CreditCard className="h-5 w-5 text-ocean-primary mb-2" />
              <div className="font-semibold text-sm text-ocean-text">Thanh toán hóa đơn</div>
              <div className="text-xs text-ocean-text/65 mt-0.5">Xem chi tiết & chuyển khoản</div>
            </Link>
            <Link
              to="/resident/complaints/create"
              className="rounded-lg border border-ocean-border/15 p-4 hover:bg-ocean-surface transition-colors"
            >
              <MessageSquareWarning className="h-5 w-5 text-semantic-warning mb-2" />
              <div className="font-semibold text-sm text-ocean-text">Gửi phản ánh mới</div>
              <div className="text-xs text-ocean-text/65 mt-0.5">Báo sự cố bằng biểu mẫu</div>
            </Link>
            <Link
              to="/resident/complaints/ai-assistant"
              className="rounded-lg border border-ocean-border/15 p-4 hover:bg-ocean-surface transition-colors"
            >
              <Bot className="h-5 w-5 text-ocean-primary mb-2" />
              <div className="font-semibold text-sm text-ocean-text">Gửi phản ánh bằng AI</div>
              <div className="text-xs text-ocean-text/65 mt-0.5">Mô tả tự nhiên với HomeHub AI</div>
            </Link>
            <Link
              to="/resident/notifications"
              className="rounded-lg border border-ocean-border/15 p-4 hover:bg-ocean-surface transition-colors"
            >
              <Bell className="h-5 w-5 text-semantic-success mb-2" />
              <div className="font-semibold text-sm text-ocean-text">Thông báo hệ thống</div>
              <div className="text-xs text-ocean-text/65 mt-0.5">Kết quả duyệt & tin chung</div>
            </Link>
          </div>
        </Card>
      </div>
    </div>
  );
}
