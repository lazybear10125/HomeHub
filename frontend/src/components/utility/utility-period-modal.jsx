import { useEffect, useState } from 'react';
import { CalendarClock, Lock, Unlock } from 'lucide-react';
import { utilityApi } from '../../services/endpoints';
import { useToast } from '../../contexts/toast-context';
import { extractApiError } from '../../utils/formatters';
import { Badge, Button, Input, Select, Textarea } from '../ui';
import { Modal } from '../modal';
import { PERIOD_STATUS_META } from './utility-constants';

function toLocalDateTimeInput(val) {
  if (!val) return '';
  return String(val).slice(0, 16);
}

export function UtilityPeriodModal({
  open,
  onClose,
  utilityType,
  billingYear,
  billingMonth,
  existingPeriod,
  staffOptions = [],
  onSaved,
}) {
  const toast = useToast();
  const [saving, setSaving] = useState(false);
  const [form, setForm] = useState({
    startDate: '',
    endDate: '',
    reminderAt: '',
    lockAt: '',
    assignedUserId: '',
    note: '',
  });

  useEffect(() => {
    if (!open) return;
    const lastDay = new Date(billingYear, billingMonth, 0).getDate();
    const mm = String(billingMonth).padStart(2, '0');
    const ddEnd = String(lastDay).padStart(2, '0');
    setForm({
      startDate: existingPeriod?.startDate || `${billingYear}-${mm}-01`,
      endDate: existingPeriod?.endDate || `${billingYear}-${mm}-${ddEnd}`,
      reminderAt:
        toLocalDateTimeInput(existingPeriod?.reminderAt) ||
        `${billingYear}-${mm}-${String(Math.max(1, lastDay - 3)).padStart(2, '0')}T08:00`,
      lockAt: toLocalDateTimeInput(existingPeriod?.lockAt) || `${billingYear}-${mm}-${ddEnd}T23:59`,
      assignedUserId: existingPeriod?.assignedUserId ? String(existingPeriod.assignedUserId) : '',
      note: existingPeriod?.note || '',
    });
  }, [open, existingPeriod, billingYear, billingMonth]);

  const handleSave = async (e) => {
    e.preventDefault();
    setSaving(true);
    try {
      const res = await utilityApi.savePeriod({
        utilityType,
        billingMonth,
        billingYear,
        startDate: form.startDate,
        endDate: form.endDate,
        reminderAt: form.reminderAt ? `${form.reminderAt}:00` : null,
        lockAt: form.lockAt ? `${form.lockAt}:00` : null,
        assignedUserId: form.assignedUserId ? Number(form.assignedUserId) : null,
        note: form.note || null,
      });
      toast.success(
        `Đã cấu hình kỳ ${billingMonth}/${billingYear} và đồng bộ ${res.totalApartments} căn hộ`,
      );
      onSaved?.(res);
      onClose();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSaving(false);
    }
  };

  const handleToggleLock = async () => {
    if (!existingPeriod?.id) return;
    const willLock = existingPeriod.status === 'OPEN';
    setSaving(true);
    try {
      const res = await utilityApi.togglePeriodLock(existingPeriod.id, willLock);
      toast.success(willLock ? 'Đã khóa kỳ ghi chỉ số' : 'Đã mở khóa kỳ ghi chỉ số');
      onSaved?.(res);
      onClose();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSaving(false);
    }
  };

  const pMeta = existingPeriod
    ? PERIOD_STATUS_META[existingPeriod.status] || {
        label: existingPeriod.status,
        variant: 'neutral',
      }
    : null;

  return (
    <Modal
      open={open}
      onClose={onClose}
      title={`Cấu hình kỳ ghi ${utilityType === 'ELECTRICITY' ? 'Điện' : 'Nước'} (${billingMonth}/${billingYear})`}
    >
      <form onSubmit={handleSave} className="space-y-4 text-sm">
        {existingPeriod && (
          <div className="flex items-center justify-between bg-ocean-surface p-3 rounded-lg">
            <div>
              Trạng thái kỳ: <Badge variant={pMeta.variant}>{pMeta.label}</Badge> · Tiến độ:{' '}
              <strong>
                {existingPeriod.recordedCount}/{existingPeriod.totalApartments}
              </strong>{' '}
              căn hộ
            </div>
            <Button size="sm" variant="secondary" onClick={handleToggleLock} loading={saving}>
              {existingPeriod.status === 'OPEN' ? (
                <Lock className="h-3.5 w-3.5" />
              ) : (
                <Unlock className="h-3.5 w-3.5" />
              )}
              {existingPeriod.status === 'OPEN' ? 'Khóa kỳ' : 'Mở khóa'}
            </Button>
          </div>
        )}

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <Input
            label="Ngày bắt đầu kỳ ghi"
            type="date"
            required
            value={form.startDate}
            onChange={(e) => setForm({ ...form, startDate: e.target.value })}
          />
          <Input
            label="Ngày kết thúc kỳ ghi"
            type="date"
            required
            value={form.endDate}
            onChange={(e) => setForm({ ...form, endDate: e.target.value })}
          />
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <Input
            label="Thời gian nhắc ghi chỉ số"
            type="datetime-local"
            value={form.reminderAt}
            onChange={(e) => setForm({ ...form, reminderAt: e.target.value })}
          />
          <Input
            label="Thời gian tự động khóa kỳ"
            type="datetime-local"
            value={form.lockAt}
            onChange={(e) => setForm({ ...form, lockAt: e.target.value })}
          />
        </div>

        <Select
          label="Nhân sự phụ trách (Kỹ thuật viên)"
          value={form.assignedUserId}
          onChange={(e) => setForm({ ...form, assignedUserId: e.target.value })}
        >
          <option value="">-- Chưa phân công cụ thể --</option>
          {staffOptions.map((u) => (
            <option key={u.id} value={u.id}>
              {u.fullName} ({u.username})
            </option>
          ))}
        </Select>

        <Textarea
          label="Ghi chú kỳ ghi"
          rows={2}
          value={form.note}
          onChange={(e) => setForm({ ...form, note: e.target.value })}
        />

        <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
          <Button variant="secondary" onClick={onClose}>
            Hủy
          </Button>
          <Button type="submit" loading={saving}>
            <CalendarClock className="h-4 w-4" /> Lưu kỳ & Tạo danh sách căn hộ
          </Button>
        </div>
      </form>
    </Modal>
  );
}
