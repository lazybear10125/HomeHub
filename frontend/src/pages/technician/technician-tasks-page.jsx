import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Check, Eye, Undo2 } from 'lucide-react';
import { complaintsApi } from '../../services/endpoints';
import { useToast } from '../../contexts/toast-context';
import {
  COMPLAINT_STATUS_META,
  extractApiError,
  formatDateTime,
  PRIORITY_META,
} from '../../utils/formatters';
import {
  Badge,
  Button,
  buttonVariants,
  Card,
  Checkbox,
  Select,
  Textarea,
} from '../../components/ui';
import { DataTable, Pagination } from '../../components/data-table';
import { Modal } from '../../components/modal';

export function TechnicianTasksPage() {
  const toast = useToast();
  const [tasks, setTasks] = useState([]);
  const [onlyCurrent, setOnlyCurrent] = useState(true);
  const [statusFilter, setStatusFilter] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [returnTarget, setReturnTarget] = useState(null);
  const [returnReason, setReturnReason] = useState('');
  const [returning, setReturning] = useState(false);

  const load = useCallback(
    async (targetPage = 0) => {
      setLoading(true);
      setError('');
      try {
        const res = await complaintsApi.myTasks({
          onlyCurrent,
          status: statusFilter || undefined,
          page: targetPage,
          size: 10,
        });
        setTasks(res.content || []);
        setPage(res.page);
        setTotalPages(res.totalPages);
        setTotalElements(res.totalElements);
      } catch (err) {
        setError(extractApiError(err));
      } finally {
        setLoading(false);
      }
    },
    [onlyCurrent, statusFilter],
  );

  useEffect(() => {
    load(0);
  }, [load]);

  const handleAccept = async (assignmentId) => {
    try {
      await complaintsApi.acceptTask(assignmentId);
      toast.success('Đã tiếp nhận nhiệm vụ');
      load(page);
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const handleReturnTask = async (e) => {
    e.preventDefault();
    setReturning(true);
    try {
      await complaintsApi.returnTask(returnTarget.id, returnReason);
      toast.success('Đã trả lại công việc cho Ban quản lý');
      setReturnTarget(null);
      setReturnReason('');
      load(0);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setReturning(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Công việc được phân công</h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Danh sách sự cố và lịch sử nhiệm vụ của bản thân
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-3">
          <Select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="w-44"
          >
            <option value="">Tất cả trạng thái</option>
            <option value="ASSIGNED">Đã phân công</option>
            <option value="IN_PROGRESS">Đang xử lý</option>
            <option value="WAITING_RESIDENT">Chờ cư dân</option>
            <option value="RESOLVED">Đã xử lý</option>
            <option value="CLOSED">Đã đóng</option>
          </Select>
          <Checkbox
            label="Chỉ hiện công việc đang phụ trách"
            checked={onlyCurrent}
            onChange={(e) => setOnlyCurrent(e.target.checked)}
          />
        </div>
      </div>

      <Card>
        <DataTable
          compact
          data={tasks}
          loading={loading}
          error={error}
          onRetry={() => load(page)}
          columns={[
            {
              key: 'complaintCode',
              title: 'Mã sự cố',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (t) => (
                <strong className="text-ocean-primary-strong">{t.complaintCode}</strong>
              ),
            },
            { key: 'complaintTitle', title: 'Tiêu đề' },
            { key: 'apartmentCode', title: 'Căn hộ' },
            { key: 'categoryName', title: 'Danh mục' },
            {
              key: 'complaintPriority',
              title: 'Ưu tiên',
              render: (t) => {
                const m = PRIORITY_META[t.complaintPriority] || {
                  label: t.complaintPriority,
                  variant: 'neutral',
                };
                return <Badge variant={m.variant}>{m.label}</Badge>;
              },
            },
            {
              key: 'complaintStatus',
              title: 'Trạng thái',
              render: (t) => {
                const m = COMPLAINT_STATUS_META[t.complaintStatus] || {
                  label: t.complaintStatus,
                  variant: 'neutral',
                };
                return <Badge variant={m.variant}>{m.label}</Badge>;
              },
            },
            {
              key: 'dueDate',
              title: 'Hạn xử lý',
              render: (t) => formatDateTime(t.dueDate),
            },
            {
              key: 'actions',
              title: 'Thao tác',
              render: (t) => (
                <div className="flex flex-wrap gap-2">
                  {t.current && !t.acceptedAt && (
                    <Button size="sm" variant="success" onClick={() => handleAccept(t.id)}>
                      <Check className="h-3.5 w-3.5" /> Tiếp nhận
                    </Button>
                  )}
                  {t.current &&
                    (t.complaintStatus === 'ASSIGNED' || t.complaintStatus === 'IN_PROGRESS') && (
                      <Button
                        size="sm"
                        variant="danger"
                        onClick={() => {
                          setReturnTarget(t);
                          setReturnReason('');
                        }}
                      >
                        <Undo2 className="h-3.5 w-3.5" /> Trả việc
                      </Button>
                    )}
                  <Link
                    to={`/technician/tasks/${t.complaintId}`}
                    className={buttonVariants({ size: 'sm', variant: 'secondary' })}
                  >
                    <Eye className="h-3.5 w-3.5" /> Xử lý
                  </Link>
                </div>
              ),
            },
          ]}
        />
        <Pagination
          page={page}
          totalPages={totalPages}
          totalElements={totalElements}
          onPageChange={(p) => load(p)}
        />
      </Card>

      <Modal
        open={Boolean(returnTarget)}
        onClose={() => setReturnTarget(null)}
        title={`Trả lại nhiệm vụ ${returnTarget?.complaintCode || ''}`}
      >
        <form onSubmit={handleReturnTask} className="space-y-4">
          <Textarea
            label="Lý do trả lại công việc"
            required
            placeholder="Ví dụ: Cần chuyên môn khác, thiếu vật tư đặc thù..."
            value={returnReason}
            onChange={(e) => setReturnReason(e.target.value)}
          />
          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setReturnTarget(null)}>
              Hủy
            </Button>
            <Button type="submit" variant="danger" loading={returning}>
              Xác nhận trả việc
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
