import { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Building2, Edit2, Plus } from 'lucide-react';
import { buildingApi } from '../../services/endpoints';
import { floorSchema } from '../../schemas/forms';
import { authAlert, authToast, mapAuthApiError } from '../../utils/swal';
import { APARTMENT_STATUS_META, extractApiError } from '../../utils/formatters';
import { Badge, Button, Card, Input, Select, Textarea } from '../../components/ui';
import { DataTable } from '../../components/data-table';
import { Modal } from '../../components/modal';

export function FloorsPage() {
  const [buildings, setBuildings] = useState([]);
  const [buildingFilter, setBuildingFilter] = useState('');
  const [floors, setFloors] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [editing, setEditing] = useState(null);
  const [modalOpen, setModalOpen] = useState(false);
  const [selectedFloorApts, setSelectedFloorApts] = useState(null);

  const [buildingModalOpen, setBuildingModalOpen] = useState(false);
  const [buildingForm, setBuildingForm] = useState({ code: '', name: '', address: '', description: '' });
  const [savingBuilding, setSavingBuilding] = useState(false);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm({ resolver: zodResolver(floorSchema) });

  const load = async (targetBuildingId = buildingFilter) => {
    setLoading(true);
    setError('');
    try {
      const [bList, fList] = await Promise.all([
        buildingApi.buildings(),
        buildingApi.floors(targetBuildingId ? { buildingId: targetBuildingId } : undefined),
      ]);
      setBuildings(bList || []);
      setFloors(fList || []);
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load(buildingFilter);
  }, [buildingFilter]);

  const openCreate = () => {
    setEditing(null);
    const defaultBuildingId = buildingFilter || buildings[0]?.id || '';
    reset({
      buildingId: defaultBuildingId,
      floorNumber: floors.length + 1,
      name: `Tầng ${floors.length + 1}`,
      description: '',
      status: 'ACTIVE',
    });
    setModalOpen(true);
  };

  const openEdit = (floor) => {
    setEditing(floor);
    reset({
      buildingId: floor.buildingId || buildings[0]?.id || '',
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
        authToast.success('Cập nhật tầng thành công');
      } else {
        await buildingApi.createFloor(values);
        authToast.success('Thêm tầng thành công');
      }
      setModalOpen(false);
      load(buildingFilter);
    } catch (err) {
      await authAlert.error({ title: 'Không thể lưu tầng', text: mapAuthApiError(err) });
    }
  };

  const handleCreateBuilding = async (e) => {
    e.preventDefault();
    setSavingBuilding(true);
    try {
      await buildingApi.createBuilding({
        ...buildingForm,
        code: buildingForm.code.trim().toUpperCase(),
      });
      setBuildingModalOpen(false);
      setBuildingForm({ code: '', name: '', address: '', description: '' });
      authToast.success('Đã thêm tòa nhà mới');
      load(buildingFilter);
    } catch (err) {
      await authAlert.error({ title: 'Không thể thêm tòa nhà', text: mapAuthApiError(err) });
    } finally {
      setSavingBuilding(false);
    }
  };

  const viewFloorApartments = async (floor) => {
    try {
      const apts = await buildingApi.floorApartments(floor.id);
      setSelectedFloorApts({ floor, apts });
    } catch (err) {
      authToast.error(mapAuthApiError(err));
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Quản lý tòa nhà & tầng</h1>
          <p className="text-sm text-ocean-text/65 mt-1">Danh sách các tòa nhà, tầng và căn hộ trực thuộc</p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Select value={buildingFilter} onChange={(e) => setBuildingFilter(e.target.value)} className="w-44">
            <option value="">Tất cả tòa nhà</option>
            {buildings.map((b) => (
              <option key={b.id} value={b.id}>{b.name} ({b.code})</option>
            ))}
          </Select>
          <Button variant="secondary" onClick={() => setBuildingModalOpen(true)}>
            <Building2 className="h-4 w-4" /> Thêm tòa nhà
          </Button>
          <Button onClick={openCreate}>
            <Plus className="h-4 w-4" /> Thêm tầng
          </Button>
        </div>
      </div>

      <Card>
        <DataTable
          data={floors}
          loading={loading}
          error={error}
          onRetry={() => load(buildingFilter)}
          columns={[
            { key: 'buildingName', title: 'Tòa nhà', render: (f) => <span className="font-medium">{f.buildingName || '—'} ({f.buildingCode || '—'})</span> },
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
          <Select label="Tòa nhà" error={errors.buildingId?.message} {...register('buildingId')}>
            <option value="">-- Chọn tòa nhà --</option>
            {buildings.map((b) => (
              <option key={b.id} value={b.id}>{b.name} ({b.code})</option>
            ))}
          </Select>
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

      <Modal open={buildingModalOpen} onClose={() => setBuildingModalOpen(false)} title="Thêm tòa nhà mới">
        <form onSubmit={handleCreateBuilding} className="space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Mã tòa nhà (VD: A, B, C)"
              required
              value={buildingForm.code}
              onChange={(e) => setBuildingForm((p) => ({ ...p, code: e.target.value.toUpperCase() }))}
            />
            <Input
              label="Tên tòa nhà"
              required
              placeholder="VD: Tòa C"
              value={buildingForm.name}
              onChange={(e) => setBuildingForm((p) => ({ ...p, name: e.target.value }))}
            />
          </div>
          <Input
            label="Địa chỉ / Khu"
            value={buildingForm.address}
            onChange={(e) => setBuildingForm((p) => ({ ...p, address: e.target.value }))}
          />
          <Textarea
            label="Mô tả"
            value={buildingForm.description}
            onChange={(e) => setBuildingForm((p) => ({ ...p, description: e.target.value }))}
          />
          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button type="button" variant="secondary" onClick={() => setBuildingModalOpen(false)}>Hủy</Button>
            <Button type="submit" loading={savingBuilding}>Lưu tòa nhà</Button>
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
