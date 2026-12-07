import { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Edit2, Plus } from 'lucide-react';
import { buildingApi } from '../../services/endpoints';
import { floorSchema } from '../../schemas/forms';
import { useToast } from '../../contexts/ToastContext';
import { APARTMENT_STATUS_META, extractApiError } from '../../utils/formatters';
import { Badge, Button, Card, Input, Select, Textarea } from '../../components/ui';
import { DataTable } from '../../components/DataTable';
import { Modal } from '../../components/Modal';

export function FloorsPage() {
  const toast = useToast();
  const [floors, setFloors] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [editing, setEditing] = useState(null);
  const [modalOpen, setModalOpen] = useState(false);
  const [selectedFloorApts, setSelectedFloorApts] = useState(null);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm({ resolver: zodResolver(floorSchema) });

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      setFloors(await buildingApi.floors());
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const openCreate = () => {
    setEditing(null);
    reset({ floorNumber: floors.length + 1, name: `Tầng ${floors.length + 1}`, description: '', status: 'ACTIVE' });
    setModalOpen(true);
  };

  const openEdit = (floor) => {
    setEditing(floor);
    reset({
      floorNumber: floor.floorNumber,
      name: floor.name,
      description: floor.description || '',
      status: floor.status || 'ACTIVE',
    });
    setModalOpen(true);
  };

  const onSubmit = async (values) => {
    try {
      if (editing) {
        await buildingApi.updateFloor(editing.id, values);
        toast.success('Cập nhật tầng thành công');
      } else {
        await buildingApi.createFloor(values);
        toast.success('Thêm tầng thành công');
      }
      setModalOpen(false);
      load();
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const viewFloorApartments = async (floor) => {
    try {
      const apts = await buildingApi.floorApartments(floor.id);
      setSelectedFloorApts({ floor, apts });
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Quản lý tầng</h1>
          <p className="text-sm text-ocean-text/65 mt-1">Danh sách các tầng trong tòa nhà và căn hộ trực thuộc</p>
        </div>
        <Button onClick={openCreate}>
          <Plus className="h-4 w-4" /> Thêm tầng
        </Button>
      </div>

      <Card>
        <DataTable
          data={floors}
          loading={loading}
          error={error}
          onRetry={load}
          columns={[
            { key: 'floorNumber', title: 'Số tầng', render: (f) => <span className="font-semibold">Tầng {f.floorNumber}</span> },
            { key: 'name', title: 'Tên tầng' },
            { key: 'apartmentCount', title: 'Số căn hộ' },
            { key: 'description', title: 'Mô tả', render: (f) => f.description || '—' },
            {
              key: 'status',
              title: 'Trạng thái',
              render: (f) => <Badge variant={f.status === 'ACTIVE' ? 'success' : 'neutral'}>{f.status}</Badge>,
            },
            {
              key: 'actions',
              title: 'Thao tác',
              render: (f) => (
                <div className="flex items-center gap-2">
                  <Button size="sm" variant="secondary" onClick={() => viewFloorApartments(f)}>
                    Xem căn hộ
                  </Button>
                  <Button size="sm" variant="ghost" onClick={() => openEdit(f)}>
                    <Edit2 className="h-4 w-4" />
                  </Button>
                </div>
              ),
            },
          ]}
        />
      </Card>

      <Modal open={modalOpen} onClose={() => setModalOpen(false)} title={editing ? 'Cập nhật tầng' : 'Thêm tầng mới'}>
        <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
          <Input label="Số tầng" type="number" error={errors.floorNumber?.message} {...register('floorNumber')} />
          <Input label="Tên tầng" error={errors.name?.message} {...register('name')} />
          <Select label="Trạng thái" {...register('status')}>
            <option value="ACTIVE">Hoạt động</option>
            <option value="INACTIVE">Ngừng hoạt động</option>
          </Select>
          <Textarea label="Mô tả" {...register('description')} />
          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setModalOpen(false)}>Hủy</Button>
            <Button type="submit" loading={isSubmitting}>Lưu</Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(selectedFloorApts)}
        onClose={() => setSelectedFloorApts(null)}
        title={`Căn hộ thuộc ${selectedFloorApts?.floor?.name || ''}`}
        maxWidth="max-w-2xl"
      >
        <DataTable
          data={selectedFloorApts?.apts || []}
          emptyTitle="Tầng này chưa có căn hộ"
          columns={[
            { key: 'apartmentCode', title: 'Mã căn hộ', render: (a) => <span className="font-semibold">{a.apartmentCode}</span> },
            { key: 'area', title: 'Diện tích', render: (a) => `${a.area} m²` },
            { key: 'roomCount', title: 'Số phòng' },
            {
              key: 'status',
              title: 'Trạng thái',
              render: (a) => {
                const m = APARTMENT_STATUS_META[a.status] || { label: a.status, variant: 'neutral' };
                return <Badge variant={m.variant}>{m.label}</Badge>;
              },
            },
          ]}
        />
      </Modal>
    </div>
  );
}
