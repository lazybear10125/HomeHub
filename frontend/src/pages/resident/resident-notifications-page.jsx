import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { BellRing, CheckCheck, CreditCard, ExternalLink, FileText } from 'lucide-react';
import { communicationApi, financeApi } from '../../services/endpoints';
import { useAuth } from '../../contexts/auth-context';
import { useToast } from '../../contexts/toast-context';
import { notificationAdapter } from '../../platform';
import {
  ANNOUNCEMENT_TYPE_LABELS,
  extractApiError,
  formatCurrency,
  formatDate,
  formatDateTime,
  INVOICE_STATUS_META,
  localizeSlaPriorityText,
  ROLE_LABELS,
} from '../../utils/formatters';
import { Badge, Button, Card, EmptyState, ErrorState, LoadingState } from '../../components/ui';
import { Pagination } from '../../components/data-table';
import { Modal } from '../../components/modal';

const NOTIF_PAGE_SIZE = 5;
const ANN_PAGE_SIZE = 5;

export function ResidentNotificationsPage() {
  const toast = useToast();
  const navigate = useNavigate();
  const { hasAnyRole } = useAuth();
  const isResident = hasAnyRole(['RESIDENT']);
  const [notifications, setNotifications] = useState([]);
  const [notifPage, setNotifPage] = useState(0);
  const [notifTotalPages, setNotifTotalPages] = useState(0);
  const [notifTotalElements, setNotifTotalElements] = useState(0);
  const [announcements, setAnnouncements] = useState([]);
  const [annPage, setAnnPage] = useState(0);
  const [annTotalPages, setAnnTotalPages] = useState(0);
  const [annTotalElements, setAnnTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [permState, setPermState] = useState('prompt');
  const [financeDetail, setFinanceDetail] = useState(null);
  const [loadingFinanceDetail, setLoadingFinanceDetail] = useState(false);

  const loadNotifications = async (targetPage = notifPage) => {
    const notifRes = await communicationApi.notifications({
      page: targetPage,
      size: NOTIF_PAGE_SIZE,
    });
    setNotifications(notifRes.content || []);
    setNotifPage(notifRes.page ?? targetPage);
    setNotifTotalPages(notifRes.totalPages || 0);
    setNotifTotalElements(notifRes.totalElements || 0);
  };

  const loadAnnouncements = async (targetPage = annPage) => {
    const annRes = await communicationApi.announcements({ page: targetPage, size: ANN_PAGE_SIZE });
    setAnnouncements(annRes.content || []);
    setAnnPage(annRes.page ?? targetPage);
    setAnnTotalPages(annRes.totalPages || 0);
    setAnnTotalElements(annRes.totalElements || 0);
  };

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [notifRes, annRes] = await Promise.all([
        communicationApi.notifications({ page: 0, size: NOTIF_PAGE_SIZE }),
        communicationApi.announcements({ page: 0, size: ANN_PAGE_SIZE }),
      ]);
      setNotifications(notifRes.content || []);
      setNotifPage(notifRes.page ?? 0);
      setNotifTotalPages(notifRes.totalPages || 0);
      setNotifTotalElements(notifRes.totalElements || 0);
      setAnnouncements(annRes.content || []);
      setAnnPage(annRes.page ?? 0);
      setAnnTotalPages(annRes.totalPages || 0);
      setAnnTotalElements(annRes.totalElements || 0);
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
    notificationAdapter
      .checkPermission()
      .then(setPermState)
      .catch(() => {});
  }, [load]);

  const handleEnableDeviceNotifications = async () => {
    const next = await notificationAdapter.requestPermission();
    setPermState(next);
    if (next === 'granted') {
      toast.success('Đã bật thông báo đẩy trên thiết bị');
    } else if (next === 'denied') {
      toast.error('Quyền thông báo đang bị từ chối trong cài đặt thiết bị');
    }
  };

  const openFinanceNotificationDetail = async (id) => {
    setLoadingFinanceDetail(true);
    try {
      const detail = await financeApi.residentFinanceNotificationDetail(id);
      setFinanceDetail(detail);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setLoadingFinanceDetail(false);
    }
  };

  const handleMarkRead = async (id) => {
    try {
      await communicationApi.markRead(id);
      setNotifications((prev) => prev.map((n) => (n.id === id ? { ...n, read: true } : n)));
      window.dispatchEvent(new Event('homehub:notifications-updated'));
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const handleMarkAllRead = async () => {
    try {
      await communicationApi.markAllRead();
      setNotifications((prev) => prev.map((n) => ({ ...n, read: true })));
      window.dispatchEvent(new Event('homehub:notifications-updated'));
      toast.success('Đã đánh dấu tất cả thông báo là đã đọc');
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  if (loading) return <LoadingState />;
  if (error) return <ErrorState message={error} onRetry={load} />;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Thông báo của tôi</h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Cập nhật hóa đơn, thanh toán, phản ánh và thông báo từ ban quản lý
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          {permState !== 'granted' && permState !== 'unavailable' && (
            <Button variant="secondary" onClick={handleEnableDeviceNotifications}>
              <BellRing className="h-4 w-4" /> Bật thông báo thiết bị
            </Button>
          )}
          <Button variant="secondary" onClick={handleMarkAllRead}>
            <CheckCheck className="h-4 w-4" /> Đánh dấu đã đọc tất cả
          </Button>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card title="Thông báo cá nhân">
          {notifications.length === 0 ? (
            <EmptyState title="Chưa có thông báo" />
          ) : (
            <div className="space-y-3">
              {notifications.map((n) => (
                <div
                  key={n.id}
                  onClick={() => {
                    if (!n.read) handleMarkRead(n.id);
                    if (n.type === 'CHAT' && n.referenceType === 'CHAT_ROOM' && n.referenceId) {
                      window.dispatchEvent(
                        new CustomEvent('homehub:open-chat-room', {
                          detail: { roomId: n.referenceId },
                        }),
                      );
                    } else if (isResident && n.referenceType === 'FINANCE_NOTIFICATION') {
                      openFinanceNotificationDetail(n.id);
                    }
                  }}
                  className={`rounded-lg border p-3.5 text-sm cursor-pointer transition-colors ${
                    n.read
                      ? 'border-ocean-border/15 bg-white'
                      : 'border-ocean-primary/30 bg-ocean-surface-muted/60'
                  }`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-semibold text-ocean-text">
                      {localizeSlaPriorityText(n.title)}
                    </span>
                    <div className="flex items-center gap-1.5 shrink-0">
                      {isResident && n.referenceType === 'FINANCE_NOTIFICATION' && (
                        <Badge variant="info">Tài chính</Badge>
                      )}
                      {!n.read && <Badge variant="primary">Mới</Badge>}
                    </div>
                  </div>
                  <p className="text-ocean-text/75 mt-1">{localizeSlaPriorityText(n.content)}</p>
                  <div className="flex items-center justify-between gap-2 text-xs text-ocean-text/55 mt-2">
                    <span>{formatDateTime(n.createdAt)}</span>
                    {isResident && n.referenceType === 'FINANCE_NOTIFICATION' && (
                      <span className="text-ocean-primary font-medium inline-flex items-center gap-1">
                        <FileText className="h-3.5 w-3.5" /> Xem chi tiết khoản phí
                      </span>
                    )}
                  </div>
                </div>
              ))}
            </div>
          )}
          <Pagination
            page={notifPage}
            totalPages={notifTotalPages}
            totalElements={notifTotalElements}
            onPageChange={(p) =>
              loadNotifications(p).catch((err) => toast.error(extractApiError(err)))
            }
          />
        </Card>

        <Card title="Thông báo chung từ Ban quản lý">
          {announcements.length === 0 ? (
            <EmptyState title="Chưa có thông báo chung" />
          ) : (
            <div className="space-y-3">
              {announcements.map((a) => (
                <div key={a.id} className="rounded-lg border border-ocean-border/15 p-4 text-sm">
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-semibold text-ocean-text">{a.title}</span>
                    <div className="flex items-center gap-1.5 shrink-0">
                      {a.targetApartmentCode && (
                        <Badge variant="neutral">Căn hộ {a.targetApartmentCode}</Badge>
                      )}
                      {a.targetType === 'ROLE' && a.targetRole && (
                        <Badge variant="warning">{ROLE_LABELS[a.targetRole] || a.targetRole}</Badge>
                      )}
                      <Badge variant={a.announcementType === 'URGENT' ? 'danger' : 'info'}>
                        {ANNOUNCEMENT_TYPE_LABELS[a.announcementType] || a.announcementType}
                      </Badge>
                    </div>
                  </div>
                  <p className="text-ocean-text/85 mt-2 whitespace-pre-line">{a.content}</p>
                  <div className="text-xs text-ocean-text/55 mt-2">
                    {a.createdByName} · {formatDateTime(a.publishedAt)}
                  </div>
                </div>
              ))}
            </div>
          )}
          <Pagination
            page={annPage}
            totalPages={annTotalPages}
            totalElements={annTotalElements}
            onPageChange={(p) =>
              loadAnnouncements(p).catch((err) => toast.error(extractApiError(err)))
            }
          />
        </Card>
      </div>

      <Modal
        open={Boolean(financeDetail) || loadingFinanceDetail}
        onClose={() => setFinanceDetail(null)}
        title={financeDetail?.title || 'Chi tiết thông báo tài chính'}
        maxWidth="max-w-2xl"
      >
        {loadingFinanceDetail ? (
          <LoadingState />
        ) : financeDetail ? (
          <div className="space-y-4 text-sm">
            <div className="flex flex-wrap items-center gap-2 text-xs text-ocean-text/70">
              <Badge variant="info">Căn hộ {financeDetail.apartmentCode}</Badge>
              <Badge variant="neutral">
                Kỳ {financeDetail.billingMonth}/{financeDetail.billingYear}
              </Badge>
              {financeDetail.nearestDueDate && (
                <span>
                  Hạn thanh toán: <strong>{formatDate(financeDetail.nearestDueDate)}</strong>
                </span>
              )}
            </div>

            <div className="rounded-lg bg-ocean-surface-muted/50 p-3 space-y-2 border border-ocean-border/15">
              <div className="font-medium text-ocean-text">{financeDetail.summary}</div>
              <div className="whitespace-pre-line text-xs text-ocean-text/80">
                {financeDetail.description}
              </div>
              {financeDetail.paymentReminder && (
                <div className="text-xs font-medium text-amber-700">
                  Nhắc thanh toán: {financeDetail.paymentReminder}
                </div>
              )}
            </div>

            <div className="grid grid-cols-3 gap-3 rounded-lg border border-ocean-border/15 p-3">
              <div>
                <div className="text-xs text-ocean-text/60">Tổng tiền</div>
                <div className="font-semibold text-ocean-text">
                  {formatCurrency(financeDetail.totalAmount)}
                </div>
              </div>
              <div>
                <div className="text-xs text-ocean-text/60">Đã thanh toán</div>
                <div className="font-semibold text-emerald-600">
                  {formatCurrency(financeDetail.paidAmount)}
                </div>
              </div>
              <div>
                <div className="text-xs text-ocean-text/60">Còn nợ</div>
                <div className="font-semibold text-red-600">
                  {formatCurrency(financeDetail.remainingAmount)}
                </div>
              </div>
            </div>

            <div className="space-y-2">
              <div className="font-medium text-ocean-text">Các khoản phí / hóa đơn liên quan</div>
              {(financeDetail.invoices || []).map((inv) => {
                const meta = INVOICE_STATUS_META[inv.status] || {
                  label: inv.status,
                  variant: 'neutral',
                };
                const canPay = Number(inv.remainingAmount) > 0 && inv.status !== 'CANCELLED';
                return (
                  <div
                    key={inv.id}
                    className="rounded-lg border border-ocean-border/15 p-3 flex flex-wrap items-center justify-between gap-3"
                  >
                    <div className="space-y-1">
                      <div className="flex items-center gap-2">
                        <span className="font-semibold text-ocean-primary-strong">
                          {inv.invoiceCode}
                        </span>
                        <Badge variant={meta.variant}>{meta.label}</Badge>
                      </div>
                      <div className="text-xs text-ocean-text/70">
                        {(inv.feeNames || []).length > 0 ? inv.feeNames.join(', ') : 'Phí dịch vụ'}{' '}
                        · Hạn: {formatDate(inv.dueDate)}
                      </div>
                      <div className="text-xs text-ocean-text/80">
                        Tổng: <strong>{formatCurrency(inv.totalAmount)}</strong> · Còn nợ:{' '}
                        <strong className={canPay ? 'text-red-600' : 'text-emerald-600'}>
                          {formatCurrency(inv.remainingAmount)}
                        </strong>
                      </div>
                    </div>
                    <Button
                      size="sm"
                      variant={canPay ? 'primary' : 'secondary'}
                      onClick={() => {
                        setFinanceDetail(null);
                        navigate(`/resident/invoices?invoiceId=${inv.id}`);
                      }}
                    >
                      {canPay ? (
                        <>
                          <CreditCard className="h-4 w-4" /> Thanh toán
                        </>
                      ) : (
                        <>
                          <ExternalLink className="h-4 w-4" /> Xem hóa đơn
                        </>
                      )}
                    </Button>
                  </div>
                );
              })}
            </div>
          </div>
        ) : null}
      </Modal>
    </div>
  );
}
