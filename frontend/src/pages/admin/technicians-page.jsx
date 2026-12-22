import { useEffect, useState } from 'react';
import { dashboardApi, usersApi } from '../../services/endpoints';
import { COMMON_STATUS_META, extractApiError } from '../../utils/formatters';
import { Badge, Card } from '../../components/ui';
import { DataTable } from '../../components/data-table';

export function TechniciansPage() {
  const [techs, setTechs] = useState([]);
  const [perfMap, setPerfMap] = useState({});
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const [techList, dash] = await Promise.all([usersApi.technicians(), dashboardApi.admin()]);
      setTechs(techList || []);
      const map = {};
      (dash?.technicianPerformance || []).forEach((p) => {
        map[p.technicianId] = p;
      });
      setPerfMap(map);
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold text-ocean-text">Đội ngũ kỹ thuật viên</h1>
        <p className="text-sm text-ocean-text/65 mt-1">Theo dõi danh sách và khối lượng công việc của kỹ thuật viên</p>
      </div>

      <Card>
        <DataTable
          data={techs}
          loading={loading}
          error={error}
          onRetry={load}
          columns={[
            { key: 'fullName', title: 'Họ tên', render: (t) => <span className="font-semibold">{t.fullName}</span> },
            { key: 'username', title: 'Tài khoản' },
            { key: 'phone', title: 'Điện thoại', render: (t) => t.phone || '—' },
            { key: 'email', title: 'Email', render: (t) => t.email || '—' },
            { key: 'assigned', title: 'Việc hiện tại', render: (t) => perfMap[t.id]?.assignedCount || 0 },
            { key: 'inProgress', title: 'Đang xử lý', render: (t) => perfMap[t.id]?.inProgressCount || 0 },
            { key: 'done', title: 'Đã hoàn thành', render: (t) => perfMap[t.id]?.resolvedOrClosedCount || 0 },
            {
              key: 'status',
              title: 'Trạng thái',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (t) => {
                const m = COMMON_STATUS_META[t.status] || { label: t.status, variant: 'neutral' };
                return <Badge variant={m.variant}>{m.label}</Badge>;
              },
            },
          ]}
        />
      </Card>
    </div>
  );
}
