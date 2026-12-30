import { useCallback, useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Ban, Edit2, Plus } from 'lucide-react';
import { buildingApi, vehiclesApi } from '../../services/endpoints';
import { vehicleSchema } from '../../schemas/forms';
import { useToast } from '../../contexts/toast-context';
import { useDebounce } from '../../hooks/use-debounce';
import { extractApiError, formatDate, VEHICLE_TYPE_LABELS } from '../../utils/formatters';
import { Badge, Button, Card, Input, Select, Textarea } from '../../components/ui';
import { DataTable, Pagination, SearchFilterBar } from '../../components/data-table';
import { ConfirmDialog, Modal } from '../../components/modal';

export function VehiclesPage({ residentMode = false }) {
  const toast = useToast();
  const [vehicles, setVehicles] = useState([]);
  const [apartments, setApartments] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [keyword, setKeyword] = useState('');
  const [typeFilter, setTypeFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState(null);
  const [deactivateTarget, setDeactivateTarget] = useState(null);
  const [aptSearch, setAptSearch] = useState('');
  const debouncedAptSearch = useDebounce(aptSearch, 300);

  const debouncedKeyword = useDebounce(keyword);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm({ resolver: zodResolver(vehicleSchema) });

  const load = useCallback(
    async (targetPage = 0) => {
      setLoading(true);
      setError('');
      try {
        if (residentMode) {
          const [myVehs, myApts] = await Promise.all([
            vehiclesApi.myVehicles(),
            buildingApi.myApartments(),
          ]);
          const kw = debouncedKeyword.trim().toLowerCase();
          const filtered = (myVehs || []).filter((v) => {
            const matchKw =
              !kw ||
              v.licensePlate?.toLowerCase().includes(kw) ||
              v.brand?.toLowerCase().includes(kw) ||
              v.apartmentCode?.toLowerCase().includes(kw);
            const matchType = !typeFilter || v.vehicleType === typeFilter;
            const matchStatus = !statusFilter || v.status === statusFilter;
            return matchKw && matchType && matchStatus;
          });
          const pageSize = 10;
          const tp = Math.max(1, Math.ceil(filtered.length / pageSize));
          const safePage = Math.min(targetPage, tp - 1);
          setVehicles(filtered.slice(safePage * pageSize, (safePage + 1) * pageSize));
          setApartments(myApts || []);
          setPage(safePage);
          setTotalPages(tp);
          setTotalElements(filtered.length);
        } else {
          const vehRes = await vehiclesApi.list({
            keyword: debouncedKeyword || undefined,
            vehicleType: typeFilter || undefined,
            status: statusFilter || undefined,
            page: targetPage,
            size: 10,
          });
          setVehicles(vehRes.content || []);
          setPage(vehRes.page);
          setTotalPages(vehRes.totalPages);
          setTotalElements(vehRes.totalElements);
        }
      } catch (err) {
        setError(extractApiError(err));
      } finally {
        setLoading(false);
      }
    },
    [debouncedKeyword, typeFilter, statusFilter, residentMode],
  );

  useEffect(() => {
    load(0);
  }, [load]);

  useEffect(() => {
    if (residentMode) return;
    let active = true;
    const fetchApartments = async () => {
      try {
        const kw = debouncedAptSearch.trim() || undefined;
        const first = await buildingApi.apartments({ keyword: kw, page: 0, size: 100 });
        let all = first?.content || [];
        const totalP = first?.totalPages || 1;
        if (!kw && totalP > 1) {
          const rest = await Promise.all(
            Array.from({ length: totalP - 1 }, (_, idx) =>
              buildingApi.apartments({ page: idx + 1, size: 100 }),
            ),
          );
          all = all.concat(...rest.map((r) => r?.content || []));
        }
        if (active) {
          setApartments(all);
        }
      } catch {
        // Ignore silent lookup error; main load handles page error state
      }
    };
    fetchApartments();
    return () => {
      active = false;
    };
  }, [residentMode, debouncedAptSearch]);

  const isApartmentOccupied = (a) =>
    residentMode || a.status === 'OCCUPIED' || Number(a.activeResidentCount || 0) > 0;

  const openCreate = () => {
    setEditing(null);
    setAptSearch('');
    const firstOccupied = apartments.find(isApartmentOccupied);
    reset({
      apartmentId: firstOccupied?.id || '',
      vehicleType: 'MOTORBIKE',
      licensePlate: '',
      brand: '',
      model: '',
      color: '',
      note: '',
    });
    setModalOpen(true);
  };

  const openEdit = (v) => {
    setEditing(v);
    reset({
      apartmentId: v.apartmentId,
      vehicleType: v.vehicleType,
      licensePlate: v.licensePlate,
      brand: v.brand || '',
      model: v.model || '',
      color: v.color || '',
      note: v.note || '',
    });
    setModalOpen(true);
  };

  const onSubmit = async (values) => {
    try {
      if (editing) {
        await vehiclesApi.update(editing.id, values);
        toast.success('Cập nhật phương tiện thành công');
      } else {
        await vehiclesApi.register(values);
        toast.success('Đăng ký phương tiện thành công');
      }
      setModalOpen(false);
      load(page);
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const handleDeactivate = async () => {
    try {
      await vehiclesApi.deactivate(deactivateTarget.id);
      toast.success('Đã ngừng đăng ký phương tiện');
      setDeactivateTarget(null);
      load(page);
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">
            {residentMode ? 'Phương tiện của tôi' : 'Quản lý phương tiện'}
          </h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Đăng ký, tra cứu biển số và theo dõi trạng thái gửi xe
          </p>
        </div>
        <Button onClick={openCreate}>
          <Plus className="h-4 w-4" /> Đăng ký phương tiện
        </Button>
      </div>

      <Card>
        <SearchFilterBar
          searchValue={keyword}
          onSearchChange={setKeyword}
          searchPlaceholder="Tìm biển số, căn hộ, hãng xe..."
        >
          <Select
            value={typeFilter}
            onChange={(e) => setTypeFilter(e.target.value)}
            className="w-40"
          >
            <option value="">Tất cả loại xe</option>
            <option value="MOTORBIKE">Xe máy</option>
            <option value="CAR">Ô tô</option>
            <option value="OTHER">Khác</option>
          </Select>
          <Select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="w-40"
          >
            <option value="">Mọi trạng thái</option>
            <option value="ACTIVE">Đang hoạt động</option>
            <option value="INACTIVE">Ngừng đăng ký</option>
          </Select>
        </SearchFilterBar>

        <DataTable
          compact
          data={vehicles}
          loading={loading}
          error={error}
          onRetry={() => load(page)}
          columns={[
            {
              key: 'licensePlate',
              title: 'Biển số',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (v) => (
                <span className="font-semibold text-ocean-text">{v.licensePlate}</span>
              ),
            },
            {
              key: 'vehicleType',
              title: 'Loại xe',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (v) => VEHICLE_TYPE_LABELS[v.vehicleType] || v.vehicleType,
            },
            {
              key: 'brand',
              title: 'Hãng / Dòng xe',
              render: (v) => [v.brand, v.model].filter(Boolean).join(' ') || '—',
            },
            {
              key: 'apartmentCode',
              title: 'Căn hộ',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
            },
            { key: 'residentName', title: 'Chủ phương tiện' },
            {
              key: 'registeredAt',
              title: 'Ngày đăng ký',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap text-xs',
              render: (v) => formatDate(v.registeredAt),
            },
            {
              key: 'status',
              title: 'Trạng thái',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (v) => (
                <Badge variant={v.status === 'ACTIVE' ? 'success' : 'neutral'}>
                  {v.status === 'ACTIVE' ? 'Đang hoạt động' : 'Ngừng đăng ký'}
                </Badge>
              ),
            },
            {
              key: 'actions',
              title: 'Thao tác',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (v) =>
                v.status === 'ACTIVE' ? (
                  <div className="flex items-center gap-1">
                    <Button size="sm" variant="ghost" onClick={() => openEdit(v)} title="Sửa">
                      <Edit2 className="h-4 w-4" />
                    </Button>
                    <Button
                      size="sm"
                      variant="ghost"
                      onClick={() => setDeactivateTarget(v)}
                      title="Ngừng đăng ký"
                    >
                      <Ban className="h-4 w-4 text-semantic-danger" />
                    </Button>
                  </div>
                ) : null,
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
        title={editing ? 'Cập nhật phương tiện' : 'Đăng ký phương tiện'}
      >
        <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
          {!residentMode && !editing && (
            <Input
              label="Tìm nhanh căn hộ (mã căn hoặc tầng)"
              placeholder="VD: A0502, A0101..."
              value={aptSearch}
              onChange={(e) => setAptSearch(e.target.value)}
            />
          )}
          <Select
            label="Căn hộ"
            error={errors.apartmentId?.message}
            disabled={Boolean(editing)}
            {...register('apartmentId')}
          >
            <option value="">-- Chọn căn hộ --</option>
            {apartments.map((a) => {
              const occupied = isApartmentOccupied(a);
              const statusText = occupied ? 'Đang sử dụng' : 'Trống - chưa có cư dân';
              return (
                <option key={a.id} value={a.id} disabled={!occupied}>
                  {a.apartmentCode}
                  {a.floorNumber ? ` (Tầng ${a.floorNumber})` : ''} — {statusText}
                </option>
              );
            })}
          </Select>
          <div className="grid grid-cols-2 gap-3">
            <Select
              label="Loại xe"
              error={errors.vehicleType?.message}
              {...register('vehicleType')}
            >
              <option value="MOTORBIKE">Xe máy</option>
              <option value="CAR">Ô tô</option>
              <option value="OTHER">Khác</option>
            </Select>
            <Input
              label="Biển số xe"
              placeholder="VD: 29H1-12345"
              error={errors.licensePlate?.message}
              {...register('licensePlate')}
            />
          </div>
          <div className="grid grid-cols-3 gap-3">
            <Input label="Hãng xe" {...register('brand')} />
            <Input label="Dòng xe" {...register('model')} />
            <Input label="Màu sắc" {...register('color')} />
          </div>
          <Textarea label="Ghi chú" {...register('note')} />
          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setModalOpen(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={isSubmitting}>
              Lưu
            </Button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={Boolean(deactivateTarget)}
        onClose={() => setDeactivateTarget(null)}
        onConfirm={handleDeactivate}
        title="Ngừng đăng ký phương tiện"
        message={`Bạn có chắc muốn ngừng đăng ký biển số "${deactivateTarget?.licensePlate}"?`}
      />
    </div>
  );
}
