import { useCallback, useEffect, useState } from 'react';
import { Plus } from 'lucide-react';
import { buildingApi, communicationApi } from '../../services/endpoints';
import { useToast } from '../../contexts/toast-context';
import { useDebounce } from '../../hooks/use-debounce';
import {
  ANNOUNCEMENT_TYPE_LABELS,
  extractApiError,
  formatDateTime,
  ROLE_LABELS,
} from '../../utils/formatters';
import { Badge, Button, Card, Input, Select, Textarea } from '../../components/ui';
import { DataTable, Pagination, SearchFilterBar } from '../../components/data-table';
import { Modal } from '../../components/modal';

export function AnnouncementsPage() {
  const toast = useToast();
  const [items, setItems] = useState([]);
  const [apartments, setApartments] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [keyword, setKeyword] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [modalOpen, setModalOpen] = useState(false);
  const [form, setForm] = useState({
    title: '',
    content: '',
    targetType: 'ALL_RESIDENTS',
    targetRole: 'RESIDENT',
    targetApartmentId: '',
    announcementType: 'GENERAL',
  });
  const [submitting, setSubmitting] = useState(false);

  const debouncedKeyword = useDebounce(keyword);

  const load = useCallback(
    async (targetPage = 0) => {
      setLoading(true);
      setError('');
      try {
        const [annRes, aptRes] = await Promise.all([
          communicationApi.announcements({
            keyword: debouncedKeyword || undefined,
            page: targetPage,
            size: 10,
          }),
          buildingApi.apartments({ page: 0, size: 200 }),
        ]);
        setItems(annRes.content || []);
        setPage(annRes.page);
        setTotalPages(annRes.totalPages);
        setTotalElements(annRes.totalElements);
        setApartments(aptRes.content || []);
      } catch (err) {
        setError(extractApiError(err));
      } finally {
        setLoading(false);
      }
    },
    [debouncedKeyword],
  );

  useEffect(() => {
    load(0);
  }, [load]);

  const handleCreate = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      await communicationApi.createAnnouncement({
        ...form,
        targetApartmentId: form.targetType === 'APARTMENT' ? Number(form.targetApartmentId) : null,
        targetRole: form.targetType === 'ROLE' ? form.targetRole : null,
      });
      toast.success('Đã phát hành thông báo');
      setModalOpen(false);
      setForm({
        title: '',
        content: '',
        targetType: 'ALL_RESIDENTS',
        targetRole: 'RESIDENT',
        targetApartmentId: '',
        announcementType: 'GENERAL',
      });
      load(0);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Quản lý thông báo</h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Gửi thông báo bảo trì, thu phí và tin tức đến cư dân
          </p>
        </div>
        <Button onClick={() => setModalOpen(true)}>
          <Plus className="h-4 w-4" /> Phát hành thông báo
        </Button>
      </div>

      <Card>
        <SearchFilterBar
          searchValue={keyword}
          onSearchChange={setKeyword}
          searchPlaceholder="Tìm tiêu đề, nội dung..."
        />
        <DataTable
          data={items}
          loading={loading}
          error={error}
          onRetry={() => load(page)}
          columns={[
            {
              key: 'title',
              title: 'Tiêu đề',
              render: (a) => <span className="font-semibold text-ocean-text">{a.title}</span>,
            },
            {
              key: 'announcementType',
              title: 'Phân loại',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (a) => (
                <Badge variant={a.announcementType === 'URGENT' ? 'danger' : 'info'}>
                  {ANNOUNCEMENT_TYPE_LABELS[a.announcementType] || a.announcementType}
                </Badge>
              ),
            },
            {
              key: 'targetType',
              title: 'Đối tượng nhận',
              render: (a) => {
                if (a.targetApartmentCode) return `Căn hộ ${a.targetApartmentCode}`;
                if (a.targetType === 'ROLE' && a.targetRole)
                  return `Vai trò: ${ROLE_LABELS[a.targetRole] || a.targetRole}`;
                if (a.targetType === 'ALL_RESIDENTS') return 'Toàn bộ cư dân';
                return a.targetType;
              },
            },
            { key: 'createdByName', title: 'Người phát hành' },
            {
              key: 'publishedAt',
              title: 'Thời gian',
              render: (a) => formatDateTime(a.publishedAt),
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

      <Modal open={modalOpen} onClose={() => setModalOpen(false)} title="Phát hành thông báo mới">
        <form onSubmit={handleCreate} className="space-y-4">
          <Input
            label="Tiêu đề"
            required
            value={form.title}
            onChange={(e) => setForm({ ...form, title: e.target.value })}
          />
          <div className="grid grid-cols-2 gap-3">
            <Select
              label="Loại thông báo"
              value={form.announcementType}
              onChange={(e) => setForm({ ...form, announcementType: e.target.value })}
            >
              <option value="GENERAL">Thông báo chung</option>
              <option value="MAINTENANCE">Bảo trì</option>
              <option value="BILLING">Thu phí / Hóa đơn</option>
              <option value="URGENT">Khẩn cấp</option>
            </Select>
            <Select
              label="Đối tượng nhận"
              value={form.targetType}
              onChange={(e) => setForm({ ...form, targetType: e.target.value })}
            >
              <option value="ALL_RESIDENTS">Toàn bộ cư dân</option>
              <option value="APARTMENT">Theo căn hộ</option>
              <option value="ROLE">Theo vai trò</option>
            </Select>
          </div>
          {form.targetType === 'APARTMENT' && (
            <Select
              label="Chọn căn hộ"
              required
              value={form.targetApartmentId}
              onChange={(e) => setForm({ ...form, targetApartmentId: e.target.value })}
            >
              <option value="">-- Chọn căn hộ --</option>
              {apartments.map((a) => (
                <option key={a.id} value={a.id}>
                  {a.apartmentCode}
                </option>
              ))}
            </Select>
          )}
          {form.targetType === 'ROLE' && (
            <Select
              label="Chọn vai trò"
              required
              value={form.targetRole}
              onChange={(e) => setForm({ ...form, targetRole: e.target.value })}
            >
              <option value="RESIDENT">Cư dân (RESIDENT)</option>
              <option value="TECHNICIAN">Kỹ thuật viên (TECHNICIAN)</option>
              <option value="ACCOUNTANT">Kế toán (ACCOUNTANT)</option>
              <option value="MANAGER">Quản lý (MANAGER)</option>
              <option value="ADMIN">Quản trị viên (ADMIN)</option>
            </Select>
          )}
          <Textarea
            label="Nội dung thông báo"
            rows={4}
            required
            value={form.content}
            onChange={(e) => setForm({ ...form, content: e.target.value })}
          />
          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setModalOpen(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={submitting}>
              Phát hành
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
