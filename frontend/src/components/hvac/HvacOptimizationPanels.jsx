import { formatDateTime } from '../../utils/formatters';
import {
  HVAC_ANOMALY_SEVERITY_META,
  HVAC_ANOMALY_STATUS_META,
  HVAC_ANOMALY_TYPE_LABELS,
  HVAC_DECISION_SOURCE_LABELS,
  HVAC_LEVEL_LABELS,
  HVAC_OPERATING_MODE_LABELS,
} from '../../utils/hvac-helpers';
import { Badge, Button, Card, Input, Select } from '../ui';
import { DataTable, Pagination } from '../data-table';

export function HvacOptimizationPanels({
  CheckCircle2,
  HVAC_RECOMMENDATION_STATUS_META,
  anomPage,
  anomTotalElements,
  anomTotalPages,
  anomalies,
  busy,
  canOperateAi,
  cfgForm,
  handleAnomalyStatus,
  handleSaveConfig,
  history,
  historyPage,
  historyTotalElements,
  historyTotalPages,
  isAdmin,
  loadAll,
  opLogs,
  setCfgForm,
}) {
  return (
    <>
      {/* Safety Rules & Manual Configuration */}
      {cfgForm && canOperateAi && (
        <Card
          title="Cấu hình vận hành & Safety Rules"
          subtitle="Giới hạn an toàn ngăn AI hoặc người dùng thiết lập vượt ngưỡng"
        >
          <form onSubmit={handleSaveConfig} className="space-y-4">
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
              <Select
                label="Chế độ vận hành"
                value={cfgForm.operatingMode}
                onChange={(e) => setCfgForm({ ...cfgForm, operatingMode: e.target.value })}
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
                value={cfgForm.targetTemperature}
                onChange={(e) => setCfgForm({ ...cfgForm, targetTemperature: e.target.value })}
              />
              <Select
                label="Mức quạt"
                value={cfgForm.fanLevel}
                onChange={(e) => setCfgForm({ ...cfgForm, fanLevel: e.target.value })}
              >
                {Object.entries(HVAC_LEVEL_LABELS).map(([k, v]) => (
                  <option key={k} value={k}>
                    {v}
                  </option>
                ))}
              </Select>
              <Select
                label="Mức thông gió"
                value={cfgForm.ventilationLevel}
                onChange={(e) => setCfgForm({ ...cfgForm, ventilationLevel: e.target.value })}
              >
                {Object.entries(HVAC_LEVEL_LABELS).map(([k, v]) => (
                  <option key={k} value={k}>
                    {v}
                  </option>
                ))}
              </Select>
            </div>

            {isAdmin && (
              <div className="grid grid-cols-2 sm:grid-cols-4 lg:grid-cols-6 gap-3 pt-2 border-t border-ocean-border/10">
                <Input
                  label="Min Temp (°C)"
                  type="number"
                  step="0.5"
                  value={cfgForm.minTargetTemp}
                  onChange={(e) => setCfgForm({ ...cfgForm, minTargetTemp: e.target.value })}
                />
                <Input
                  label="Max Temp (°C)"
                  type="number"
                  step="0.5"
                  value={cfgForm.maxTargetTemp}
                  onChange={(e) => setCfgForm({ ...cfgForm, maxTargetTemp: e.target.value })}
                />
                <Input
                  label="Max Độ ẩm (%)"
                  type="number"
                  value={cfgForm.maxHumidity}
                  onChange={(e) => setCfgForm({ ...cfgForm, maxHumidity: e.target.value })}
                />
                <Input
                  label="Max CO2 (ppm)"
                  type="number"
                  value={cfgForm.maxCo2}
                  onChange={(e) => setCfgForm({ ...cfgForm, maxCo2: e.target.value })}
                />
                <Input
                  label="Max Điện (kWh)"
                  type="number"
                  value={cfgForm.maxEnergyConsumption}
                  onChange={(e) => setCfgForm({ ...cfgForm, maxEnergyConsumption: e.target.value })}
                />
                <Input
                  label="AI Interval (giây)"
                  type="number"
                  min={5}
                  value={cfgForm.aiDecisionIntervalSeconds}
                  onChange={(e) =>
                    setCfgForm({ ...cfgForm, aiDecisionIntervalSeconds: e.target.value })
                  }
                />
              </div>
            )}

            <div className="flex justify-end">
              <Button type="submit" loading={busy === 'CONFIG'}>
                Lưu cấu hình & Safety Rules
              </Button>
            </div>
          </form>
        </Card>
      )}

      {/* Anomalies & Optimization History */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card title="Cảnh báo bất thường HVAC">
          <DataTable
            compact
            data={anomalies}
            emptyTitle="Chưa phát hiện bất thường nào"
            columns={[
              {
                key: 'severity',
                title: 'Mức độ',
                className: 'whitespace-nowrap',
                tdClassName: 'whitespace-nowrap',
                render: (a) => {
                  const m = HVAC_ANOMALY_SEVERITY_META[a.severity] || {
                    label: a.severity,
                    variant: 'neutral',
                  };
                  return <Badge variant={m.variant}>{m.label}</Badge>;
                },
              },
              {
                key: 'description',
                title: 'Chi tiết & Gợi ý',
                render: (a) => (
                  <div className="text-xs space-y-0.5">
                    <div className="font-semibold text-ocean-text">
                      {HVAC_ANOMALY_TYPE_LABELS[a.anomalyType] || a.anomalyType}
                    </div>
                    <div>{a.description}</div>
                    {a.recommendation && (
                      <div className="text-ocean-primary-strong">→ {a.recommendation}</div>
                    )}
                  </div>
                ),
              },
              {
                key: 'status',
                title: 'Trạng thái',
                className: 'whitespace-nowrap',
                tdClassName: 'whitespace-nowrap',
                render: (a) => {
                  const m = HVAC_ANOMALY_STATUS_META[a.status] || {
                    label: a.status,
                    variant: 'neutral',
                  };
                  return (
                    <div className="space-y-1">
                      <Badge variant={m.variant}>{m.label}</Badge>
                      {a.status !== 'RESOLVED' && (
                        <div>
                          <Button
                            size="sm"
                            variant="ghost"
                            className="!px-1.5 !py-0.5 text-[11px]"
                            onClick={() => handleAnomalyStatus(a.id, 'RESOLVED')}
                          >
                            <CheckCircle2 className="h-3 w-3" /> Đóng
                          </Button>
                        </div>
                      )}
                    </div>
                  );
                },
              },
            ]}
          />
          <Pagination
            page={anomPage}
            totalPages={anomTotalPages}
            totalElements={anomTotalElements}
            onPageChange={(p) => loadAll(historyPage, p)}
          />
        </Card>

        <Card title="Lịch sử đề xuất & Tối ưu AI">
          <DataTable
            compact
            data={history}
            emptyTitle="Chưa có lịch sử đề xuất AI"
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
                title: 'Cấu hình đề xuất',
                render: (r) => (
                  <div className="text-xs">
                    <div className="font-semibold">
                      {HVAC_OPERATING_MODE_LABELS[r.recommendedMode] || r.recommendedMode} ·{' '}
                      {r.targetTemperature}°C ({r.sourceEngine})
                    </div>
                    <div className="text-ocean-text/70 line-clamp-2">{r.explanation}</div>
                  </div>
                ),
              },
              {
                key: 'status',
                title: 'Trạng thái',
                className: 'whitespace-nowrap',
                tdClassName: 'whitespace-nowrap',
                render: (r) => {
                  const m = HVAC_RECOMMENDATION_STATUS_META[r.status] || {
                    label: r.status,
                    variant: 'neutral',
                  };
                  return <Badge variant={m.variant}>{m.label}</Badge>;
                },
              },
            ]}
          />
          <Pagination
            page={historyPage}
            totalPages={historyTotalPages}
            totalElements={historyTotalElements}
            onPageChange={(p) => loadAll(p, anomPage)}
          />
        </Card>
      </div>

      <Card title="Nhật ký quyết định vận hành (Operation History)">
        <DataTable
          compact
          data={opLogs}
          emptyTitle="Chưa có nhật ký vận hành"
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
              render: (o) => HVAC_DECISION_SOURCE_LABELS[o.decisionSource] || o.decisionSource,
            },
            {
              key: 'actorUsername',
              title: 'Người thực hiện',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap text-xs',
              render: (o) => o.actorUsername || 'SYSTEM',
            },
            { key: 'explanation', title: 'Nội dung' },
          ]}
        />
      </Card>
    </>
  );
}
