import { useCallback, useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Edit2, Eye, Lock, Plus, Trash2 } from 'lucide-react';
import { buildingApi } from '../../services/endpoints';
import { apartmentSchema } from '../../schemas/forms';
import { useDebounce } from '../../hooks/use-debounce';
import {
  APARTMENT_STATUS_META,
  OWNERSHIP_TYPE_LABELS,
  RELATIONSHIP_LABELS,
  RESIDENCY_REQUEST_STATUS_META,
  RESIDENCY_REQUEST_TYPE_LABELS,
  extractApiError,
  formatDate,
  formatDateTime,
} from '../../utils/formatters';
import { authAlert, authToast, mapAuthApiError } from '../../utils/swal';
import { Badge, Button, Card, Input, Select, Textarea } from '../../components/ui';
import { DataTable, Pagination, SearchFilterBar } from '../../components/data-table';
import { ApartmentModals } from './apartments/apartment-modals';

function computePreviewCode(buildingCode, floorNumber, apartmentNumber) {
  if (!buildingCode || !floorNumber || !apartmentNumber) return '—';
  const b = String(buildingCode).trim().toUpperCase();
  const fNum = Number(floorNumber);
  if (!Number.isFinite(fNum) || fNum < 1) return '—';
  const fPart = fNum < 10 ? `0${fNum}` : String(fNum);
  const rawApt = String(apartmentNumber).trim().toUpperCase();
  if (!rawApt) return '—';
  const aPart = /^\d+$/.test(rawApt) && Number(rawApt) < 10 ? `0${Number(rawApt)}` : rawApt;
  return `${b}${fPart}${aPart}`;
}

export function ApartmentsPage() {
  const [apartments, setApartments] = useState([]);
  const [buildings, setBuildings] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [keyword, setKeyword] = useState('');
  const [buildingIdFilter, setBuildingIdFilter] = useState('');
  const [floorNumberFilter, setFloorNumberFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState(null);
  const [detailApt, setDetailApt] = useState(null);

  const debouncedKeyword = useDebounce(keyword);

  const {
    register,
    handleSubmit,
    reset,
    watch,
    formState: { errors, isSubmitting },
  } = useForm({ resolver: zodResolver(apartmentSchema) });

  const watchedBuildingId = watch('buildingId');
  const watchedFloorNumber = watch('floorNumber');
  const watchedApartmentNumber = watch('apartmentNumber');

  const selectedBuildingObj = buildings.find((b) => String(b.id) === String(watchedBuildingId));
  const previewCode = editing?.codeLocked
    ? editing.apartmentCode
    : computePreviewCode(selectedBuildingObj?.code, watchedFloorNumber, watchedApartmentNumber);

  const load = useCallback(
    async (targetPage = 0) => {
      setLoading(true);
      setError('');
      try {
        const [aptRes, bList] = await Promise.all([
          buildingApi.apartments({
            keyword: debouncedKeyword || undefined,
            buildingId: buildingIdFilter || undefined,
            floorNumber: floorNumberFilter || undefined,
            status: statusFilter || undefined,
            page: targetPage,
            size: 10,
          }),
          buildingApi.buildings(),
        ]);
        setApartments(aptRes.content || []);
        setPage(aptRes.page);
        setTotalPages(aptRes.totalPages);
        setTotalElements(aptRes.totalElements);
        setBuildings(bList || []);
      } catch (err) {
        setError(extractApiError(err));
      } finally {
        setLoading(false);
      }
    },
    [debouncedKeyword, buildingIdFilter, floorNumberFilter, statusFilter],
  );

  useEffect(() => {
    load(0);
  }, [load]);

  const openCreate = () => {
    setEditing(null);
    reset({
      buildingId: buildingIdFilter || buildings[0]?.id || '',
      floorNumber: 5,
      apartmentNumber: '',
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
      buildingId: apt.buildingId || buildings[0]?.id || '',
      floorNumber: apt.floorNumber,
      apartmentNumber: apt.apartmentNumber,
      area: apt.area,
      roomCount: apt.roomCount,
      status: apt.status,
      note: apt.note || '',
    });
    setModalOpen(true);
  };

  const onSubmit = async (values) => {
    const payload = {
      ...values,
      buildingId: Number(values.buildingId),
      floorNumber: Number(values.floorNumber),
      apartmentNumber: values.apartmentNumber.trim().toUpperCase(),
    };
    try {
      if (editing) {
        const updated = await buildingApi.updateApartment(editing.id, payload);
        authToast.success(`Đã cập nhật căn hộ ${updated.apartmentCode}`);
      } else {
        const created = await buildingApi.createApartment(payload);
        authToast.success(`Đã thêm căn hộ ${created.apartmentCode}`);
      }
      setModalOpen(false);
      load(page);
    } catch (err) {
      await authAlert.error({
        title: editing ? 'Không thể cập nhật căn hộ' : 'Không thể thêm căn hộ',
        text: mapAuthApiError(err),
      });
    }
  };

  const openDetail = async (id) => {
    try {
      setDetailApt(await buildingApi.getApartment(id));
    } catch (err) {
      authToast.error(mapAuthApiError(err));
    }
  };

  const handleDelete = async (apt) => {
    const confirmed = await authAlert.confirm({
      title: `Xóa căn hộ ${apt.apartmentCode}?`,
      text: 'Hệ thống sẽ từ chối xóa nếu căn hộ đang có cư dân sinh sống, chủ sở hữu hoặc yêu cầu chờ duyệt.',
      confirmButtonText: 'Xóa căn hộ',
      cancelButtonText: 'Hủy',
    });
    if (!confirmed) return;

    try {
      await buildingApi.deleteApartment(apt.id);
      authToast.success(`Đã xóa căn hộ ${apt.apartmentCode}`);
      load(page);
    } catch (err) {
      await authAlert.error({
        title: 'Không thể xóa căn hộ',
        text: mapAuthApiError(err),
      });
    }
  };

  const detailStatusMeta = detailApt
    ? APARTMENT_STATUS_META[detailApt.status] || {
        label: detailApt.status,
        variant: 'neutral',
      }
    : null;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Quản lý căn hộ</h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Quản lý mã căn hộ định danh, diện tích, chủ sở hữu và lịch sử cư trú
          </p>
        </div>
        <Button onClick={openCreate}>
          <Plus className="h-4 w-4" /> Thêm căn hộ
        </Button>
      </div>

      <Card>
        <SearchFilterBar
          searchValue={keyword}
          onSearchChange={setKeyword}
          searchPlaceholder="Tìm theo mã căn hộ (A1205), số căn (05), tòa nhà..."
        >
          <Select
            value={buildingIdFilter}
            onChange={(e) => setBuildingIdFilter(e.target.value)}
            className="w-40"
          >
            <option value="">Tất cả tòa nhà</option>
            {buildings.map((b) => (
              <option key={b.id} value={b.id}>
                {b.name} ({b.code})
              </option>
            ))}
          </Select>
          <Input
            type="number"
            min="1"
            placeholder="Số tầng..."
            value={floorNumberFilter}
            onChange={(e) => setFloorNumberFilter(e.target.value)}
            className="w-28"
          />
          <Select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="w-40"
          >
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
            {
              key: 'apartmentCode',
              title: 'Mã căn hộ',
              render: (a) => (
                <span className="inline-flex items-center gap-1 rounded bg-ocean-surface px-2 py-0.5 font-semibold text-ocean-primary-strong border border-ocean-primary/20">
                  {a.apartmentCode}
                  {a.codeLocked && (
                    <Lock
                      className="h-3 w-3 text-ocean-text/50"
                      title="Đã khóa đổi mã do có dữ liệu liên kết"
                    />
                  )}
                </span>
              ),
            },
            { key: 'buildingName', title: 'Tòa nhà', render: (a) => a.buildingName || '—' },
            { key: 'floorNumber', title: 'Tầng', render: (a) => a.floorNumber ?? '—' },
            { key: 'apartmentNumber', title: 'Số căn hộ', render: (a) => a.apartmentNumber || '—' },
            { key: 'area', title: 'Diện tích', render: (a) => `${a.area} m²` },
            {
              key: 'status',
              title: 'Trạng thái',
              render: (a) => {
                const m = APARTMENT_STATUS_META[a.status] || {
                  label: a.status,
                  variant: 'neutral',
                };
                return (
                  <div className="space-y-0.5">
                    <Badge variant={m.variant}>{m.label}</Badge>
                    <div className="text-[11px] text-ocean-text/55">
                      SH: {a.activeOwnerCount ?? 0} · Ở: {a.activeResidentCount ?? 0}
                    </div>
                  </div>
                );
              },
            },
            {
              key: 'actions',
              title: 'Thao tác',
              render: (a) => (
                <div className="flex items-center gap-1">
                  <Button
                    size="sm"
                    variant="ghost"
                    onClick={() => openDetail(a.id)}
                    title="Chi tiết"
                  >
                    <Eye className="h-4 w-4" />
                  </Button>
                  <Button size="sm" variant="ghost" onClick={() => openEdit(a)} title="Sửa">
                    <Edit2 className="h-4 w-4" />
                  </Button>
                  <Button size="sm" variant="ghost" onClick={() => handleDelete(a)} title="Xóa">
                    <Trash2 className="h-4 w-4 text-semantic-danger" />
                  </Button>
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

      <ApartmentModals
        DataTable={DataTable}
        OWNERSHIP_TYPE_LABELS={OWNERSHIP_TYPE_LABELS}
        RESIDENCY_REQUEST_STATUS_META={RESIDENCY_REQUEST_STATUS_META}
        RESIDENCY_REQUEST_TYPE_LABELS={RESIDENCY_REQUEST_TYPE_LABELS}
        buildings={buildings}
        detailApt={detailApt}
        detailStatusMeta={detailStatusMeta}
        editing={editing}
        errors={errors}
        formatDateTime={formatDateTime}
        handleSubmit={handleSubmit}
        isSubmitting={isSubmitting}
        modalOpen={modalOpen}
        onSubmit={onSubmit}
        previewCode={previewCode}
        register={register}
        setDetailApt={setDetailApt}
        setModalOpen={setModalOpen}
      />
    </div>
  );
}
