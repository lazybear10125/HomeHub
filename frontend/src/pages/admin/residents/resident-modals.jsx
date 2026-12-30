import { RELATIONSHIP_LABELS, formatDate } from '../../../utils/formatters';
import { Badge, Button, Input, Select } from '../../../components/ui';
import { Modal } from '../../../components/modal';

export function ResidentModals({
  ArrowRightLeft,
  Checkbox,
  DataTable,
  RefreshCw,
  ShieldOff,
  activationInfo,
  apartments,
  assignForm,
  assignModal,
  deactivatePreview,
  deactivating,
  editing,
  errors,
  handleAssign,
  handleConfirmDeactivate,
  handleEndOwnership,
  handleEndResidency,
  handleMoveApartment,
  handleRenewTenancy,
  handleSubmit,
  historyResident,
  isSubmitting,
  modalOpen,
  moveForm,
  moveModal,
  onSubmit,
  register,
  renewForm,
  renewModal,
  setActivationInfo,
  setAssignForm,
  setAssignModal,
  setDeactivatePreview,
  setHistoryResident,
  setModalOpen,
  setMoveForm,
  setMoveModal,
  setRenewForm,
  setRenewModal,
  toast,
}) {
  return (
    <>
      <Modal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        title={editing ? 'Cập nhật cư dân' : 'Thêm cư dân'}
      >
        <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
          <Input label="Họ và tên" error={errors.fullName?.message} {...register('fullName')} />
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="CCCD/CMND"
              error={errors.idCardNumber?.message}
              {...register('idCardNumber')}
            />
            <Input label="Số điện thoại" error={errors.phone?.message} {...register('phone')} />
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Email"
              type="email"
              error={errors.email?.message}
              {...register('email')}
            />
            <Select label="Giới tính" {...register('gender')}>
              <option value="Nam">Nam</option>
              <option value="Nữ">Nữ</option>
              <option value="Khác">Khác</option>
            </Select>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input label="Ngày sinh" type="date" {...register('dateOfBirth')} />
            <Input label="Quê quán" {...register('hometown')} />
          </div>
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
        open={Boolean(assignModal)}
        onClose={() => setAssignModal(null)}
        title={`Gán căn hộ cho ${assignModal?.fullName || ''}`}
      >
        <form onSubmit={handleAssign} className="space-y-4">
          <Select
            label="Căn hộ"
            required
            value={assignForm.apartmentId}
            onChange={(e) => setAssignForm({ ...assignForm, apartmentId: e.target.value })}
          >
            <option value="">-- Chọn căn hộ --</option>
            {apartments.map((a) => (
              <option key={a.id} value={a.id}>
                {a.apartmentCode} ({a.floorName})
              </option>
            ))}
          </Select>
          <Select
            label="Vai trò cư trú"
            value={assignForm.relationshipType}
            onChange={(e) => setAssignForm({ ...assignForm, relationshipType: e.target.value })}
          >
            <option value="OWNER">Chủ hộ</option>
            <option value="MEMBER">Thành viên</option>
            <option value="TENANT">Người thuê</option>
          </Select>
          <Input
            label="Ngày bắt đầu"
            type="date"
            required
            value={assignForm.startDate}
            onChange={(e) => setAssignForm({ ...assignForm, startDate: e.target.value })}
          />
          <Checkbox
            label="Là đại diện chính của căn hộ"
            checked={assignForm.primaryResident}
            onChange={(e) => setAssignForm({ ...assignForm, primaryResident: e.target.checked })}
          />
          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setAssignModal(null)}>
              Hủy
            </Button>
            <Button type="submit">Xác nhận</Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(historyResident)}
        onClose={() => setHistoryResident(null)}
        title={`Lịch sử cư trú — ${historyResident?.fullName || ''}`}
        maxWidth="max-w-3xl"
      >
        <DataTable
          data={historyResident?.residencies || []}
          emptyTitle="Chưa có lịch sử cư trú"
          columns={[
            {
              key: 'apartmentCode',
              title: 'Căn hộ',
              render: (x) => <strong>{x.apartmentCode}</strong>,
            },
            {
              key: 'relationshipType',
              title: 'Vai trò',
              render: (x) => RELATIONSHIP_LABELS[x.relationshipType],
            },
            { key: 'startDate', title: 'Bắt đầu', render: (x) => formatDate(x.startDate) },
            { key: 'endDate', title: 'Kết thúc', render: (x) => formatDate(x.endDate) },
            {
              key: 'active',
              title: 'Trạng thái',
              render: (x) => (
                <Badge variant={x.active ? 'success' : 'neutral'}>
                  {x.active ? 'Đang ở' : 'Đã chuyển/kết thúc'}
                </Badge>
              ),
            },
            {
              key: 'actions',
              title: 'Thao tác',
              render: (x) =>
                x.active ? (
                  <div className="flex flex-wrap gap-1.5">
                    {x.relationshipType === 'TENANT' && (
                      <Button
                        size="sm"
                        variant="secondary"
                        onClick={() => {
                          setRenewModal(x);
                          setRenewForm({
                            newEndDate: x.endDate || new Date().toISOString().slice(0, 10),
                            note: '',
                          });
                        }}
                      >
                        <RefreshCw className="h-3.5 w-3.5" /> Gia hạn
                      </Button>
                    )}
                    <Button
                      size="sm"
                      variant="secondary"
                      onClick={() => {
                        setMoveModal(x);
                        setMoveForm({
                          ...moveForm,
                          newApartmentId: apartments.find((a) => a.id !== x.apartmentId)?.id || '',
                        });
                      }}
                    >
                      <ArrowRightLeft className="h-3.5 w-3.5" /> Chuyển căn
                    </Button>
                    <Button size="sm" variant="danger" onClick={() => handleEndResidency(x.id)}>
                      Kết thúc
                    </Button>
                  </div>
                ) : null,
            },
          ]}
        />
        {historyResident?.ownerships?.length > 0 && (
          <div className="mt-5 pt-4 border-t border-ocean-border/15 space-y-2">
            <h4 className="text-sm font-semibold text-ocean-text">Quyền sở hữu căn hộ</h4>
            {historyResident.ownerships.map((own) => (
              <div
                key={own.id}
                className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-ocean-border/15 p-3 text-xs"
              >
                <div>
                  <strong>{own.apartmentCode}</strong> · {own.ownershipType} (
                  {own.ownershipPercentage ?? 100}%)
                  {own.ownershipCertificateNo ? ` · Số sổ: ${own.ownershipCertificateNo}` : ''}
                  <div className="text-ocean-text/60 mt-0.5">
                    Từ {formatDate(own.startDate)}
                    {own.endDate ? ` · Đến ${formatDate(own.endDate)}` : ''}
                  </div>
                </div>
                <div className="flex items-center gap-2">
                  <Badge variant={own.active ? 'success' : 'neutral'}>
                    {own.active ? 'Đang sở hữu' : 'Đã kết thúc'}
                  </Badge>
                  {own.active && (
                    <Button size="sm" variant="danger" onClick={() => handleEndOwnership(own.id)}>
                      <ShieldOff className="h-3.5 w-3.5" /> Kết thúc sở hữu
                    </Button>
                  )}
                </div>
              </div>
            ))}
          </div>
        )}
      </Modal>

      <Modal
        open={Boolean(moveModal)}
        onClose={() => setMoveModal(null)}
        title={`Chuyển từ căn ${moveModal?.apartmentCode || ''}`}
      >
        <form onSubmit={handleMoveApartment} className="space-y-4">
          <Select
            label="Căn hộ mới"
            required
            value={moveForm.newApartmentId}
            onChange={(e) => setMoveForm({ ...moveForm, newApartmentId: e.target.value })}
          >
            {apartments
              .filter((a) => a.id !== moveModal?.apartmentId)
              .map((a) => (
                <option key={a.id} value={a.id}>
                  {a.apartmentCode} ({a.floorName})
                </option>
              ))}
          </Select>
          <Select
            label="Vai trò cư trú"
            value={moveForm.relationshipType}
            onChange={(e) => setMoveForm({ ...moveForm, relationshipType: e.target.value })}
          >
            <option value="OWNER">Chủ hộ</option>
            <option value="MEMBER">Thành viên</option>
            <option value="TENANT">Người thuê</option>
          </Select>
          <Input
            label="Ngày chuyển"
            type="date"
            required
            value={moveForm.moveDate}
            onChange={(e) => setMoveForm({ ...moveForm, moveDate: e.target.value })}
          />
          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setMoveModal(null)}>
              Hủy
            </Button>
            <Button type="submit">Xác nhận chuyển</Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(renewModal)}
        onClose={() => setRenewModal(null)}
        title={`Gia hạn hợp đồng thuê — ${renewModal?.apartmentCode || ''}`}
      >
        <form onSubmit={handleRenewTenancy} className="space-y-4">
          <Input
            label="Ngày hết hạn mới"
            type="date"
            required
            value={renewForm.newEndDate}
            onChange={(e) => setRenewForm({ ...renewForm, newEndDate: e.target.value })}
          />
          <Input
            label="Ghi chú"
            value={renewForm.note}
            onChange={(e) => setRenewForm({ ...renewForm, note: e.target.value })}
          />
          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setRenewModal(null)}>
              Hủy
            </Button>
            <Button type="submit">Xác nhận gia hạn</Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(activationInfo)}
        onClose={() => setActivationInfo(null)}
        title={`Kích hoạt tài khoản — ${activationInfo?.fullName || ''}`}
      >
        <div className="space-y-3 text-sm">
          <p className="text-ocean-text/75">
            Tên đăng nhập: <strong>{activationInfo?.username}</strong>. Gửi liên kết bên dưới cho cư
            dân thiết lập mật khẩu:
          </p>
          <input
            readOnly
            value={activationInfo?.activationLink || ''}
            onClick={(e) => e.target.select()}
            className="w-full rounded-lg border border-ocean-border/25 bg-ocean-surface px-3 py-2 text-xs font-mono"
          />
          <div className="flex justify-end">
            <Button
              size="sm"
              onClick={() => {
                navigator.clipboard?.writeText(activationInfo?.activationLink || '');
                toast.success('Đã sao chép liên kết kích hoạt');
              }}
            >
              Sao chép liên kết
            </Button>
          </div>
        </div>
      </Modal>

      <Modal
        open={!!deactivatePreview}
        onClose={() => !deactivating && setDeactivatePreview(null)}
        title={`Vô hiệu hóa hồ sơ cư dân: ${deactivatePreview?.fullName || ''}`}
        maxWidth="max-w-lg"
      >
        {deactivatePreview && (
          <div className="space-y-4 text-sm">
            {deactivatePreview.blocked ? (
              <div className="rounded-xl border border-semantic-danger/30 bg-red-50/70 p-4 space-y-2">
                <p className="font-semibold text-semantic-danger">
                  Không thể vô hiệu hóa hồ sơ cư dân này
                </p>
                <ul className="list-disc pl-5 space-y-1 text-ocean-text/85">
                  {(deactivatePreview.blockReasons || []).map((reason, idx) => (
                    <li key={idx}>{reason}</li>
                  ))}
                </ul>
              </div>
            ) : (
              <div className="space-y-3">
                <p className="text-ocean-text/80">
                  Hồ sơ cư dân sẽ được chuyển sang trạng thái vô hiệu hóa (soft-delete). Các mục sau
                  sẽ bị ảnh hưởng:
                </p>
                <ul className="list-disc pl-5 space-y-1.5 text-ocean-text/85">
                  <li>
                    <strong>Phương tiện:</strong>{' '}
                    {deactivatePreview.activeVehicleCount > 0
                      ? `Ngừng đăng ký ${deactivatePreview.activeVehicleCount} phương tiện đang hoạt động.`
                      : 'Không có phương tiện đang hoạt động.'}
                  </li>
                  <li>
                    <strong>Tài khoản liên kết:</strong> {deactivatePreview.accountNote}
                  </li>
                  <li>
                    <strong>Yêu cầu &amp; lời mời đang chờ:</strong> Hủy{' '}
                    {deactivatePreview.pendingRequestCount} yêu cầu cư trú và{' '}
                    {deactivatePreview.pendingInvitationCount} lời mời đang chờ.
                  </li>
                  <li>
                    <strong>Dữ liệu lịch sử:</strong> Hóa đơn, phản ánh, hợp đồng và lịch sử cư trú
                    cũ vẫn được giữ nguyên để tra cứu.
                  </li>
                </ul>
              </div>
            )}

            <div className="flex justify-end gap-2 pt-2">
              <Button
                variant="secondary"
                disabled={deactivating}
                onClick={() => setDeactivatePreview(null)}
              >
                {deactivatePreview.blocked ? 'Đóng' : 'Hủy'}
              </Button>
              {!deactivatePreview.blocked && (
                <Button variant="danger" loading={deactivating} onClick={handleConfirmDeactivate}>
                  Vô hiệu hóa
                </Button>
              )}
            </div>
          </div>
        )}
      </Modal>
    </>
  );
}
