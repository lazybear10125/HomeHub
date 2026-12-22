import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, Wrench } from 'lucide-react';
import { CartesianGrid, Legend, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { hvacApi } from '../../services/endpoints';
import { useAuth } from '../../contexts/auth-context';
import { useToast } from '../../contexts/toast-context';
import { extractApiError, formatCurrency, formatDate, formatDateTime } from '../../utils/formatters';
import {
  formatShortTime,
  HVAC_ANOMALY_SEVERITY_META,
  HVAC_ANOMALY_STATUS_META,
  HVAC_EQUIPMENT_TYPE_LABELS,
  HVAC_MAINTENANCE_STATUS_META,
  HVAC_MAINTENANCE_TYPE_LABELS,
  HVAC_OPERATING_STATUS_META,
  HVAC_RECOMMENDATION_STATUS_META,
} from '../../utils/hvac-helpers';
import { Badge, Button, Card, ErrorState, Input, LoadingState, Select } from '../../components/ui';
import { DataTable } from '../../components/data-table';

export function HvacEquipmentDetailPage() {
  const { id } = useParams();
  const toast = useToast();
  const { hasAnyRole } = useAuth();
  const isManagerOrAdmin = hasAnyRole(['ADMIN', 'MANAGER']);
  const backPath = isManagerOrAdmin ? '/admin/hvac/equipment' : '/technician/hvac/equipment';
  const maintPath = isManagerOrAdmin ? '/admin/hvac/maintenance' : '/technician/hvac/maintenance';

  const [detail, setDetail] = useState(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [busyAnomalyId, setBusyAnomalyId] = useState(null);
  const [nextStatus, setNextStatus] = useState('RUNNING');
  const [statusNote, setStatusNote] = useState('');
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await hvacApi.getEquipmentDetail(id);
      setDetail(res);
      if (res?.equipment?.operatingStatus) {
        setNextStatus(res.equipment.operatingStatus);
      }
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, [id]);

  const handleUpdateEquipmentStatus = async (e) => {
    e.preventDefault();
    setBusy(true);
    try {
      await hvacApi.updateEquipmentStatus(id, { operatingStatus: nextStatus, note: statusNote });
      toast.success('Đã cập nhật trạng thái xử lý thiết bị');
      setStatusNote('');
      await load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setBusy(false);
    }
  };

  const handleAnomalyStatus = async (anomalyId, status) => {
    setBusyAnomalyId(anomalyId);
    try {
      await hvacApi.updateAnomalyStatus(anomalyId, status);
      toast.success('Đã cập nhật trạng thái sự cố');
      await load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setBusyAnomalyId(null);
    }
  };

  if (loading) return <LoadingState message="Đang tải chi tiết thiết bị HVAC..." />;
  if (error) return <ErrorState message={error} onRetry={load} />;
  if (!detail) return null;

  const eq = detail.equipment;
  const statusMeta = HVAC_OPERATING_STATUS_META[eq.operatingStatus] || { label: eq.operatingStatus, variant: 'neutral' };
  const chartData = [...(detail.sensorHistory || [])].reverse().map((s) => ({
    ...s,
    timeLabel: formatShortTime(s.recordedAt),
    tempNum: Number(s.temperature),
    energyNum: Number(s.energyConsumption),
  }));

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-3">
          <Link to={backPath}>
            <Button variant="secondary" size="sm">
              <ArrowLeft className="h-4 w-4" /> Quay lại
            </Button>
          </Link>
          <div>
            <div className="flex items-center gap-2">
              <h1 className="text-2xl font-semibold text-ocean-text">{eq.equipmentCode} — {eq.name}</h1>
              <Badge variant={statusMeta.variant}>{statusMeta.label}</Badge>
            </div>
            <p className="text-sm text-ocean-text/65 mt-0.5">
              {HVAC_EQUIPMENT_TYPE_LABELS[eq.equipmentType] || eq.equipmentType} · {eq.buildingName} · Tầng {eq.floor} · {eq.zone}
            </p>
          </div>
        </div>

        <Link to={maintPath}>
          <Button variant="secondary" size="sm">
            <Wrench className="h-4 w-4" /> Bảo trì & Ghi nhận sửa chữa
          </Button>
        </Link>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <Card title="Thông số kỹ thuật & Xử lý sự cố">
          <dl className="space-y-2 text-sm">
            <div className="flex justify-between gap-2"><dt className="text-ocean-text/65">Hãng sản xuất:</dt><dd className="font-medium">{eq.manufacturer || '—'}</dd></div>
            <div className="flex justify-between gap-2"><dt className="text-ocean-text/65">Model:</dt><dd className="font-medium">{eq.model || '—'}</dd></div>
            <div className="flex justify-between gap-2"><dt className="text-ocean-text/65">Serial:</dt><dd className="font-medium">{eq.serialNumber || '—'}</dd></div>
            <div className="flex justify-between gap-2"><dt className="text-ocean-text/65">Công suất:</dt><dd className="font-medium">{eq.ratedCapacity || '—'}</dd></div>
            <div className="flex justify-between gap-2"><dt className="text-ocean-text/65">Vị trí:</dt><dd className="font-medium">{eq.location || '—'}</dd></div>
            <div className="flex justify-between gap-2"><dt className="text-ocean-text/65">Kỹ thuật viên:</dt><dd className="font-medium">{eq.assignedTechnicianName || 'Chưa phân công'}</dd></div>
            <div className="flex justify-between gap-2"><dt className="text-ocean-text/65">Lắp đặt:</dt><dd className="font-medium">{formatDate(eq.installationDate)}</dd></div>
            <div className="flex justify-between gap-2"><dt className="text-ocean-text/65">Hết bảo hành:</dt><dd className="font-medium">{formatDate(eq.warrantyExpiryDate)}</dd></div>
          </dl>
          {eq.description && <p className="mt-3 pt-3 border-t border-ocean-border/10 text-xs text-ocean-text/75">{eq.description}</p>}

          <form onSubmit={handleUpdateEquipmentStatus} className="mt-4 pt-4 border-t border-ocean-border/15 space-y-2.5">
            <div className="text-xs font-semibold uppercase tracking-wide text-ocean-text/70">
              Cập nhật trạng thái xử lý sự cố
            </div>
            <Select value={nextStatus} onChange={(e) => setNextStatus(e.target.value)}>
              {Object.entries(HVAC_OPERATING_STATUS_META).map(([k, v]) => (
                <option key={k} value={k}>{v.label}</option>
              ))}
            </Select>
            <Input
              placeholder="Ghi chú kiểm tra / khắc phục..."
              value={statusNote}
              onChange={(e) => setStatusNote(e.target.value)}
            />
            <Button type="submit" size="sm" className="w-full" loading={busy}>
              Cập nhật trạng thái thiết bị
            </Button>
          </form>
        </Card>

        <Card title="Biểu đồ cảm biến mô phỏng" className="lg:col-span-2">
          <div className="h-72">
            <ResponsiveContainer width="100%" height="100%">
              <LineChart data={chartData}>
                <CartesianGrid strokeDasharray="3 3" stroke="#d4f3f8" />
                <XAxis dataKey="timeLabel" tick={{ fontSize: 11 }} />
                <YAxis tick={{ fontSize: 11 }} width={44} />
                <Tooltip />
                <Legend />
                <Line type="monotone" dataKey="tempNum" name="Nhiệt độ (°C)" stroke="#007d9c" strokeWidth={2} dot={false} isAnimationActive={false} />
                <Line type="monotone" dataKey="energyNum" name="Điện năng (kWh)" stroke="#D97706" strokeWidth={2} dot={false} isAnimationActive={false} />
              </LineChart>
            </ResponsiveContainer>
          </div>
        </Card>
      </div>

      {/* Equipment Anomalies & Fault History */}
      <Card title="Cảnh báo bất thường & Lịch sử lỗi thiết bị" subtitle="Theo dõi và cập nhật trạng thái xử lý sự cố kỹ thuật">
        <DataTable
          compact
          data={detail.anomalies || []}
          emptyTitle="Chưa ghi nhận bất thường hoặc lỗi nào"
          columns={[
            {
              key: 'severity',
              title: 'Mức độ',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (a) => {
                const m = HVAC_ANOMALY_SEVERITY_META[a.severity] || { label: a.severity, variant: 'neutral' };
                return <Badge variant={m.variant}>{m.label}</Badge>;
              },
            },
            { key: 'anomalyType', title: 'Loại sự cố', className: 'whitespace-nowrap', tdClassName: 'whitespace-nowrap font-semibold' },
            { key: 'description', title: 'Mô tả' },
            {
              key: 'status',
              title: 'Trạng thái',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (a) => {
                const m = HVAC_ANOMALY_STATUS_META[a.status] || { label: a.status, variant: 'neutral' };
                return <Badge variant={m.variant}>{m.label}</Badge>;
              },
            },
            { key: 'detectedAt', title: 'Thời gian', className: 'whitespace-nowrap', tdClassName: 'whitespace-nowrap text-xs', render: (a) => formatDateTime(a.detectedAt) },
            {
              key: 'actions',
              title: 'Thao tác',
              className: 'whitespace-nowrap text-right',
              tdClassName: 'whitespace-nowrap text-right',
              render: (a) => (
                <div className="inline-flex gap-1.5">
                  {a.status === 'OPEN' && (
                    <Button size="sm" variant="secondary" loading={busyAnomalyId === a.id} onClick={() => handleAnomalyStatus(a.id, 'ACKNOWLEDGED')}>
                      Tiếp nhận
                    </Button>
                  )}
                  {a.status !== 'RESOLVED' && (
                    <Button size="sm" variant="success" loading={busyAnomalyId === a.id} onClick={() => handleAnomalyStatus(a.id, 'RESOLVED')}>
                      Đã xử lý
                    </Button>
                  )}
                </div>
              ),
            },
          ]}
        />
      </Card>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card title="Kế hoạch bảo trì">
          <DataTable
            compact
            data={detail.maintenancePlans || []}
            emptyTitle="Chưa có kế hoạch bảo trì"
            columns={[
              { key: 'maintenanceType', title: 'Loại', render: (p) => HVAC_MAINTENANCE_TYPE_LABELS[p.maintenanceType] || p.maintenanceType },
              { key: 'scheduledDate', title: 'Ngày dự kiến', render: (p) => formatDate(p.scheduledDate) },
              {
                key: 'status',
                title: 'Trạng thái',
                render: (p) => {
                  const m = HVAC_MAINTENANCE_STATUS_META[p.status] || { label: p.status, variant: 'neutral' };
                  return <Badge variant={m.variant}>{m.label}</Badge>;
                },
              },
            ]}
          />
        </Card>

        <Card title="Lịch sử bảo trì (chi phí mô phỏng)">
          <DataTable
            compact
            data={detail.maintenanceHistory || []}
            emptyTitle="Chưa có lịch sử bảo trì"
            columns={[
              { key: 'maintenanceDate', title: 'Ngày', render: (h) => formatDateTime(h.maintenanceDate) },
              { key: 'result', title: 'Kết quả' },
              { key: 'cost', title: 'Chi phí mô phỏng', render: (h) => formatCurrency(h.cost) },
            ]}
          />
        </Card>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card title="Đề xuất AI gần đây">
          <DataTable
            compact
            data={detail.recommendations || []}
            emptyTitle="Chưa có đề xuất AI"
            columns={[
              { key: 'recommendedMode', title: 'Chế độ', render: (r) => `${r.recommendedMode} (${r.targetTemperature}°C)` },
              { key: 'explanation', title: 'Giải thích' },
              {
                key: 'status',
                title: 'Trạng thái',
                render: (r) => {
                  const m = HVAC_RECOMMENDATION_STATUS_META[r.status] || { label: r.status, variant: 'neutral' };
                  return <Badge variant={m.variant}>{m.label}</Badge>;
                },
              },
            ]}
          />
        </Card>

        <Card title="Lịch sử vận hành hệ thống">
          <DataTable
            compact
            data={detail.operationHistory || []}
            emptyTitle="Chưa có lịch sử vận hành"
            columns={[
              { key: 'createdAt', title: 'Thời gian', className: 'whitespace-nowrap', tdClassName: 'whitespace-nowrap text-xs', render: (o) => formatDateTime(o.createdAt) },
              { key: 'decisionSource', title: 'Nguồn', className: 'whitespace-nowrap', tdClassName: 'whitespace-nowrap font-semibold text-xs' },
              { key: 'explanation', title: 'Nội dung' },
            ]}
          />
        </Card>
      </div>
    </div>
  );
}
