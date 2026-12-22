import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Activity,
  AlertTriangle,
  Bot,
  Cpu,
  Droplets,
  Flame,
  Gauge,
  Leaf,
  RefreshCw,
  Thermometer,
  TrendingDown,
  Users,
  Wrench,
  Zap,
} from 'lucide-react';
import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  Legend,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { hvacApi } from '../../services/endpoints';
import { useAuth } from '../../contexts/auth-context';
import { useToast } from '../../contexts/toast-context';
import { extractApiError, formatDateTime } from '../../utils/formatters';
import {
  formatShortTime,
  HVAC_ANOMALY_SEVERITY_META,
  HVAC_ANOMALY_STATUS_META,
  HVAC_CONTROL_MODE_META,
  HVAC_OPERATING_MODE_LABELS,
  HVAC_RECOMMENDATION_STATUS_META,
  HVAC_SCENARIO_LABELS,
} from '../../utils/hvac-helpers';
import { Badge, Button, Card, ErrorState, LoadingState, Select, StatCard } from '../../components/ui';
import { DataTable } from '../../components/data-table';

export function HvacDashboardPage() {
  const toast = useToast();
  const { hasAnyRole } = useAuth();
  const isTechnicianOnly = !hasAnyRole(['ADMIN', 'MANAGER']);
  const basePrefix = isTechnicianOnly ? '/technician/hvac' : '/admin/hvac';

  const [data, setData] = useState(null);
  const [limit, setLimit] = useState(24);
  const [period, setPeriod] = useState('DAY');
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState(null);
  const [error, setError] = useState('');

  const load = async (targetLimit = limit, targetPeriod = period) => {
    setLoading(true);
    setError('');
    try {
      setData(await hvacApi.dashboard(targetLimit, targetPeriod));
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load(limit, period);
  }, [limit, period]);

  const handleAnomalyStatus = async (id, status) => {
    setBusyId(id);
    try {
      await hvacApi.updateAnomalyStatus(id, status);
      toast.success('Đã cập nhật trạng thái cảnh báo');
      await load(limit, period);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setBusyId(null);
    }
  };

  if (loading && !data) return <LoadingState message="Đang tải dữ liệu Smart HVAC..." />;
  if (error && !data) return <ErrorState message={error} onRetry={() => load(limit, period)} />;
  if (!data) return null;

  const sim = data.simulationState || {};
  const sensor = sim.latestSensor || {};
  const cfg = sim.configuration || {};
  const controlMeta = HVAC_CONTROL_MODE_META[cfg.controlMode] || { label: cfg.controlMode, variant: 'neutral' };

  const chartData = (data.sensorHistory || []).map((item) => ({
    ...item,
    timeLabel: formatShortTime(item.recordedAt),
    tempNum: Number(item.temperature),
    targetNum: Number(item.targetTemperature),
    humNum: Number(item.humidity),
    energyNum: Number(item.energyConsumption),
  }));

  const energySeries = (data.energySeries || []).map((p) => ({
    ...p,
    energyNum: Number(p.energyKwh || 0),
    baselineNum: Number(p.baselineEnergyKwh || 0),
    savedNum: Number(p.estimatedSavedKwh || 0),
  }));

  const anomaliesList = data.recentAnomalies && data.recentAnomalies.length > 0
    ? data.recentAnomalies
    : data.openAnomalies || [];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <h1 className="text-2xl font-semibold text-ocean-text">Tổng quan Smart HVAC</h1>
            <Badge variant="info">Mô phỏng · Tầng 3 – Khu thương mại và giải trí</Badge>
            <Badge variant={controlMeta.variant}>{controlMeta.label}</Badge>
          </div>
          <p className="text-sm text-ocean-text/65 mt-1">
            Tầng 3 – Khu thương mại và giải trí (Tách biệt khu căn hộ cư dân tầng 5+) · Kịch bản: <strong>{HVAC_SCENARIO_LABELS[sim.scenario] || sim.scenario}</strong> ·
            Chế độ: <strong>{HVAC_OPERATING_MODE_LABELS[cfg.operatingMode] || cfg.operatingMode}</strong>
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Select value={period} onChange={(e) => setPeriod(e.target.value)} className="w-32">
            <option value="DAY">Theo ngày</option>
            <option value="WEEK">Theo tuần</option>
            <option value="MONTH">Theo tháng</option>
          </Select>
          <Select value={limit} onChange={(e) => setLimit(Number(e.target.value))} className="w-36">
            <option value={12}>12 điểm gần nhất</option>
            <option value={24}>24 điểm gần nhất</option>
            <option value={48}>48 điểm gần nhất</option>
          </Select>
          <Button variant="secondary" onClick={() => load(limit, period)} loading={loading}>
            <RefreshCw className="h-4 w-4" /> Làm mới
          </Button>
          {!isTechnicianOnly && (
            <Link to="/admin/hvac/ai">
              <Button>
                <Bot className="h-4 w-4" /> AI Tối ưu HVAC
              </Button>
            </Link>
          )}
        </div>
      </div>

      {/* Equipment & Anomaly Summary Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-4">
        <StatCard label="Tổng thiết bị HVAC" value={data.totalEquipment} icon={Cpu} tone="blue" />
        <StatCard label="Đang chạy" value={data.runningEquipment} icon={Activity} tone="emerald" />
        <StatCard label="Tạm dừng" value={data.stoppedEquipment} icon={Gauge} tone="slate" />
        <StatCard
          label="Cảnh báo / Lỗi"
          value={`${data.warningEquipment} / ${data.faultEquipment}`}
          subtext={`${data.openAnomaliesCount} bất thường mở`}
          icon={AlertTriangle}
          tone="rose"
        />
        <StatCard
          label="Đang bảo trì"
          value={data.maintenanceEquipment}
          subtext={`${data.upcomingMaintenanceCount} lịch sắp đến hạn`}
          icon={Wrench}
          tone="amber"
        />
      </div>

      {/* Live Simulated Environment Metrics */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-4">
        <StatCard
          label="Nhiệt độ hiện tại"
          value={`${sensor.temperature ?? '—'} °C`}
          subtext={`Mục tiêu: ${cfg.targetTemperature ?? '—'} °C`}
          icon={Thermometer}
          tone="blue"
        />
        <StatCard
          label="Độ ẩm hiện tại"
          value={`${sensor.humidity ?? '—'} %`}
          subtext={`Ngoài trời: ${sensor.outdoorHumidity ?? '—'} %`}
          icon={Droplets}
          tone="blue"
        />
        <StatCard
          label="Chất lượng không khí"
          value={data.airQualityLabel || '—'}
          subtext={`CO2: ${sensor.co2 ?? '—'} ppm · AQI: ${sensor.airQualityIndex ?? '—'}`}
          icon={Flame}
          tone="amber"
        />
        <StatCard
          label="Mật độ khách (Occupancy)"
          value={`${sensor.occupancy ?? '—'} người`}
          subtext="Khu Shopping Area Tầng 3"
          icon={Users}
          tone="emerald"
        />
        <StatCard
          label="Công suất tức thời"
          value={`${sensor.energyConsumption ?? '—'} kWh`}
          subtext={`Tải lạnh: ${sensor.coolingLoad ?? '—'} kW`}
          icon={Zap}
          tone="rose"
        />
      </div>

      {/* Manager/Admin Energy Period & AI Optimization Efficiency Summary */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <StatCard
          label="Điện năng Ngày / Tuần (mô phỏng)"
          value={`${data.dailyEnergyKwh ?? 0} kWh`}
          subtext={`Tuần: ${data.weeklyEnergyKwh ?? 0} kWh · Tháng: ${data.monthlyEnergyKwh ?? 0} kWh`}
          icon={Zap}
          tone="amber"
        />
        <StatCard
          label="Hiệu quả tối ưu AI"
          value={`${data.aiOptimizationEfficiencyPct ?? 0}%`}
          subtext={`Đã áp dụng ${data.aiAppliedRecommendations ?? 0}/${data.aiTotalRecommendations ?? 0} đề xuất`}
          icon={Bot}
          tone="blue"
        />
        <StatCard
          label="Tiết kiệm ước tính (mô phỏng)"
          value={`${data.estimatedEnergySavedKwh ?? 0} kWh`}
          subtext={data.energySavingsNote || 'Giá trị ước tính từ mô phỏng, không phải số liệu thực tế'}
          icon={TrendingDown}
          tone="emerald"
        />
        <StatCard
          label="Trạng thái tối ưu"
          value={sim.aiDegraded ? 'Fallback' : 'Ổn định'}
          subtext="Tổng hợp trực tiếp từ DB mô phỏng"
          icon={Leaf}
          tone={sim.aiDegraded ? 'amber' : 'emerald'}
        />
      </div>

      {/* Charts */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card
          title={`Điện năng tiêu thụ (${period === 'DAY' ? 'Theo ngày' : period === 'WEEK' ? 'Theo tuần' : 'Theo tháng'})`}
          subtitle={data.energySavingsNote || 'Giá trị ước tính từ mô phỏng, không phải số liệu thực tế'}
        >
          <div className="h-72">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={energySeries}>
                <CartesianGrid strokeDasharray="3 3" stroke="#d4f3f8" />
                <XAxis dataKey="label" tick={{ fontSize: 11 }} />
                <YAxis unit=" kWh" tick={{ fontSize: 11 }} width={64} />
                <Tooltip />
                <Legend />
                <Bar dataKey="energyNum" name="Tiêu thụ mô phỏng (kWh)" fill="#007d9c" radius={[4, 4, 0, 0]} isAnimationActive={false} />
                <Bar dataKey="baselineNum" name="Mức nền ước tính không AI (kWh)" fill="#cbd5e1" radius={[4, 4, 0, 0]} isAnimationActive={false} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </Card>

        <Card title="Nhiệt độ thực tế vs Nhiệt độ mục tiêu (°C)" subtitle="Dữ liệu mô phỏng theo thời gian">
          <div className="h-72">
            <ResponsiveContainer width="100%" height="100%">
              <LineChart data={chartData}>
                <CartesianGrid strokeDasharray="3 3" stroke="#d4f3f8" />
                <XAxis dataKey="timeLabel" tick={{ fontSize: 11 }} />
                <YAxis domain={[16, 36]} unit="°C" tick={{ fontSize: 11 }} width={52} />
                <Tooltip />
                <Legend />
                <Line type="monotone" dataKey="tempNum" name="Thực tế (°C)" stroke="#007d9c" strokeWidth={2} dot={false} isAnimationActive={false} />
                <Line type="monotone" dataKey="targetNum" name="Mục tiêu (°C)" stroke="#16A34A" strokeDasharray="5 5" strokeWidth={2} dot={false} isAnimationActive={false} />
              </LineChart>
            </ResponsiveContainer>
          </div>
        </Card>

        <Card title="Lịch sử Độ ẩm (%) & Điện năng tức thời (kWh)" subtitle="Theo dõi tải vận hành hệ thống HVAC">
          <div className="h-72">
            <ResponsiveContainer width="100%" height="100%">
              <AreaChart data={chartData}>
                <CartesianGrid strokeDasharray="3 3" stroke="#d4f3f8" />
                <XAxis dataKey="timeLabel" tick={{ fontSize: 11 }} />
                <YAxis tick={{ fontSize: 11 }} width={48} />
                <Tooltip />
                <Legend />
                <Area type="monotone" dataKey="humNum" name="Độ ẩm (%)" stroke="#0891b2" fill="#d4f3f8" isAnimationActive={false} />
                <Area type="monotone" dataKey="energyNum" name="Điện năng (kWh)" stroke="#D97706" fill="#fef3c7" isAnimationActive={false} />
              </AreaChart>
            </ResponsiveContainer>
          </div>
        </Card>

        <Card title="Nồng độ CO2 (ppm) & Occupancy (người)" subtitle="Ảnh hưởng của mật độ khách và thông gió">
          <div className="h-72">
            <ResponsiveContainer width="100%" height="100%">
              <LineChart data={chartData}>
                <CartesianGrid strokeDasharray="3 3" stroke="#d4f3f8" />
                <XAxis dataKey="timeLabel" tick={{ fontSize: 11 }} />
                <YAxis yAxisId="left" tick={{ fontSize: 11 }} width={52} />
                <YAxis yAxisId="right" orientation="right" tick={{ fontSize: 11 }} width={44} />
                <Tooltip />
                <Legend />
                <Line yAxisId="left" type="monotone" dataKey="co2" name="CO2 (ppm)" stroke="#DC2626" strokeWidth={2} dot={false} isAnimationActive={false} />
                <Line yAxisId="right" type="monotone" dataKey="occupancy" name="Occupancy (người)" stroke="#164e63" strokeWidth={2} dot={false} isAnimationActive={false} />
              </LineChart>
            </ResponsiveContainer>
          </div>
        </Card>
      </div>

      {/* AI Adjustment & Operation History */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card
          title="Lịch sử AI Điều chỉnh & Đề xuất"
          action={
            !isTechnicianOnly && (
              <Link to={`${basePrefix}/ai`}>
                <Button size="sm" variant="secondary">Mở trang AI</Button>
              </Link>
            )
          }
        >
          <DataTable
            compact
            data={data.recentRecommendations || []}
            emptyTitle="Chưa có đề xuất AI nào"
            columns={[
              {
                key: 'createdAt',
                title: 'Thời gian',
                className: 'whitespace-nowrap',
                tdClassName: 'whitespace-nowrap text-xs',
                render: (r) => formatDateTime(r.createdAt),
              },
              {
                key: 'recommendedMode',
                title: 'Đề xuất',
                render: (r) => (
                  <div>
                    <div className="font-semibold text-ocean-text">
                      {r.recommendedMode} · {r.targetTemperature}°C
                    </div>
                    <div className="text-xs text-ocean-text/60 truncate max-w-[200px]" title={r.explanation}>
                      {r.explanation}
                    </div>
                  </div>
                ),
              },
              {
                key: 'status',
                title: 'Trạng thái',
                className: 'whitespace-nowrap',
                tdClassName: 'whitespace-nowrap',
                render: (r) => {
                  const m = HVAC_RECOMMENDATION_STATUS_META[r.status] || { label: r.status, variant: 'neutral' };
                  return <Badge variant={m.variant}>{m.label}</Badge>;
                },
              },
            ]}
          />
        </Card>

        <Card title="Lịch sử Hoạt động Vận hành" subtitle="Các lần thay đổi cấu hình & điều khiển">
          <DataTable
            compact
            data={data.recentOperations || []}
            emptyTitle="Chưa có lịch sử hoạt động"
            columns={[
              {
                key: 'createdAt',
                title: 'Thời gian',
                className: 'whitespace-nowrap',
                tdClassName: 'whitespace-nowrap text-xs',
                render: (o) => formatDateTime(o.createdAt),
              },
              {
                key: 'decisionSource',
                title: 'Nguồn',
                className: 'whitespace-nowrap',
                tdClassName: 'whitespace-nowrap font-semibold text-xs',
              },
              { key: 'explanation', title: 'Chi tiết điều chỉnh' },
            ]}
          />
        </Card>
      </div>

      {/* Anomalies & Resolution Status */}
      <Card title="Danh sách Cảnh báo & Tình trạng xử lý" subtitle="Cập nhật trực tiếp từ hệ thống phát hiện bất thường">
        <DataTable
          compact
          data={anomaliesList}
          emptyTitle="Không có cảnh báo bất thường nào"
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
            { key: 'anomalyType', title: 'Loại bất thường', className: 'whitespace-nowrap', tdClassName: 'whitespace-nowrap font-semibold' },
            { key: 'description', title: 'Mô tả' },
            {
              key: 'status',
              title: 'Tình trạng',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (a) => {
                const m = HVAC_ANOMALY_STATUS_META[a.status] || { label: a.status, variant: 'neutral' };
                return <Badge variant={m.variant}>{m.label}</Badge>;
              },
            },
            { key: 'detectedAt', title: 'Phát hiện lúc', className: 'whitespace-nowrap', tdClassName: 'whitespace-nowrap text-xs', render: (a) => formatDateTime(a.detectedAt) },
            {
              key: 'actions',
              title: 'Xử lý',
              className: 'whitespace-nowrap text-right',
              tdClassName: 'whitespace-nowrap text-right',
              render: (a) => (
                <div className="inline-flex gap-1.5">
                  {a.status === 'OPEN' && (
                    <Button size="sm" variant="secondary" loading={busyId === a.id} onClick={() => handleAnomalyStatus(a.id, 'ACKNOWLEDGED')}>
                      Tiếp nhận
                    </Button>
                  )}
                  {a.status !== 'RESOLVED' && (
                    <Button size="sm" variant="success" loading={busyId === a.id} onClick={() => handleAnomalyStatus(a.id, 'RESOLVED')}>
                      Đã xử lý
                    </Button>
                  )}
                </div>
              ),
            },
          ]}
        />
      </Card>
    </div>
  );
}
