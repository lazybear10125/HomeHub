import { RELATIONSHIP_LABELS, formatDate } from '../../../utils/formatters';
import { Badge, Button, Input, Select, Textarea } from '../../../components/ui';
import { Modal } from '../../../components/modal';

export function ApartmentModals({
  DataTable,
  OWNERSHIP_TYPE_LABELS,
  RESIDENCY_REQUEST_STATUS_META,
  RESIDENCY_REQUEST_TYPE_LABELS,
  buildings,
  detailApt,
  detailStatusMeta,
  editing,
  errors,
  formatDateTime,
  handleSubmit,
  isSubmitting,
  modalOpen,
  onSubmit,
  previewCode,
  register,
  setDetailApt,
  setModalOpen,
}) {
  return (
    <>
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
    </>
  );
}
