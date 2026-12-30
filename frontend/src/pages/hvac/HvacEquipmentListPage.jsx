import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Edit2, Eye, Plus, Trash2 } from 'lucide-react';
import { hvacApi, usersApi } from '../../services/endpoints';
import { hvacEquipmentSchema } from '../../schemas/forms';
import { useAuth } from '../../contexts/auth-context';
import { useDebounce } from '../../hooks/use-debounce';
import { authAlert, authToast, mapAuthApiError } from '../../utils/swal';
import { extractApiError } from '../../utils/formatters';
import { HVAC_EQUIPMENT_TYPE_LABELS, HVAC_OPERATING_STATUS_META } from '../../utils/hvac-helpers';
import { Badge, Button, buttonVariants, Card, Input, Select, Textarea } from '../../components/ui';
import { DataTable, Pagination, SearchFilterBar } from '../../components/data-table';
import { Modal } from '../../components/modal';

export function HvacEquipmentListPage() {
  const { hasAnyRole } = useAuth();
  const canManage = hasAnyRole(['ADMIN', 'MANAGER']);
  const basePath = canManage ? '/admin/hvac/equipment' : '/technician/hvac/equipment';

  const [items, setItems] = useState([]);
  const [technicians, setTechnicians] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);

  const [keyword, setKeyword] = useState('');
  const [typeFilter, setTypeFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [zoneFilter, setZoneFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState(null);

  const debouncedKeyword = useDebounce(keyword);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm({ resolver: zodResolver(hvacEquipmentSchema) });

  const load = useCallback(
    async (targetPage = 0) => {
      setLoading(true);
      setError('');
      try {
        const res = await hvacApi.listEquipment({
          keyword: debouncedKeyword || undefined,
          type: typeFilter || undefined,
          status: statusFilter || undefined,
          zone: zoneFilter || undefined,
          page: targetPage,
          size: 10,
        });
        setItems(res.content || []);
        setPage(res.page || 0);
        setTotalPages(res.totalPages || 0);
        setTotalElements(res.totalElements || 0);
      } catch (err) {
        setError(extractApiError(err));
      } finally {
        setLoading(false);
      }
    },
    [debouncedKeyword, typeFilter, statusFilter, zoneFilter],
  );

  useEffect(() => {
    if (canManage) {
      usersApi
        .technicians()
        .then((list) => setTechnicians(list || []))
        .catch(() => {});
    }
  }, [canManage]);

  useEffect(() => {
    load(0);
  }, [load]);

  const openCreate = () => {
    setEditing(null);
    reset({
      equipmentCode: '',
      name: '',
      equipmentType: 'AHU',
      manufacturer: '',
      model: '',
      serialNumber: '',
      buildingName: 'Trung tâm thương mại',
      location: 'Tầng 3 — Shopping Area',
      floor: 3,
      zone: 'Shopping Area',
      ratedCapacity: '',
      installationDate: '',
      warrantyExpiryDate: '',
      operatingStatus: 'RUNNING',
      assignedTechnicianId: '',
      description: '',
    });
    setModalOpen(true);
  };

  const openEdit = (eq) => {
    setEditing(eq);
    reset({
      equipmentCode: eq.equipmentCode || '',
      name: eq.name || '',
      equipmentType: eq.equipmentType || 'AHU',
      manufacturer: eq.manufacturer || '',
      model: eq.model || '',
      serialNumber: eq.serialNumber || '',
      buildingName: eq.buildingName || 'Trung tâm thương mại',
      location: eq.location || '',
      floor: eq.floor ?? 3,
      zone: eq.zone || '',
      ratedCapacity: eq.ratedCapacity || '',
      installationDate: eq.installationDate || '',
      warrantyExpiryDate: eq.warrantyExpiryDate || '',
      operatingStatus: eq.operatingStatus || 'RUNNING',
      assignedTechnicianId: eq.assignedTechnicianId ? String(eq.assignedTechnicianId) : '',
      description: eq.description || '',
    });
    setModalOpen(true);
  };

  const onSubmit = async (values) => {
    const payload = {
      ...values,
      equipmentCode: values.equipmentCode.trim().toUpperCase(),
      assignedTechnicianId: values.assignedTechnicianId
        ? Number(values.assignedTechnicianId)
        : null,
      installationDate: values.installationDate || null,
      warrantyExpiryDate: values.warrantyExpiryDate || null,
    };
    try {
      if (editing) {
        await hvacApi.updateEquipment(editing.id, payload);
        authToast.success('Cập nhật thiết bị HVAC thành công');
      } else {
        await hvacApi.createEquipment(payload);
        authToast.success('Thêm thiết bị HVAC thành công');
      }
      setModalOpen(false);
      load(page);
    } catch (err) {
      await authAlert.error({ title: 'Không thể lưu thiết bị', text: mapAuthApiError(err) });
    }
  };

  const handleDelete = async (eq) => {
    const ok = await authAlert.confirm({
      title: `Xóa thiết bị ${eq.equipmentCode}?`,
      text: 'Chỉ xóa được thiết bị khi chưa có kế hoạch hoặc lịch sử bảo trì.',
    });
    if (!ok) return;
    try {
      await hvacApi.deleteEquipment(eq.id);
      authToast.success('Đã xóa thiết bị HVAC');
      load(page);
    } catch (err) {
      await authAlert.error({ title: 'Không thể xóa thiết bị', text: mapAuthApiError(err) });
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Quản lý thiết bị HVAC</h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Danh mục thiết bị điều hòa trung tâm mô phỏng (Trung tâm thương mại · Tầng 3)
          </p>
        </div>
        {canManage && (
          <Button onClick={openCreate}>
            <Plus className="h-4 w-4" /> Thêm thiết bị HVAC
          </Button>
        )}
      </div>

      <Card>
        <SearchFilterBar
          searchValue={keyword}
          onSearchChange={setKeyword}
          searchPlaceholder="Tìm mã thiết bị, tên, model..."
        >
          <Select
            value={typeFilter}
            onChange={(e) => setTypeFilter(e.target.value)}
            className="w-44"
          >
            <option value="">Tất cả loại</option>
            {Object.entries(HVAC_EQUIPMENT_TYPE_LABELS).map(([k, v]) => (
              <option key={k} value={k}>
                {v}
              </option>
            ))}
          </Select>
          <Select
            value={zoneFilter}
            onChange={(e) => setZoneFilter(e.target.value)}
            className="w-44"
          >
            <option value="">Mọi khu vực</option>
            <option value="Shopping Area">Shopping Area</option>
            <option value="Mechanical Room">Mechanical Room</option>
          </Select>
          <Select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="w-40"
          >
            <option value="">Mọi trạng thái</option>
            {Object.entries(HVAC_OPERATING_STATUS_META).map(([k, v]) => (
              <option key={k} value={k}>
                {v.label}
              </option>
            ))}
          </Select>
        </SearchFilterBar>

        <DataTable
          compact
          data={items}
          loading={loading}
          error={error}
          onRetry={() => load(page)}
          emptyTitle="Chưa có thiết bị HVAC nào"
          columns={[
            {
              key: 'equipmentCode',
              title: 'Thiết bị',
              render: (eq) => (
                <div className="min-w-0 max-w-[220px]">
                  <div className="font-semibold text-ocean-primary-strong whitespace-nowrap">
                    {eq.equipmentCode}
                  </div>
                  <div className="text-xs text-ocean-text/80 truncate" title={eq.name}>
                    {eq.name}
                  </div>
                </div>
              ),
            },
            {
              key: 'equipmentType',
              title: 'Loại',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap text-xs',
              render: (eq) => HVAC_EQUIPMENT_TYPE_LABELS[eq.equipmentType] || eq.equipmentType,
            },
            {
              key: 'location',
              title: 'Vị trí',
              render: (eq) => (
                <div className="text-xs">
                  <div className="font-medium">
                    Tầng {eq.floor} · {eq.zone || '—'}
                  </div>
                  <div className="text-ocean-text/60">
                    {eq.buildingName || 'Trung tâm thương mại'}
                  </div>
                </div>
              ),
            },
            {
              key: 'operatingStatus',
              title: 'Trạng thái',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (eq) => {
                const m = HVAC_OPERATING_STATUS_META[eq.operatingStatus] || {
                  label: eq.operatingStatus,
                  variant: 'neutral',
                };
                return <Badge variant={m.variant}>{m.label}</Badge>;
              },
            },
            {
              key: 'latestTemperature',
              title: 'Nhiệt độ / Điện',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap text-xs',
              render: (eq) => (
                <div>
                  <div>{eq.latestTemperature != null ? `${eq.latestTemperature} °C` : '—'}</div>
                  <div className="text-ocean-text/60">
                    {eq.latestEnergy != null ? `${eq.latestEnergy} kWh` : '—'}
                  </div>
                </div>
              ),
            },
            {
              key: 'maintenanceStatus',
              title: 'Bảo trì',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap text-xs',
              render: (eq) => {
                const map = {
                  UP_TO_DATE: { label: 'Ổn định', variant: 'success' },
                  DUE_SOON: { label: 'Sắp đến hạn', variant: 'warning' },
                  OVERDUE: { label: 'Quá hạn', variant: 'danger' },
                  NEEDS_ATTENTION: { label: 'Cần kiểm tra', variant: 'warning' },
                };
                const m = map[eq.maintenanceStatus] || {
                  label: eq.maintenanceStatus,
                  variant: 'neutral',
                };
                return <Badge variant={m.variant}>{m.label}</Badge>;
              },
            },
            {
              key: 'actions',
              title: 'Thao tác',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (eq) => (
                <div className="flex items-center gap-1">
                  <Link
                    to={`${basePath}/${eq.id}`}
                    className={buttonVariants({
                      size: 'sm',
                      variant: 'secondary',
                      className: '!px-2 !gap-1',
                    })}
                  >
                    <Eye className="h-3.5 w-3.5" /> Chi tiết
                  </Link>
                  {canManage && (
                    <>
                      <Button
                        size="sm"
                        variant="ghost"
                        className="!px-2"
                        onClick={() => openEdit(eq)}
                        title="Sửa"
                      >
                        <Edit2 className="h-3.5 w-3.5" />
                      </Button>
                      <Button
                        size="sm"
                        variant="ghost"
                        className="!px-2"
                        onClick={() => handleDelete(eq)}
                        title="Xóa"
                      >
                        <Trash2 className="h-3.5 w-3.5 text-semantic-danger" />
                      </Button>
                    </>
                  )}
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
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        title={editing ? `Cập nhật ${editing.equipmentCode}` : 'Thêm thiết bị HVAC'}
        maxWidth="max-w-2xl"
      >
        <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Mã thiết bị *"
              placeholder="VD: AHU-03-02"
              error={errors.equipmentCode?.message}
              {...register('equipmentCode')}
            />
            <Select
              label="Loại thiết bị *"
              error={errors.equipmentType?.message}
              {...register('equipmentType')}
            >
              {Object.entries(HVAC_EQUIPMENT_TYPE_LABELS).map(([k, v]) => (
                <option key={k} value={k}>
                  {v}
                </option>
              ))}
            </Select>
          </div>

          <Input
            label="Tên thiết bị *"
            placeholder="VD: AHU Khu mua sắm Đông"
            error={errors.name?.message}
            {...register('name')}
          />

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <Input label="Hãng sản xuất" {...register('manufacturer')} />
            <Input label="Model" {...register('model')} />
            <Input label="Serial Number" {...register('serialNumber')} />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <Input label="Tòa nhà" {...register('buildingName')} />
            <Input label="Tầng" type="number" min={1} {...register('floor')} />
            <Select label="Khu vực (Zone)" {...register('zone')}>
              <option value="Shopping Area">Shopping Area</option>
              <option value="Mechanical Room">Mechanical Room</option>
            </Select>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Vị trí chi tiết"
              placeholder="VD: Tầng 3 — Mechanical Room"
              {...register('location')}
            />
            <Input
              label="Công suất định mức"
              placeholder="VD: 250 RT / 18,000 CFM"
              {...register('ratedCapacity')}
            />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <Input label="Ngày lắp đặt" type="date" {...register('installationDate')} />
            <Input label="Hết hạn bảo hành" type="date" {...register('warrantyExpiryDate')} />
            <Select label="Trạng thái vận hành" {...register('operatingStatus')}>
              {Object.entries(HVAC_OPERATING_STATUS_META).map(([k, v]) => (
                <option key={k} value={k}>
                  {v.label}
                </option>
              ))}
            </Select>
          </div>

          <Select label="Kỹ thuật viên phụ trách" {...register('assignedTechnicianId')}>
            <option value="">-- Chưa phân công --</option>
            {technicians.map((t) => (
              <option key={t.id} value={t.id}>
                {t.fullName} ({t.username})
              </option>
            ))}
          </Select>

          <Textarea label="Mô tả" rows={2} {...register('description')} />

          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setModalOpen(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={isSubmitting}>
              Lưu thiết bị
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
