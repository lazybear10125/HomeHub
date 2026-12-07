import { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Edit2, Eye, Plus, Trash2 } from 'lucide-react';
import { buildingApi } from '../../services/endpoints';
import { apartmentSchema } from '../../schemas/forms';
import { useToast } from '../../contexts/ToastContext';
import { useDebounce } from '../../hooks/useDebounce';
import { APARTMENT_STATUS_META, extractApiError, formatDate, RELATIONSHIP_LABELS } from '../../utils/formatters';
import { Badge, Button, Card, Input, Select, Textarea } from '../../components/ui';
import { DataTable, Pagination, SearchFilterBar } from '../../components/DataTable';
import { ConfirmDialog, Modal } from '../../components/Modal';

export function ApartmentsPage() {
  const toast = useToast();
  const [apartments, setApartments] = useState([]);
  const [floors, setFloors] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [keyword, setKeyword] = useState('');
  const [floorId, setFloorId] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState(null);
  const [detailApt, setDetailApt] = useState(null);
  const [deleteTarget, setDeleteTarget] = useState(null);

  const debouncedKeyword = useDebounce(keyword);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm({ resolver: zodResolver(apartmentSchema) });

  const load = async (targetPage = page) => {
    setLoading(true);
    setError('');
    try {
      const [aptRes, floorList] = await Promise.all([
        buildingApi.apartments({
          keyword: debouncedKeyword || undefined,
          floorId: floorId || undefined,
          status: statusFilter || undefined,
          page: targetPage,
          size: 10,
        }),
        buildingApi.floors(),
      ]);
      setApartments(aptRes.content || []);
      setPage(aptRes.page);
      setTotalPages(aptRes.totalPages);
      setTotalElements(aptRes.totalElements);
      setFloors(floorList || []);
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load(0);
  }, [debouncedKeyword, floorId, statusFilter]);

  const openCreate = () => {
    setEditing(null);
    reset({
      floorId: floors[0]?.id || '',
      apartmentCode: '',
      area: 70,
      roomCount: 2,
      status: 'EMPTY',
      note: '',
    });
    setModalOpen(true);
  };

  const openEdit = (apt) => {
    setEditing(apt);
    reset({
      floorId: apt.floorId,
      apartmentCode: apt.apartmentCode,
      area: apt.area,
      roomCount: apt.roomCount,
      status: apt.status,
      note: apt.note || '',
    });
    setModalOpen(true);
  };

  const onSubmit = async (values) => {
    try {
      if (editing) {
        await buildingApi.updateApartment(editing.id, values);
        toast.success('Cập nhật căn hộ thành công');
      } else {
        await buildingApi.createApartment(values);
        toast.success('Thêm căn hộ thành công');
      }
      setModalOpen(false);
      load(page);
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const openDetail = async (id) => {
    try {
      setDetailApt(await buildingApi.getApartment(id));
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const confirmDelete = async () => {
    try {
      await buildingApi.deleteApartment(deleteTarget.id);
      toast.success('Đã xóa căn hộ');
      setDeleteTarget(null);
      load(page);
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Quản lý căn hộ</h1>
          <p className="text-sm text-ocean-text/65 mt-1">Theo dõi diện tích, trạng thái sử dụng và cư dân trong từng căn hộ</p>
        </div>
        <Button onClick={openCreate}>
          <Plus className="h-4 w-4" /> Thêm căn hộ
        </Button>
      </div>

      <Card>
        <SearchFilterBar searchValue={keyword} onSearchChange={setKeyword} searchPlaceholder="Tìm mã căn hộ, ghi chú...">
          <Select value={floorId} onChange={(e) => setFloorId(e.target.value)} className="w-40">
            <option value="">Tất cả tầng</option>
            {floors.map((f) => (
              <option key={f.id} value={f.id}>{f.name}</option>
            ))}
          </Select>
          <Select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)} className="w-44">
            <option value="">Mọi trạng thái</option>
            <option value="EMPTY">Trống</option>
            <option value="OCCUPIED">Đang sử dụng</option>
            <option value="MAINTENANCE">Đang bảo trì</option>
          </Select>
        </SearchFilterBar>

        <DataTable
          data={apartments}
          loading={loading}
          error={error}
          onRetry={() => load(page)}
          columns={[
            { key: 'apartmentCode', title: 'Mã căn hộ', render: (a) => <span className="font-semibold">{a.apartmentCode}</span> },
            { key: 'floorName', title: 'Tầng' },
            { key: 'area', title: 'Diện tích', render: (a) => `${a.area} m²` },
            { key: 'roomCount', title: 'Số phòng' },
            { key: 'activeResidentCount', title: 'Số cư dân' },
            {
              key: 'status',
              title: 'Trạng thái',
              render: (a) => {
                const m = APARTMENT_STATUS_META[a.status] || { label: a.status, variant: 'neutral' };
                return <Badge variant={m.variant}>{m.label}</Badge>;
              },
            },
            {
              key: 'actions',
              title: 'Thao tác',
              render: (a) => (
                <div className="flex items-center gap-1">
                  <Button size="sm" variant="ghost" onClick={() => openDetail(a.id)} title="Chi tiết">
                    <Eye className="h-4 w-4" />
                  </Button>
                  <Button size="sm" variant="ghost" onClick={() => openEdit(a)} title="Sửa">
                    <Edit2 className="h-4 w-4" />
                  </Button>
                  <Button size="sm" variant="ghost" onClick={() => setDeleteTarget(a)} title="Xóa">
                    <Trash2 className="h-4 w-4 text-semantic-danger" />
                  </Button>
                </div>
              ),
            },
          ]}
        />
        <Pagination page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={(p) => load(p)} />
      </Card>

      <Modal open={modalOpen} onClose={() => setModalOpen(false)} title={editing ? 'Cập nhật căn hộ' : 'Thêm căn hộ mới'}>
        <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
          <Select label="Tầng" error={errors.floorId?.message} {...register('floorId')}>
            <option value="">-- Chọn tầng --</option>
            {floors.map((f) => (
              <option key={f.id} value={f.id}>{f.name}</option>
            ))}
          </Select>
          <Input label="Mã căn hộ" placeholder="VD: A101" error={errors.apartmentCode?.message} {...register('apartmentCode')} />
          <div className="grid grid-cols-2 gap-3">
            <Input label="Diện tích (m²)" type="number" step="0.01" error={errors.area?.message} {...register('area')} />
            <Input label="Số phòng" type="number" error={errors.roomCount?.message} {...register('roomCount')} />
          </div>
          <Select label="Trạng thái" error={errors.status?.message} {...register('status')}>
            <option value="EMPTY">Trống</option>
            <option value="OCCUPIED">Đang sử dụng</option>
            <option value="MAINTENANCE">Đang bảo trì</option>
          </Select>
          <Textarea label="Ghi chú" {...register('note')} />
          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setModalOpen(false)}>Hủy</Button>
            <Button type="submit" loading={isSubmitting}>Lưu</Button>
          </div>
        </form>
      </Modal>

      <Modal open={Boolean(detailApt)} onClose={() => setDetailApt(null)} title={`Chi tiết căn hộ ${detailApt?.apartmentCode || ''}`} maxWidth="max-w-2xl">
        {detailApt && (
          <div className="space-y-4 text-sm">
            <div className="grid grid-cols-2 sm:grid-cols-3 gap-3 bg-ocean-surface p-3 rounded-lg">
              <div><span className="text-ocean-text/65">Tầng:</span> <strong>{detailApt.floorName}</strong></div>
              <div><span className="text-ocean-text/65">Diện tích:</span> <strong>{detailApt.area} m²</strong></div>
              <div><span className="text-ocean-text/65">Số phòng:</span> <strong>{detailApt.roomCount}</strong></div>
            </div>
            <h4 className="font-semibold text-ocean-text">Lịch sử & Danh sách cư trú</h4>
            <DataTable
              data={detailApt.activeResidents || []}
              emptyTitle="Chưa có lịch sử cư trú"
              columns={[
                { key: 'residentName', title: 'Họ tên' },
                { key: 'residentPhone', title: 'SĐT' },
                { key: 'relationshipType', title: 'Vai trò', render: (r) => RELATIONSHIP_LABELS[r.relationshipType] || r.relationshipType },
                { key: 'startDate', title: 'Từ ngày', render: (r) => formatDate(r.startDate) },
                { key: 'endDate', title: 'Đến ngày', render: (r) => formatDate(r.endDate) },
                {
                  key: 'active',
                  title: 'Tình trạng',
                  render: (r) => <Badge variant={r.active ? 'success' : 'neutral'}>{r.active ? 'Đang ở' : 'Đã kết thúc'}</Badge>,
                },
              ]}
            />
          </div>
        )}
      </Modal>

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        onClose={() => setDeleteTarget(null)}
        onConfirm={confirmDelete}
        title="Xóa căn hộ"
        message={`Bạn có chắc muốn xóa căn hộ "${deleteTarget?.apartmentCode}"?`}
      />
    </div>
  );
}
