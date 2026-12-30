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
import { Modal } from '../../components/modal';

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

      <Modal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        title={editing ? `Cập nhật căn hộ ${editing.apartmentCode}` : 'Thêm căn hộ mới'}
      >
        <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
          {editing?.codeLocked && (
            <div className="rounded-lg border border-amber-300 bg-amber-50 px-3 py-2 text-xs text-amber-800 flex items-center gap-2">
              <Lock className="h-4 w-4 shrink-0" />
              <span>
                Căn hộ đã phát sinh dữ liệu liên kết (cư dân, sở hữu, hóa đơn hoặc phản ánh) nên Tòa
                nhà, Tầng, Số căn và Mã căn hộ được cố định.
              </span>
            </div>
          )}

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <Select
              label="Tòa nhà"
              disabled={Boolean(editing?.codeLocked)}
              error={errors.buildingId?.message}
              {...register('buildingId')}
            >
              <option value="">-- Chọn tòa --</option>
              {buildings.map((b) => (
                <option key={b.id} value={b.id}>
                  {b.name} ({b.code})
                </option>
              ))}
            </Select>
            <Input
              label="Số tầng (từ tầng 5)"
              type="number"
              min="5"
              disabled={Boolean(editing?.codeLocked)}
              placeholder="VD: 12"
              error={errors.floorNumber?.message}
              {...register('floorNumber')}
            />
            <Input
              label="Số căn hộ"
              disabled={Boolean(editing?.codeLocked)}
              placeholder="VD: 05"
              error={errors.apartmentNumber?.message}
              {...register('apartmentNumber')}
            />
          </div>

          <div className="rounded-lg border border-ocean-primary/25 bg-ocean-surface/50 px-3.5 py-2.5 flex items-center justify-between">
            <span className="text-xs font-medium text-ocean-text/75">
              Mã căn hộ hệ thống sinh tự động (Building + Tầng + Số căn):
            </span>
            <span className="font-bold text-base text-ocean-primary-strong tracking-wide">
              {previewCode}
            </span>
          </div>

          <div className="grid grid-cols-2 gap-3">
            <Input
              label="Diện tích (m²)"
              type="number"
              step="0.01"
              error={errors.area?.message}
              {...register('area')}
            />
            <Input
              label="Số phòng"
              type="number"
              error={errors.roomCount?.message}
              {...register('roomCount')}
            />
          </div>
          <Select label="Trạng thái" error={errors.status?.message} {...register('status')}>
            <option value="EMPTY">Trống</option>
            <option value="OCCUPIED">Đang sử dụng</option>
            <option value="MAINTENANCE">Đang bảo trì</option>
          </Select>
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

      <Modal
        open={Boolean(detailApt)}
        onClose={() => setDetailApt(null)}
        title={`Chi tiết căn hộ ${detailApt?.apartmentCode || ''}`}
        maxWidth="max-w-4xl"
      >
        {detailApt && (
          <div className="space-y-5 text-sm">
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 bg-ocean-surface p-3.5 rounded-lg border border-ocean-border/15">
              <div>
                <span className="text-ocean-text/65">Mã căn hộ:</span>{' '}
                <strong>{detailApt.apartmentCode}</strong>
              </div>
              <div>
                <span className="text-ocean-text/65">Tòa nhà:</span>{' '}
                <strong>{detailApt.buildingName || '—'}</strong>
              </div>
              <div>
                <span className="text-ocean-text/65">Tầng:</span>{' '}
                <strong>
                  {detailApt.floorName} ({detailApt.floorNumber})
                </strong>
              </div>
              <div>
                <span className="text-ocean-text/65">Số căn hộ:</span>{' '}
                <strong>{detailApt.apartmentNumber}</strong>
              </div>
              <div>
                <span className="text-ocean-text/65">Diện tích:</span>{' '}
                <strong>{detailApt.area} m²</strong>
              </div>
              <div>
                <span className="text-ocean-text/65">Số phòng:</span>{' '}
                <strong>{detailApt.roomCount}</strong>
              </div>
              <div>
                <span className="text-ocean-text/65">Trạng thái:</span>{' '}
                <Badge variant={detailStatusMeta.variant}>{detailStatusMeta.label}</Badge>
              </div>
              {detailApt.note && (
                <div className="col-span-2 sm:col-span-4 text-xs text-ocean-text/75">
                  <span className="text-ocean-text/65">Ghi chú:</span> {detailApt.note}
                </div>
              )}
            </div>

            <div>
              <h4 className="font-semibold text-ocean-text mb-2">Chủ sở hữu căn hộ</h4>
              <DataTable
                data={detailApt.owners || []}
                emptyTitle="Chưa có thông tin chủ sở hữu"
                columns={[
                  { key: 'residentName', title: 'Họ tên' },
                  { key: 'residentPhone', title: 'SĐT' },
                  {
                    key: 'ownershipType',
                    title: 'Hình thức',
                    render: (o) =>
                      `${OWNERSHIP_TYPE_LABELS[o.ownershipType] || o.ownershipType} (${o.ownershipPercentage ?? 100}%)`,
                  },
                  { key: 'startDate', title: 'Từ ngày', render: (o) => formatDate(o.startDate) },
                  {
                    key: 'active',
                    title: 'Tình trạng',
                    render: (o) => (
                      <Badge variant={o.active ? 'success' : 'neutral'}>
                        {o.active ? 'Đang sở hữu' : 'Đã kết thúc'}
                      </Badge>
                    ),
                  },
                ]}
              />
            </div>

            <div>
              <h4 className="font-semibold text-ocean-text mb-2">Lịch sử & Danh sách cư trú</h4>
              <DataTable
                data={detailApt.activeResidents || []}
                emptyTitle="Chưa có lịch sử cư trú"
                columns={[
                  { key: 'residentName', title: 'Họ tên' },
                  { key: 'residentPhone', title: 'SĐT' },
                  {
                    key: 'relationshipType',
                    title: 'Vai trò',
                    render: (r) => RELATIONSHIP_LABELS[r.relationshipType] || r.relationshipType,
                  },
                  { key: 'startDate', title: 'Từ ngày', render: (r) => formatDate(r.startDate) },
                  { key: 'endDate', title: 'Đến ngày', render: (r) => formatDate(r.endDate) },
                  {
                    key: 'active',
                    title: 'Tình trạng',
                    render: (r) => (
                      <Badge variant={r.active ? 'success' : 'neutral'}>
                        {r.active ? 'Đang ở' : 'Đã kết thúc'}
                      </Badge>
                    ),
                  },
                ]}
              />
            </div>

            {detailApt.pendingRequests?.length > 0 && (
              <div>
                <h4 className="font-semibold text-ocean-text mb-2">
                  Yêu cầu liên kết đang chờ xử lý ({detailApt.pendingRequests.length})
                </h4>
                <DataTable
                  data={detailApt.pendingRequests}
                  columns={[
                    { key: 'residentName', title: 'Người đăng ký' },
                    { key: 'residentPhone', title: 'SĐT' },
                    {
                      key: 'requestType',
                      title: 'Loại',
                      render: (r) => RESIDENCY_REQUEST_TYPE_LABELS[r.requestType] || r.requestType,
                    },
                    {
                      key: 'status',
                      title: 'Trạng thái',
                      render: (r) => {
                        const meta = RESIDENCY_REQUEST_STATUS_META[r.status] || {
                          label: r.status,
                          variant: 'neutral',
                        };
                        return <Badge variant={meta.variant}>{meta.label}</Badge>;
                      },
                    },
                    {
                      key: 'submittedAt',
                      title: 'Ngày gửi',
                      render: (r) => formatDateTime(r.submittedAt),
                    },
                  ]}
                />
              </div>
            )}

            {detailApt.relationshipLogs?.length > 0 && (
              <div>
                <h4 className="font-semibold text-ocean-text mb-2">
                  Nhật ký biến động quan hệ căn hộ
                </h4>
                <div className="space-y-1.5 max-h-48 overflow-y-auto rounded-lg border border-ocean-border/15 p-3 bg-ocean-surface/30">
                  {detailApt.relationshipLogs.map((l) => (
                    <div
                      key={l.id}
                      className="text-xs border-l-2 border-ocean-primary/40 pl-2.5 py-0.5"
                    >
                      <span className="font-medium text-ocean-text">{l.details}</span>
                      {l.fromStatus && l.toStatus && (
                        <span className="text-ocean-primary ml-1">
                          ({l.fromStatus} → {l.toStatus})
                        </span>
                      )}
                      <span className="text-ocean-text/55">
                        {' '}
                        · {l.actorName} ({formatDateTime(l.createdAt)})
                      </span>
                    </div>
                  ))}
                </div>
              </div>
            )}
          </div>
        )}
      </Modal>
    </div>
  );
}
