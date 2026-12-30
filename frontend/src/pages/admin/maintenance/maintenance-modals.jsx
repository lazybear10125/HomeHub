import { ASSET_CATEGORY_LABELS } from '../../../utils/formatters';
import { Button, Input, Select, Textarea } from '../../../components/ui';
import { Modal } from '../../../components/modal';

export function MaintenanceModals({
  Copy,
  QrCodeSvg,
  assetFormHook,
  assetModal,
  assetQrUrl,
  assets,
  buildings,
  editingAsset,
  editingSched,
  handleRecordLog,
  handleSaveAsset,
  handleSaveSched,
  isNativePlatform,
  logFormHook,
  logModal,
  logScheduleTitle,
  qrAsset,
  schedFormHook,
  schedModal,
  setAssetModal,
  setLogModal,
  setQrAsset,
  setSchedModal,
  submitting,
  technicians,
  toast,
}) {
  return (
    <>
      <Modal
        open={assetModal}
        onClose={() => setAssetModal(false)}
        title={editingAsset ? 'Cập nhật thiết bị' : 'Thêm thiết bị mới'}
      >
        <form
          noValidate
          onSubmit={assetFormHook.handleSubmit(handleSaveAsset)}
          className="space-y-4"
        >
          <div className="grid grid-cols-2 gap-3">
            <Input
              label="Mã thiết bị *"
              error={assetFormHook.formState.errors.code?.message}
              {...assetFormHook.register('code')}
            />
            <Select
              label="Nhóm thiết bị"
              error={assetFormHook.formState.errors.category?.message}
              {...assetFormHook.register('category')}
            >
              {Object.entries(ASSET_CATEGORY_LABELS).map(([k, v]) => (
                <option key={k} value={k}>
                  {v}
                </option>
              ))}
            </Select>
          </div>
          <Input
            label="Tên thiết bị *"
            error={assetFormHook.formState.errors.name?.message}
            {...assetFormHook.register('name')}
          />
          <div className="grid grid-cols-2 gap-3">
            <Select label="Tòa nhà" {...assetFormHook.register('buildingId')}>
              <option value="">-- Chung tòa nhà --</option>
              {buildings.map((b) => (
                <option key={b.id} value={b.id}>
                  {b.name}
                </option>
              ))}
            </Select>
            <Input label="Vị trí đặt" {...assetFormHook.register('location')} />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <Input label="Số serial" {...assetFormHook.register('serialNumber')} />
            <Select label="Trạng thái" {...assetFormHook.register('status')}>
              <option value="ACTIVE">Đang vận hành</option>
              <option value="MAINTENANCE">Đang bảo trì</option>
              <option value="RETIRED">Ngừng sử dụng</option>
            </Select>
          </div>
          <Textarea label="Ghi chú" {...assetFormHook.register('note')} />
          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setAssetModal(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={submitting}>
              Lưu
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={schedModal}
        onClose={() => setSchedModal(false)}
        title={editingSched ? 'Cập nhật lịch bảo trì' : 'Tạo lịch bảo trì'}
      >
        <form
          noValidate
          onSubmit={schedFormHook.handleSubmit(handleSaveSched)}
          className="space-y-4"
        >
          <Select
            label="Thiết bị *"
            error={schedFormHook.formState.errors.assetId?.message}
            {...schedFormHook.register('assetId')}
          >
            <option value="">-- Chọn thiết bị --</option>
            {assets.map((a) => (
              <option key={a.id} value={a.id}>
                {a.code} - {a.name}
              </option>
            ))}
          </Select>
          <Input
            label="Tiêu đề lịch bảo trì *"
            error={schedFormHook.formState.errors.title?.message}
            {...schedFormHook.register('title')}
          />
          <div className="grid grid-cols-2 gap-3">
            <Input
              label="Chu kỳ (ngày) *"
              type="number"
              min={1}
              error={schedFormHook.formState.errors.frequencyDays?.message}
              {...schedFormHook.register('frequencyDays')}
            />
            <Input
              label="Ngày kế tiếp *"
              type="date"
              error={schedFormHook.formState.errors.nextDueDate?.message}
              {...schedFormHook.register('nextDueDate')}
            />
          </div>
          <Select
            label="Kỹ thuật viên phụ trách"
            {...schedFormHook.register('assignedTechnicianId')}
          >
            <option value="">-- Chưa chỉ định --</option>
            {technicians.map((t) => (
              <option key={t.id} value={t.id}>
                {t.fullName} ({t.username})
              </option>
            ))}
          </Select>
          <Textarea label="Mô tả công việc" {...schedFormHook.register('description')} />
          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setSchedModal(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={submitting}>
              Lưu lịch
            </Button>
          </div>
        </form>
      </Modal>

      <Modal open={logModal} onClose={() => setLogModal(false)} title="Ghi nhận kết quả bảo trì">
        <form noValidate onSubmit={logFormHook.handleSubmit(handleRecordLog)} className="space-y-4">
          {logScheduleTitle && (
            <div className="rounded-lg border border-ocean-primary/25 bg-ocean-surface/50 px-3 py-2 text-xs text-ocean-text">
              Đang hoàn thành lịch bảo trì: <strong>{logScheduleTitle}</strong>
            </div>
          )}
          <Select
            label="Thiết bị *"
            error={logFormHook.formState.errors.assetId?.message}
            {...logFormHook.register('assetId')}
          >
            <option value="">-- Chọn thiết bị --</option>
            {assets.map((a) => (
              <option key={a.id} value={a.id}>
                {a.code} - {a.name}
              </option>
            ))}
          </Select>
          <div className="grid grid-cols-2 gap-3">
            <Select label="Kết quả" {...logFormHook.register('result')}>
              <option value="COMPLETED">Hoàn thành tốt</option>
              <option value="ISSUE_FOUND">Phát hiện sự cố</option>
            </Select>
            <Input
              label="Chi phí (VNĐ)"
              type="number"
              min={0}
              error={logFormHook.formState.errors.cost?.message}
              {...logFormHook.register('cost')}
            />
          </div>
          <Textarea
            label="Nội dung thực hiện & ghi chú kỹ thuật *"
            rows={4}
            error={logFormHook.formState.errors.summary?.message}
            {...logFormHook.register('summary')}
          />
          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setLogModal(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={submitting}>
              Ghi nhận
            </Button>
          </div>
        </form>
      </Modal>
      <Modal
        open={Boolean(qrAsset)}
        onClose={() => setQrAsset(null)}
        title={qrAsset ? `Mã QR thiết bị: ${qrAsset.code}` : 'Mã QR thiết bị'}
      >
        {qrAsset && (
          <div className="space-y-4 flex flex-col items-center text-center">
            <QrCodeSvg value={assetQrUrl(qrAsset)} size={210} label={`Mã QR ${qrAsset.code}`} />
            <div className="text-sm space-y-1">
              <div className="font-semibold text-ocean-text">
                {qrAsset.code} · {qrAsset.name}
              </div>
              <div className="text-xs text-ocean-text/65">
                {qrAsset.location || qrAsset.buildingName || 'Thiết bị chung tòa nhà'}
              </div>
              <div className="text-xs font-mono text-ocean-text/60 break-all">
                {assetQrUrl(qrAsset)}
              </div>
            </div>
            <div className="flex gap-2 pt-2">
              <Button
                size="sm"
                variant="secondary"
                onClick={() => {
                  navigator.clipboard?.writeText(assetQrUrl(qrAsset));
                  toast.success('Đã sao chép đường dẫn thiết bị');
                }}
              >
                <Copy className="h-3.5 w-3.5" /> Sao chép link
              </Button>
              {!isNativePlatform() && (
                <Button size="sm" onClick={() => window.print()}>
                  In tem QR
                </Button>
              )}
            </div>
          </div>
        )}
      </Modal>
    </>
  );
}
