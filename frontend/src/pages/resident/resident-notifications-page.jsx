import { useEffect, useState } from 'react';
import { BellRing, CheckCheck } from 'lucide-react';
import { communicationApi } from '../../services/endpoints';
import { useToast } from '../../contexts/toast-context';
import { notificationAdapter } from '../../platform';
import { extractApiError, formatDateTime } from '../../utils/formatters';
import { Badge, Button, Card, EmptyState, ErrorState, LoadingState } from '../../components/ui';

export function ResidentNotificationsPage() {
  const toast = useToast();
  const [notifications, setNotifications] = useState([]);
  const [announcements, setAnnouncements] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [permState, setPermState] = useState('prompt');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const [notifRes, annRes] = await Promise.all([
        communicationApi.notifications({ page: 0, size: 30 }),
        communicationApi.announcements({ page: 0, size: 10 }),
      ]);
      setNotifications(notifRes.content || []);
      setAnnouncements(annRes.content || []);
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
    notificationAdapter.checkPermission().then(setPermState).catch(() => {});
  }, []);

  const handleEnableDeviceNotifications = async () => {
    const next = await notificationAdapter.requestPermission();
    setPermState(next);
    if (next === 'granted') {
      toast.success('Đã bật thông báo đẩy trên thiết bị');
    } else if (next === 'denied') {
      toast.error('Quyền thông báo đang bị từ chối trong cài đặt thiết bị');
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
          <p className="text-sm text-ocean-text/65 mt-1">Cập nhật hóa đơn, thanh toán, phản ánh và thông báo từ ban quản lý</p>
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
                        })
                      );
                    }
                  }}
                  className={`rounded-lg border p-3.5 text-sm cursor-pointer transition-colors ${
                    n.read ? 'border-ocean-border/15 bg-white' : 'border-ocean-primary/30 bg-ocean-surface-muted/60'
                  }`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-semibold text-ocean-text">{n.title}</span>
                    {!n.read && <Badge variant="primary">Mới</Badge>}
                  </div>
                  <p className="text-ocean-text/75 mt-1">{n.content}</p>
                  <div className="text-xs text-ocean-text/55 mt-2">{formatDateTime(n.createdAt)}</div>
                </div>
              ))}
            </div>
          )}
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
                    <div className="flex items-center gap-1.5">
                      {a.targetApartmentCode && <Badge variant="neutral">Căn hộ {a.targetApartmentCode}</Badge>}
                      {a.targetType === 'ROLE' && a.targetRole && <Badge variant="warning">{a.targetRole}</Badge>}
                      <Badge variant="info">{a.announcementType}</Badge>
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
        </Card>
      </div>
    </div>
  );
}
