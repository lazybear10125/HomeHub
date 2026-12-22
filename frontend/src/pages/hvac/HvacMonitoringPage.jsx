import { useEffect, useState } from 'react';
import { FastForward, Play, RefreshCw, RotateCcw, Square } from 'lucide-react';
import { CartesianGrid, Legend, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { hvacApi } from '../../services/endpoints';
import { useAuth } from '../../contexts/auth-context';
import { useToast } from '../../contexts/toast-context';
import { extractApiError, formatDateTime } from '../../utils/formatters';
import {
  formatShortTime,
  HVAC_ANOMALY_SEVERITY_META,
  HVAC_ANOMALY_STATUS_META,
  HVAC_LEVEL_LABELS,
  HVAC_OPERATING_MODE_LABELS,
  HVAC_OPERATING_STATUS_META,
  HVAC_SCENARIO_LABELS,
} from '../../utils/hvac-helpers';
import { Badge, Button, Card, ErrorState, LoadingState, Select, StatCard } from '../../components/ui';
import { DataTable } from '../../components/data-table';

export function HvacMonitoringPage() {
  const toast = useToast();
  const { hasAnyRole } = useAuth();
  const canControl = hasAnyRole(['ADMIN', 'MANAGER']);

  const [state, setState] = useState(null);
  const [history, setHistory] = useState([]);
  const [anomalies, setAnomalies] = useState([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [busyAnomalyId, setBusyAnomalyId] = useState(null);
  const [error, setError] = useState('');

  const load = async (silent = false) => {
    if (!silent) setLoading(true);
    setError('');
    try {
      const [st, hist, anomPage] = await Promise.all([
        hvacApi.currentState(),
        hvacApi.sensorData({ limit: 30 }),
        hvacApi.anomalies({ page: 0, size: 10 }),
      ]);
      setState(st);
      setHistory(hist || []);
      setAnomalies(anomPage?.content || []);
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      if (!silent) setLoading(false);
    }
  };

  useEffect(() => {
    load(false);
  }, []);

  useEffect(() => {
    if (state?.simulationStatus !== 'RUNNING') return undefined;
    const timer = window.setInterval(() => load(true), 4000);
    return () => window.clearInterval(timer);
  }, [state?.simulationStatus]);

  const runAction = async (fn, msg) => {
    setBusy(true);
    try {
      await fn();
      if (msg) toast.success(msg);
      await load(true);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setBusy(false);
    }
  };

  const handleAnomalyStatus = async (id, status) => {
    setBusyAnomalyId(id);
    try {
      await hvacApi.updateAnomalyStatus(id, status);
      toast.success('Đã cập nhật trạng thái cảnh báo bất thường');
      await load(true);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setBusyAnomalyId(null);
    }
  };

  if (loading && !state) return <LoadingState message="Đang tải dữ liệu giám sát HVAC..." />;
  if (error && !state) return <ErrorState message={error} onRetry={() => load(false)} />;
  if (!state) return null;

  const sensor = state.latestSensor || {};
  const cfg = state.configuration || {};
  const opMeta = HVAC_OPERATING_STATUS_META[sensor.operatingStatus] || { label: sensor.operatingStatus, variant: 'neutral' };

  const chartData = history.map((h) => ({
    ...h,
    timeLabel: formatShortTime(h.recordedAt),
    tempNum: Number(h.temperature),
    targetNum: Number(h.targetTemperature),
    humNum: Number(h.humidity),
    energyNum: Number(h.energyConsumption),
  }));

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <h1 className="text-2xl font-semibold text-ocean-text">Giám sát HVAC & Simulator</h1>
            <Badge variant={state.simulationStatus === 'RUNNING' ? 'success' : 'neutral'}>
              {state.simulationStatus === 'RUNNING' ? 'Simulation đang chạy' : 'Simulation đang dừng'}
            </Badge>
            <Badge variant={opMeta.variant}>HVAC: {opMeta.label}</Badge>
          </div>
          <p className="text-sm text-ocean-text/65 mt-1">
            Tầng 3 – Khu thương mại và giải trí · Tick #{state.tickCount} · Chế độ: {HVAC_OPERATING_MODE_LABELS[cfg.operatingMode] || cfg.operatingMode} · Quạt: {HVAC_LEVEL_LABELS[cfg.fanLevel] || cfg.fanLevel} · Thông gió: {HVAC_LEVEL_LABELS[cfg.ventilationLevel] || cfg.ventilationLevel}
          </p>
        </div>

        <Button variant="secondary" onClick={() => load(false)} loading={loading}>
          <RefreshCw className="h-4 w-4" /> Làm mới
        </Button>
      </div>

      {canControl && (
        <Card title="Điều khiển Simulation (Mô phỏng phần mềm)">
          <div className="flex flex-wrap items-center gap-3">
            {state.simulationStatus === 'RUNNING' ? (
              <Button variant="danger" loading={busy} onClick={() => runAction(hvacApi.stopSimulation, 'Đã tạm dừng simulation')}>
                <Square className="h-4 w-4" /> Dừng Simulation
              </Button>
            ) : (
              <Button variant="success" loading={busy} onClick={() => runAction(hvacApi.startSimulation, 'Đã bật simulation')}>
                <Play className="h-4 w-4" /> Bật Simulation
              </Button>
            )}
            <Button variant="secondary" loading={busy} onClick={() => runAction(hvacApi.stepSimulation, 'Đã tiến thêm 1 bước mô phỏng')}>
              <FastForward className="h-4 w-4" /> Chạy 1 bước (+tick)
            </Button>
            <Button variant="secondary" loading={busy} onClick={() => runAction(hvacApi.resetSimulation, 'Đã đặt lại dữ liệu mô phỏng')}>
              <RotateCcw className="h-4 w-4" /> Reset mô phỏng
            </Button>

            <div className="flex items-center gap-2 ml-auto flex-wrap">
              <Select
                value={state.simulationSpeed}
                onChange={(e) => runAction(() => hvacApi.updateSpeed(Number(e.target.value)), 'Đã cập nhật tốc độ')}
                className="w-32"
              >
                <option value={1}>Tốc độ 1x</option>
                <option value={2}>Tốc độ 2x</option>
                <option value={5}>Tốc độ 5x</option>
                <option value={10}>Tốc độ 10x</option>
              </Select>
              <Select
                value={state.scenario}
                onChange={(e) => runAction(() => hvacApi.updateScenario(e.target.value), 'Đã đổi kịch bản mô phỏng')}
                className="w-64"
              >
                {Object.entries(HVAC_SCENARIO_LABELS).map(([k, v]) => (
                  <option key={k} value={k}>{v}</option>
                ))}
              </Select>
            </div>
          </div>
        </Card>
      )}

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <StatCard label="Nhiệt độ / Mục tiêu" value={`${sensor.temperature ?? '—'} / ${cfg.targetTemperature ?? '—'} °C`} subtext={`Ngoài trời: ${sensor.outdoorTemperature ?? '—'} °C`} tone="blue" />
        <StatCard label="Độ ẩm / Ngoài trời" value={`${sensor.humidity ?? '—'} / ${sensor.outdoorHumidity ?? '—'} %`} tone="blue" />
        <StatCard label="CO2 / AQI" value={`${sensor.co2 ?? '—'} ppm`} subtext={`AQI: ${sensor.airQualityIndex ?? '—'} · ${sensor.occupancy ?? 0} người`} tone="amber" />
        <StatCard label="Điện năng / Tải lạnh" value={`${sensor.energyConsumption ?? '—'} kWh`} subtext={`Cooling Load: ${sensor.coolingLoad ?? '—'} kW`} tone="rose" />
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card title="Biến thiên Nhiệt độ & Độ ẩm">
          <div className="h-72">
            <ResponsiveContainer width="100%" height="100%">
              <LineChart data={chartData}>
                <CartesianGrid strokeDasharray="3 3" stroke="#d4f3f8" />
                <XAxis dataKey="timeLabel" tick={{ fontSize: 11 }} />
                <YAxis tick={{ fontSize: 11 }} width={44} />
                <Tooltip />
                <Legend />
                <Line type="monotone" dataKey="tempNum" name="Nhiệt độ (°C)" stroke="#007d9c" strokeWidth={2} dot={false} isAnimationActive={false} />
                <Line type="monotone" dataKey="targetNum" name="Mục tiêu (°C)" stroke="#16A34A" strokeDasharray="5 5" dot={false} isAnimationActive={false} />
                <Line type="monotone" dataKey="humNum" name="Độ ẩm (%)" stroke="#0891b2" strokeWidth={1.5} dot={false} isAnimationActive={false} />
              </LineChart>
            </ResponsiveContainer>
          </div>
        </Card>

        <Card title="Biến thiên CO2 & Điện năng tiêu thụ">
          <div className="h-72">
            <ResponsiveContainer width="100%" height="100%">
              <LineChart data={chartData}>
                <CartesianGrid strokeDasharray="3 3" stroke="#d4f3f8" />
                <XAxis dataKey="timeLabel" tick={{ fontSize: 11 }} />
                <YAxis yAxisId="left" tick={{ fontSize: 11 }} width={52} />
                <YAxis yAxisId="right" orientation="right" tick={{ fontSize: 11 }} width={48} />
                <Tooltip />
                <Legend />
                <Line yAxisId="left" type="monotone" dataKey="co2" name="CO2 (ppm)" stroke="#DC2626" strokeWidth={2} dot={false} isAnimationActive={false} />
                <Line yAxisId="right" type="monotone" dataKey="energyNum" name="Điện năng (kWh)" stroke="#D97706" strokeWidth={2} dot={false} isAnimationActive={false} />
              </LineChart>
            </ResponsiveContainer>
          </div>
        </Card>
      </div>

      <Card title="Cảnh báo bất thường do AI phát hiện" subtitle="Theo dõi và cập nhật trạng thái xử lý sự cố kỹ thuật">
        <DataTable
          compact
          data={anomalies}
          emptyTitle="Chưa có cảnh báo bất thường nào"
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
            { key: 'recommendation', title: 'Khuyến nghị xử lý' },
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
              title: 'Xử lý',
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
    </div>
  );
}
