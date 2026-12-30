import { useCallback, useEffect, useState } from 'react';
import {
  Bot,
  Check,
  CheckCircle2,
  Play,
  RefreshCw,
  ShieldCheck,
  Sparkles,
  Square,
} from 'lucide-react';
import { hvacApi } from '../../services/endpoints';
import { useAuth } from '../../contexts/auth-context';
import { useToast } from '../../contexts/toast-context';
import { extractApiError } from '../../utils/formatters';
import {
  HVAC_CONTROL_MODE_META,
  HVAC_LEVEL_LABELS,
  HVAC_OPERATING_MODE_LABELS,
  HVAC_RECOMMENDATION_STATUS_META,
  HVAC_SCENARIO_LABELS,
} from '../../utils/hvac-helpers';
import { Badge, Button, Card, ErrorState, LoadingState } from '../../components/ui';
import { HvacOptimizationPanels } from '../../components/hvac/HvacOptimizationPanels';

export function HvacAiOptimizationPage() {
  const toast = useToast();
  const { hasAnyRole } = useAuth();
  const isAdmin = hasAnyRole(['ADMIN']);
  const canOperateAi = hasAnyRole(['ADMIN', 'MANAGER']);

  const [state, setState] = useState(null);
  const [analysis, setAnalysis] = useState(null);
  const [history, setHistory] = useState([]);
  const [historyPage, setHistoryPage] = useState(0);
  const [historyTotalPages, setHistoryTotalPages] = useState(0);
  const [historyTotalElements, setHistoryTotalElements] = useState(0);
  const [anomalies, setAnomalies] = useState([]);
  const [anomPage, setAnomPage] = useState(0);
  const [anomTotalPages, setAnomTotalPages] = useState(0);
  const [anomTotalElements, setAnomTotalElements] = useState(0);
  const [opLogs, setOpLogs] = useState([]);

  const [cfgForm, setCfgForm] = useState(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState('');
  const [error, setError] = useState('');

  const loadAll = useCallback(async (hPage = 0, aPage = 0) => {
    setLoading(true);
    setError('');
    try {
      const [st, histRes, anomRes, opRes] = await Promise.all([
        hvacApi.currentState(),
        hvacApi.aiHistory({ page: hPage, size: 6 }),
        hvacApi.anomalies({ page: aPage, size: 6 }),
        hvacApi.operationHistory({ page: 0, size: 8 }),
      ]);
      setState(st);
      if (st?.configuration) {
        setCfgForm({
          operatingMode: st.configuration.operatingMode,
          targetTemperature: st.configuration.targetTemperature,
          fanLevel: st.configuration.fanLevel,
          ventilationLevel: st.configuration.ventilationLevel,
          minTargetTemp: st.configuration.minTargetTemp,
          maxTargetTemp: st.configuration.maxTargetTemp,
          maxHumidity: st.configuration.maxHumidity,
          maxCo2: st.configuration.maxCo2,
          maxFanLevel: st.configuration.maxFanLevel,
          allowedStartHour: st.configuration.allowedStartHour,
          allowedEndHour: st.configuration.allowedEndHour,
          maxEnergyConsumption: st.configuration.maxEnergyConsumption,
          aiDecisionIntervalSeconds: st.configuration.aiDecisionIntervalSeconds,
        });
      }
      setHistory(histRes.content || []);
      setHistoryPage(histRes.page || 0);
      setHistoryTotalPages(histRes.totalPages || 0);
      setHistoryTotalElements(histRes.totalElements || 0);

      setAnomalies(anomRes.content || []);
      setAnomPage(anomRes.page || 0);
      setAnomTotalPages(anomRes.totalPages || 0);
      setAnomTotalElements(anomRes.totalElements || 0);

      setOpLogs(opRes.content || []);
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadAll(0, 0);
  }, [loadAll]);

  const handleAnalyze = async () => {
    setBusy('ANALYZE');
    try {
      setAnalysis(await hvacApi.analyzeAi());
      toast.success('Đã hoàn tất phân tích môi trường HVAC');
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setBusy('');
    }
  };

  const handleRecommend = async () => {
    setBusy('RECOMMEND');
    try {
      const rec = await hvacApi.recommendAi();
      if (rec.status === 'INVALID') {
        toast.error(`Đề xuất bị Safety Rules từ chối: ${rec.safetyNote}`);
      } else if (rec.status === 'APPLIED') {
        toast.success('AI Tự động đã phân tích và áp dụng cấu hình tối ưu');
      } else {
        toast.success('AI đã tạo đề xuất mới, vui lòng xem và xác nhận áp dụng');
      }
      await loadAll(0, anomPage);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setBusy('');
    }
  };

  const handleApply = async (recommendationId) => {
    setBusy('APPLY');
    try {
      await hvacApi.applyAi(recommendationId);
      toast.success('Đã áp dụng cấu hình AI cho mô phỏng HVAC');
      await loadAll(0, anomPage);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setBusy('');
    }
  };

  const handleModeChange = async (mode) => {
    setBusy('MODE');
    try {
      await hvacApi.updateAiMode(mode);
      toast.success(`Đã chuyển sang chế độ ${mode}`);
      await loadAll(historyPage, anomPage);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setBusy('');
    }
  };

  const handleSaveConfig = async (e) => {
    e.preventDefault();
    setBusy('CONFIG');
    try {
      await hvacApi.updateConfiguration({
        ...cfgForm,
        targetTemperature: Number(cfgForm.targetTemperature),
        minTargetTemp: Number(cfgForm.minTargetTemp),
        maxTargetTemp: Number(cfgForm.maxTargetTemp),
        maxHumidity: Number(cfgForm.maxHumidity),
        maxCo2: Number(cfgForm.maxCo2),
        maxEnergyConsumption: Number(cfgForm.maxEnergyConsumption),
        aiDecisionIntervalSeconds: Number(cfgForm.aiDecisionIntervalSeconds),
      });
      toast.success('Đã lưu cấu hình vận hành & Safety Rules');
      await loadAll(historyPage, anomPage);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setBusy('');
    }
  };

  const handleAnomalyStatus = async (id, status) => {
    try {
      await hvacApi.updateAnomalyStatus(id, status);
      toast.success('Đã cập nhật trạng thái cảnh báo');
      await loadAll(historyPage, anomPage);
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  if (loading && !state) return <LoadingState message="Đang tải trung tâm AI Smart HVAC..." />;
  if (error && !state) return <ErrorState message={error} onRetry={() => loadAll(0, 0)} />;
  if (!state) return null;

  const cfg = state.configuration || {};
  const sensor = state.latestSensor || {};
  const latestRec = state.latestRecommendation;
  const controlMeta = HVAC_CONTROL_MODE_META[cfg.controlMode] || {
    label: cfg.controlMode,
    variant: 'neutral',
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <h1 className="text-2xl font-semibold text-ocean-text">AI Tối ưu Vận hành HVAC</h1>
            <Badge variant={controlMeta.variant}>{controlMeta.label}</Badge>
            {state.aiDegraded && <Badge variant="warning">AI Fallback (Rule-based)</Badge>}
          </div>
          <p className="text-sm text-ocean-text/65 mt-1">
            Kịch bản: <strong>{HVAC_SCENARIO_LABELS[state.scenario] || state.scenario}</strong> ·
            Mọi quyết định AI đều qua kiểm tra <strong>Safety Rules</strong> và chỉ áp dụng trên
            Simulator
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {canOperateAi && (
            <>
              <Button variant="secondary" loading={busy === 'ANALYZE'} onClick={handleAnalyze}>
                <Sparkles className="h-4 w-4" /> Phân tích môi trường
              </Button>
              <Button loading={busy === 'RECOMMEND'} onClick={handleRecommend}>
                <Bot className="h-4 w-4" /> AI Đề xuất tối ưu
              </Button>
            </>
          )}
          <Button
            variant="secondary"
            onClick={() => loadAll(historyPage, anomPage)}
            aria-label="Làm mới dữ liệu AI HVAC"
            title="Làm mới"
          >
            <RefreshCw className="h-4 w-4" />
          </Button>
        </div>
      </div>

      {/* Control Mode + Simulation Quick Bar */}
      <Card title="Chế độ điều khiển AI & Trạng thái hiện tại">
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-4 items-center">
          <div className="space-y-2">
            <div className="text-xs font-medium text-ocean-text/65 uppercase">
              Chế độ điều khiển
            </div>
            <div className="flex flex-wrap gap-2">
              {['MANUAL', 'AI_ASSISTED', 'AI_AUTOMATIC'].map((m) => (
                <Button
                  key={m}
                  size="sm"
                  variant={cfg.controlMode === m ? 'primary' : 'secondary'}
                  disabled={!canOperateAi || busy === 'MODE'}
                  onClick={() => handleModeChange(m)}
                >
                  {m === 'MANUAL' ? 'Thủ công' : m === 'AI_ASSISTED' ? 'AI Hỗ trợ' : 'AI Tự động'}
                </Button>
              ))}
            </div>
          </div>

          <div className="rounded-lg border border-ocean-border/15 bg-ocean-surface/50 p-3 text-xs space-y-1">
            <div className="font-semibold text-ocean-text">Môi trường mô phỏng hiện tại</div>
            <div>
              Nhiệt độ: <strong>{sensor.temperature} °C</strong> · Độ ẩm:{' '}
              <strong>{sensor.humidity}%</strong> · CO2: <strong>{sensor.co2} ppm</strong>
            </div>
            <div>
              Occupancy: <strong>{sensor.occupancy} người</strong> · Điện:{' '}
              <strong>{sensor.energyConsumption} kWh</strong>
            </div>
          </div>

          <div className="rounded-lg border border-ocean-border/15 bg-ocean-surface/50 p-3 text-xs space-y-1.5">
            <div className="flex items-center justify-between">
              <span className="font-semibold text-ocean-text">Cấu hình HVAC hiện tại</span>
              {canOperateAi &&
                (state.simulationStatus === 'RUNNING' ? (
                  <Button
                    size="sm"
                    variant="danger"
                    className="!py-1"
                    onClick={() =>
                      hvacApi.stopSimulation().then(() => loadAll(historyPage, anomPage))
                    }
                  >
                    <Square className="h-3 w-3" /> Dừng Sim
                  </Button>
                ) : (
                  <Button
                    size="sm"
                    variant="success"
                    className="!py-1"
                    onClick={() =>
                      hvacApi.startSimulation().then(() => loadAll(historyPage, anomPage))
                    }
                  >
                    <Play className="h-3 w-3" /> Bật Sim
                  </Button>
                ))}
            </div>
            <div>
              Chế độ:{' '}
              <strong>{HVAC_OPERATING_MODE_LABELS[cfg.operatingMode] || cfg.operatingMode}</strong>{' '}
              · Mục tiêu: <strong>{cfg.targetTemperature} °C</strong>
            </div>
            <div>
              Quạt: <strong>{HVAC_LEVEL_LABELS[cfg.fanLevel] || cfg.fanLevel}</strong> · Thông gió:{' '}
              <strong>{HVAC_LEVEL_LABELS[cfg.ventilationLevel] || cfg.ventilationLevel}</strong>
            </div>
          </div>
        </div>
      </Card>

      {/* AI Analysis + Latest Recommendation */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card
          title="Kết quả phân tích môi trường"
          subtitle="Đánh giá nhiệt độ, độ ẩm, CO2, mật độ và hiệu suất"
        >
          {analysis ? (
            <div className="space-y-3 text-sm">
              <p className="text-ocean-text font-medium">{analysis.summary}</p>
              <ul className="list-disc pl-5 space-y-1 text-xs text-ocean-text/80">
                {(analysis.findings || []).map((f, idx) => (
                  <li key={idx}>{f}</li>
                ))}
              </ul>
              <div className="rounded-lg bg-ocean-surface p-3 text-xs text-ocean-primary-strong">
                <strong>Gợi ý xử lý:</strong> {analysis.suggestedAction}
              </div>
            </div>
          ) : (
            <p className="text-sm text-ocean-text/65">
              Nhấn <strong>Phân tích môi trường</strong> để kiểm tra các chỉ số hiện tại.
            </p>
          )}
        </Card>

        <Card
          title="Đề xuất chiến lược AI gần nhất"
          action={
            latestRec &&
            latestRec.status === 'PENDING' &&
            canOperateAi && (
              <Button
                size="sm"
                loading={busy === 'APPLY'}
                onClick={() => handleApply(latestRec.id)}
              >
                <Check className="h-3.5 w-3.5" /> Xác nhận áp dụng
              </Button>
            )
          }
        >
          {latestRec ? (
            <div className="space-y-3 text-sm">
              <div className="flex flex-wrap items-center gap-2">
                <Badge
                  variant={
                    (HVAC_RECOMMENDATION_STATUS_META[latestRec.status] || { variant: 'neutral' })
                      .variant
                  }
                >
                  {
                    (
                      HVAC_RECOMMENDATION_STATUS_META[latestRec.status] || {
                        label: latestRec.status,
                      }
                    ).label
                  }
                </Badge>
                <Badge variant="info">Engine: {latestRec.sourceEngine}</Badge>
                {latestRec.confidence != null && (
                  <span className="text-xs text-ocean-text/65">
                    Độ tin cậy: {Math.round(Number(latestRec.confidence) * 100)}%
                  </span>
                )}
              </div>
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 text-xs bg-ocean-surface/60 p-3 rounded-lg">
                <div>
                  Chế độ:{' '}
                  <strong>
                    {HVAC_OPERATING_MODE_LABELS[latestRec.recommendedMode] ||
                      latestRec.recommendedMode}
                  </strong>
                </div>
                <div>
                  Nhiệt độ: <strong>{latestRec.targetTemperature} °C</strong>
                </div>
                <div>
                  Quạt:{' '}
                  <strong>{HVAC_LEVEL_LABELS[latestRec.fanLevel] || latestRec.fanLevel}</strong>
                </div>
                <div>
                  Thông gió:{' '}
                  <strong>
                    {HVAC_LEVEL_LABELS[latestRec.ventilationLevel] || latestRec.ventilationLevel}
                  </strong>
                </div>
              </div>
              <p className="text-ocean-text/85 text-xs leading-relaxed">{latestRec.explanation}</p>
              {latestRec.safetyNote && (
                <div className="flex items-center gap-1.5 text-xs text-ocean-primary-strong">
                  <ShieldCheck className="h-4 w-4 shrink-0" />
                  <span>Safety Rules: {latestRec.safetyNote}</span>
                </div>
              )}
            </div>
          ) : (
            <p className="text-sm text-ocean-text/65">
              Nhấn <strong>AI Đề xuất tối ưu</strong> để nhận cấu hình gợi ý.
            </p>
          )}
        </Card>
      </div>

      <HvacOptimizationPanels
        CheckCircle2={CheckCircle2}
        HVAC_RECOMMENDATION_STATUS_META={HVAC_RECOMMENDATION_STATUS_META}
        anomPage={anomPage}
        anomTotalElements={anomTotalElements}
        anomTotalPages={anomTotalPages}
        anomalies={anomalies}
        busy={busy}
        canOperateAi={canOperateAi}
        cfgForm={cfgForm}
        handleAnomalyStatus={handleAnomalyStatus}
        handleSaveConfig={handleSaveConfig}
        history={history}
        historyPage={historyPage}
        historyTotalElements={historyTotalElements}
        historyTotalPages={historyTotalPages}
        isAdmin={isAdmin}
        loadAll={loadAll}
        opLogs={opLogs}
        setCfgForm={setCfgForm}
      />
    </div>
  );
}
