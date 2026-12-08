import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Check, Eye } from 'lucide-react';
import { complaintsApi } from '../../services/endpoints';
import { useToast } from '../../contexts/toast-context';
import { COMPLAINT_STATUS_META, extractApiError, formatDateTime, PRIORITY_META } from '../../utils/formatters';
import { Badge, Button, Card, Checkbox } from '../../components/ui';
import { DataTable, Pagination } from '../../components/data-table';

export function TechnicianTasksPage() {
  const toast = useToast();
  const [tasks, setTasks] = useState([]);
  const [onlyCurrent, setOnlyCurrent] = useState(true);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async (targetPage = page) => {
    setLoading(true);
    setError('');
    try {
      const res = await complaintsApi.myTasks({ onlyCurrent, page: targetPage, size: 10 });
      setTasks(res.content || []);
      setPage(res.page);
      setTotalPages(res.totalPages);
      setTotalElements(res.totalElements);
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load(0);
  }, [onlyCurrent]);

  const handleAccept = async (assignmentId) => {
    try {
      await complaintsApi.acceptTask(assignmentId);
      toast.success('Đã tiếp nhận nhiệm vụ');
      load(page);
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Công việc được phân công</h1>
          <p className="text-sm text-ocean-text/65 mt-1">Danh sách sự cố và lịch sử nhiệm vụ của bản thân</p>
        </div>
        <Checkbox
          label="Chỉ hiện công việc đang phụ trách"
          checked={onlyCurrent}
          onChange={(e) => setOnlyCurrent(e.target.checked)}
        />
      </div>

      <Card>
        <DataTable
          data={tasks}
          loading={loading}
          error={error}
          onRetry={() => load(page)}
          columns={[
            { key: 'complaintCode', title: 'Mã sự cố', render: (t) => <strong className="text-ocean-primary-strong">{t.complaintCode}</strong> },
            { key: 'complaintTitle', title: 'Tiêu đề' },
            { key: 'apartmentCode', title: 'Căn hộ' },
            { key: 'categoryName', title: 'Danh mục' },
            {
              key: 'complaintPriority',
              title: 'Ưu tiên',
              render: (t) => {
                const m = PRIORITY_META[t.complaintPriority] || { label: t.complaintPriority, variant: 'neutral' };
                return <Badge variant={m.variant}>{m.label}</Badge>;
              },
            },
            {
              key: 'complaintStatus',
              title: 'Trạng thái',
              render: (t) => {
                const m = COMPLAINT_STATUS_META[t.complaintStatus] || { label: t.complaintStatus, variant: 'neutral' };
                return <Badge variant={m.variant}>{m.label}</Badge>;
              },
            },
            { key: 'dueDate', title: 'Hạn xử lý', render: (t) => formatDateTime(t.dueDate) },
            {
              key: 'actions',
              title: 'Thao tác',
              render: (t) => (
                <div className="flex gap-2">
                  {t.current && !t.acceptedAt && (
                    <Button size="sm" variant="success" onClick={() => handleAccept(t.id)}>
                      <Check className="h-3.5 w-3.5" /> Tiếp nhận
                    </Button>
                  )}
                  <Link to={`/technician/tasks/${t.complaintId}`}>
                    <Button size="sm" variant="secondary">
                      <Eye className="h-3.5 w-3.5" /> Xử lý
                    </Button>
                  </Link>
                </div>
              ),
            },
          ]}
        />
        <Pagination page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={(p) => load(p)} />
      </Card>
    </div>
  );
}
