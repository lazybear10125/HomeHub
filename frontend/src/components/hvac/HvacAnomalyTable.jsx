import { formatDateTime } from '../../utils/formatters';
import {
  HVAC_ANOMALY_SEVERITY_META,
  HVAC_ANOMALY_STATUS_META,
  HVAC_ANOMALY_TYPE_LABELS,
} from '../../utils/hvac-helpers';
import { Badge, Button } from '../ui';
import { DataTable } from '../data-table';

export function HvacAnomalyTable({
  anomalies = [],
  busyId = null,
  onUpdateStatus,
  emptyTitle = 'Chưa ghi nhận cảnh báo bất thường nào',
  showRecommendation = true,
}) {
  const columns = [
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
      key: 'anomalyType',
      title: 'Loại bất thường',
      className: 'whitespace-nowrap',
      tdClassName: 'whitespace-nowrap font-semibold',
      render: (a) => HVAC_ANOMALY_TYPE_LABELS[a.anomalyType] || a.anomalyType,
    },
    { key: 'description', title: 'Mô tả' },
  ];

  if (showRecommendation) {
    columns.push({ key: 'recommendation', title: 'Khuyến nghị xử lý' });
  }

  columns.push(
    {
      key: 'status',
      title: 'Tình trạng',
      className: 'whitespace-nowrap',
      tdClassName: 'whitespace-nowrap',
      render: (a) => {
        const m = HVAC_ANOMALY_STATUS_META[a.status] || {
          label: a.status,
          variant: 'neutral',
        };
        return <Badge variant={m.variant}>{m.label}</Badge>;
      },
    },
    {
      key: 'detectedAt',
      title: 'Phát hiện lúc',
      className: 'whitespace-nowrap',
      tdClassName: 'whitespace-nowrap text-xs',
      render: (a) => formatDateTime(a.detectedAt),
    },
    {
      key: 'actions',
      title: 'Xử lý',
      className: 'whitespace-nowrap text-right',
      tdClassName: 'whitespace-nowrap text-right',
      render: (a) => (
        <div className="inline-flex gap-1.5">
          {a.status === 'OPEN' && (
            <Button
              size="sm"
              variant="secondary"
              loading={busyId === a.id}
              onClick={() => onUpdateStatus(a.id, 'ACKNOWLEDGED')}
            >
              Tiếp nhận
            </Button>
          )}
          {a.status !== 'RESOLVED' && (
            <Button
              size="sm"
              variant="success"
              loading={busyId === a.id}
              onClick={() => onUpdateStatus(a.id, 'RESOLVED')}
            >
              Đã xử lý
            </Button>
          )}
        </div>
      ),
    },
  );

  return <DataTable compact data={anomalies} emptyTitle={emptyTitle} columns={columns} />;
}
