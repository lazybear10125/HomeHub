import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { AlertTriangle, CheckCircle2, Clock, Wrench } from 'lucide-react';
import { dashboardApi } from '../../services/endpoints';
import { extractApiError } from '../../utils/formatters';
import { Button, Card, ErrorState, LoadingState, StatCard } from '../../components/ui';

export function TechnicianDashboardPage() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      setData(await dashboardApi.technician());
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  if (loading) return <LoadingState />;
  if (error) return <ErrorState message={error} onRetry={load} />;
  if (!data) return null;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Dashboard Kỹ Thuật Viên</h1>
          <p className="text-sm text-ocean-text/65 mt-1">Theo dõi nhiệm vụ sửa chữa và xử lý sự cố được phân công</p>
        </div>
        <Link to="/technician/tasks">
          <Button>Xem danh sách công việc</Button>
        </Link>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <StatCard label="Chờ tiếp nhận" value={data.assignedCount} icon={Wrench} tone="blue" />
        <StatCard label="Đang xử lý" value={data.inProgressCount} icon={Clock} tone="amber" />
        <StatCard label="Hoàn thành" value={data.completedCount} icon={CheckCircle2} tone="emerald" />
        <StatCard label="Quá hạn" value={data.overdueCount} icon={AlertTriangle} tone="rose" />
      </div>

      <Card title="Hướng dẫn quy trình xử lý">
        <ol className="list-decimal pl-5 space-y-2 text-sm text-ocean-text/75">
          <li>Mở danh sách công việc được giao và nhấn <strong>Tiếp nhận</strong>.</li>
          <li>Cập nhật trạng thái sang <strong>Đang xử lý</strong> khi bắt đầu kiểm tra hiện trường.</li>
          <li>Đính kèm ảnh trước/sau khi sửa chữa và báo cáo kết quả để chuyển trạng thái <strong>Đã xử lý</strong>.</li>
        </ol>
      </Card>
    </div>
  );
}
