import { useEffect, useState } from 'react';
import { Edit2, Plus, Trash2 } from 'lucide-react';
import { hvacApi } from '../../services/endpoints';
import { useAuth } from '../../contexts/auth-context';
import { authAlert, authToast, mapAuthApiError } from '../../utils/swal';
import { extractApiError } from '../../utils/formatters';
import { HVAC_DAY_OF_WEEK_LABELS, HVAC_OPERATING_MODE_LABELS } from '../../utils/hvac-helpers';
import { Badge, Button, Card, Checkbox, Input, Select } from '../../components/ui';
import { DataTable } from '../../components/data-table';
import { Modal } from '../../components/modal';

export function HvacSchedulePage() {
  const { hasAnyRole } = useAuth();
  const canManage = hasAnyRole(['ADMIN', 'MANAGER']);

  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  const [form, setForm] = useState({
    scheduleName: '',
    dayOfWeek: 'ALL',
    startTime: '08:00',
    endTime: '12:00',
    operatingMode: 'COOLING',
    targetTemperature: '24.0',
    holiday: false,
    enabled: true,
  });

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      setItems((await hvacApi.schedules()) || []);
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const openCreate = () => {
    setEditing(null);
    setForm({
      scheduleName: '',
      dayOfWeek: 'ALL',
      startTime: '07:30',
      endTime: '08:00',
      operatingMode: 'COOLING',
      targetTemperature: '24.0',
      holiday: false,
      enabled: true,
    });
    setModalOpen(true);
  };

  const openEdit = (s) => {
    setEditing(s);
    setForm({
      scheduleName: s.scheduleName,
      dayOfWeek: s.dayOfWeek,
      startTime: String(s.startTime).slice(0, 5),
      endTime: String(s.endTime).slice(0, 5),
      operatingMode: s.operatingMode,
      targetTemperature: String(s.targetTemperature),
      holiday: Boolean(s.holiday),
      enabled: Boolean(s.enabled),
    });
    setModalOpen(true);
  };

  const handleSave = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      const payload = {
        ...form,
        targetTemperature: Number(form.targetTemperature),
      };
      if (editing) {
        await hvacApi.updateSchedule(editing.id, payload);
        authToast.success('Đã cập nhật lịch vận hành');
      } else {
        await hvacApi.createSchedule(payload);
        authToast.success('Đã tạo lịch vận hành mới');
      }
      setModalOpen(false);
      load();
    } catch (err) {
      await authAlert.error({ title: 'Không thể lưu lịch vận hành', text: mapAuthApiError(err) });
    } finally {
      setSubmitting(false);
    }
  };

  const handleDelete = async (s) => {
    const ok = await authAlert.confirm({
      title: `Xóa lịch "${s.scheduleName}"?`,
      text: 'Thao tác này sẽ xóa khung giờ vận hành tự động.',
    });
    if (!ok) return;
    try {
      await hvacApi.deleteSchedule(s.id);
      authToast.success('Đã xóa lịch vận hành');
      load();
    } catch (err) {
      await authAlert.error({ title: 'Không thể xóa', text: mapAuthApiError(err) });
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Lịch vận hành HVAC tự động</h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Thiết lập khung giờ vận hành theo ngày trong tuần / ngày nghỉ cho khu vực tầng 3 (kiểm
            tra trùng lịch & giới hạn an toàn)
          </p>
        </div>
        {canManage && (
          <Button onClick={openCreate}>
            <Plus className="h-4 w-4" /> Thêm lịch vận hành
          </Button>
        )}
      </div>

      <Card>
        <DataTable
          compact
          data={items}
          loading={loading}
          error={error}
          onRetry={load}
          emptyTitle="Chưa có lịch vận hành nào"
          columns={[
            {
              key: 'scheduleName',
              title: 'Tên lịch',
              render: (s) => <span className="font-semibold">{s.scheduleName}</span>,
            },
            {
              key: 'dayOfWeek',
              title: 'Ngày áp dụng',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (s) => (
                <div className="flex items-center gap-1.5">
                  <span>{HVAC_DAY_OF_WEEK_LABELS[s.dayOfWeek] || s.dayOfWeek}</span>
                  {s.holiday && <Badge variant="warning">Ngày nghỉ</Badge>}
                </div>
              ),
            },
            {
              key: 'timeRange',
              title: 'Khung giờ',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap font-mono text-xs',
              render: (s) =>
                `${String(s.startTime).slice(0, 5)} – ${String(s.endTime).slice(0, 5)}`,
            },
            {
              key: 'operatingMode',
              title: 'Chế độ',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (s) => HVAC_OPERATING_MODE_LABELS[s.operatingMode] || s.operatingMode,
            },
            {
              key: 'targetTemperature',
              title: 'Nhiệt độ mục tiêu',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap font-semibold',
              render: (s) => `${s.targetTemperature} °C`,
            },
            {
              key: 'enabled',
              title: 'Trạng thái',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (s) => (
                <Badge variant={s.enabled ? 'success' : 'neutral'}>
                  {s.enabled ? 'Đang bật' : 'Tạm tắt'}
                </Badge>
              ),
            },
            ...(canManage
              ? [
                  {
                    key: 'actions',
                    title: 'Thao tác',
                    className: 'whitespace-nowrap',
                    tdClassName: 'whitespace-nowrap',
                    render: (s) => (
                      <div className="flex items-center gap-1">
                        <Button
                          size="sm"
                          variant="ghost"
                          className="!px-2"
                          aria-label="Chỉnh sửa lịch"
                          onClick={() => openEdit(s)}
                        >
                          <Edit2 className="h-3.5 w-3.5" />
                        </Button>
                        <Button
                          size="sm"
                          variant="ghost"
                          className="!px-2"
                          aria-label="Xóa lịch"
                          onClick={() => handleDelete(s)}
                        >
                          <Trash2 className="h-3.5 w-3.5 text-semantic-danger" />
                        </Button>
                      </div>
                    ),
                  },
                ]
              : []),
          ]}
        />
      </Card>

      <Modal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        title={editing ? 'Cập nhật lịch vận hành' : 'Thêm lịch vận hành'}
      >
        <form onSubmit={handleSave} className="space-y-4">
          <Input
            label="Tên lịch *"
            required
            value={form.scheduleName}
            onChange={(e) => setForm({ ...form, scheduleName: e.target.value })}
          />
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <Select
              label="Ngày áp dụng"
              value={form.dayOfWeek}
              onChange={(e) => setForm({ ...form, dayOfWeek: e.target.value })}
            >
              {Object.entries(HVAC_DAY_OF_WEEK_LABELS).map(([k, v]) => (
                <option key={k} value={k}>
                  {v}
                </option>
              ))}
            </Select>
            <Input
              label="Giờ bắt đầu"
              type="time"
              required
              value={form.startTime}
              onChange={(e) => setForm({ ...form, startTime: e.target.value })}
            />
            <Input
              label="Giờ kết thúc"
              type="time"
              required
              value={form.endTime}
              onChange={(e) => setForm({ ...form, endTime: e.target.value })}
            />
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Select
              label="Chế độ vận hành"
              value={form.operatingMode}
              onChange={(e) => setForm({ ...form, operatingMode: e.target.value })}
            >
              {Object.entries(HVAC_OPERATING_MODE_LABELS).map(([k, v]) => (
                <option key={k} value={k}>
                  {v}
                </option>
              ))}
            </Select>
            <Input
              label="Nhiệt độ mục tiêu (°C)"
              type="number"
              step="0.5"
              required
              value={form.targetTemperature}
              onChange={(e) => setForm({ ...form, targetTemperature: e.target.value })}
            />
          </div>
          <div className="flex flex-wrap gap-4">
            <Checkbox
              label="Áp dụng cho ngày nghỉ / lễ"
              checked={form.holiday}
              onChange={(e) => setForm({ ...form, holiday: e.target.checked })}
            />
            <Checkbox
              label="Kích hoạt lịch này"
              checked={form.enabled}
              onChange={(e) => setForm({ ...form, enabled: e.target.checked })}
            />
          </div>
          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setModalOpen(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={submitting}>
              Lưu lịch
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
