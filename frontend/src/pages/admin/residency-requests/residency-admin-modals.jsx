import { CheckCircle2, Download, FileWarning, Search, XCircle } from 'lucide-react';
import {
  DOCUMENT_TYPE_LABELS,
  OWNERSHIP_TYPE_LABELS,
  REGISTRATION_CHANNEL_LABELS,
  RESIDENCY_REQUEST_TYPE_LABELS,
  formatDate,
  formatDateTime,
} from '../../../utils/formatters';
import { Button, Input, Select, Textarea } from '../../../components/ui';
import { Modal } from '../../../components/modal';

export function ResidencyAdminModals({
  actionMode,
  actionReason,
  buildings,
  detail,
  handleApprove,
  handleDownloadProtectedDocument,
  handleLookupOfflineApartment,
  handleOfflineSubmit,
  handleReasonSubmit,
  offlineAptInfo,
  offlineAptLoading,
  offlineAptNum,
  offlineBuildingId,
  offlineCode,
  offlineFloorInput,
  offlineForm,
  offlineLookupMode,
  offlineOpen,
  offlineSubmitting,
  processing,
  setActionMode,
  setActionReason,
  setDetail,
  setOfflineAptNum,
  setOfflineBuildingId,
  setOfflineCode,
  setOfflineFloorInput,
  setOfflineForm,
  setOfflineLookupMode,
  setOfflineOpen,
}) {
  return (
    <>
      {/* Modal: Review Detail */}
      <Modal
        open={Boolean(detail)}
        onClose={() => setDetail(null)}
        title={`Hồ sơ xác minh — ${detail?.apartmentCode || ''}`}
        maxWidth="max-w-3xl"
      >
        {detail && (
          <div className="space-y-5 text-sm">
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 rounded-xl border border-ocean-border/15 bg-ocean-surface/40 p-4">
              <div className="space-y-1">
                <div className="text-xs uppercase font-semibold text-ocean-text/60">
                  Thông tin người đăng ký
                </div>
                <div>
                  <strong>{detail.residentName}</strong>
                </div>
                <div className="text-xs text-ocean-text/75">
                  SĐT: {detail.residentPhone} · Email: {detail.residentEmail || '—'}
                </div>
                <div className="text-xs text-ocean-text/75">
                  CCCD khai báo:{' '}
                  {detail.idCardNumber || detail.residentIdCardNumber || 'Chưa cung cấp'}
                </div>
              </div>

              <div className="space-y-1">
                <div className="text-xs uppercase font-semibold text-ocean-text/60">
                  Thông tin căn hộ & quan hệ
                </div>
                <div>
                  Căn hộ <strong>{detail.apartmentCode}</strong> (
                  {detail.buildingName ? `${detail.buildingName} · ` : ''}
                  {detail.floorName})
                </div>
                <div className="text-xs text-ocean-text/75">
                  Loại: <strong>{RESIDENCY_REQUEST_TYPE_LABELS[detail.requestType]}</strong>
                  {detail.requestType === 'OWNERSHIP' &&
                    ` (${OWNERSHIP_TYPE_LABELS[detail.ownershipType] || 'Chủ sở hữu'} · ${detail.ownershipPercentage ?? 100}%)`}
                </div>
                <div className="text-xs text-ocean-text/75">
                  Kênh đăng ký:{' '}
                  <strong>{REGISTRATION_CHANNEL_LABELS[detail.channel] || 'Trực tuyến'}</strong>
                  {detail.createdByName ? ` · Người lập: ${detail.createdByName}` : ''}
                </div>
                <div className="text-xs text-ocean-text/75">
                  Từ ngày: {formatDate(detail.startDate)}
                  {detail.endDate ? ` · Đến: ${formatDate(detail.endDate)}` : ''}
                </div>
                {detail.sponsorName && (
                  <div className="text-xs text-ocean-text/75">
                    Chủ hộ bảo lãnh: <strong>{detail.sponsorName}</strong>
                  </div>
                )}
                {detail.requestType === 'OWNERSHIP' && (
                  <div className="text-xs text-ocean-text/75">
                    Sinh sống tại căn hộ:{' '}
                    <strong>{detail.alsoResiding ? 'Có' : 'Không (chỉ đứng tên sở hữu)'}</strong>
                  </div>
                )}
                {detail.landlordName && (
                  <div className="text-xs text-ocean-text/75">
                    Bên cho thuê: {detail.landlordName}{' '}
                    {detail.landlordPhone ? `(${detail.landlordPhone})` : ''}
                  </div>
                )}
                {detail.ownershipCertificateNo && (
                  <div className="text-xs text-ocean-text/75">
                    Số GCN / HĐMB: {detail.ownershipCertificateNo}
                  </div>
                )}
              </div>
            </div>

            {detail.note && (
              <div className="rounded-lg border border-ocean-border/15 px-3.5 py-2.5 text-xs text-ocean-text/80">
                <strong>Ghi chú cư dân:</strong> {detail.note}
              </div>
            )}

            {detail.rejectionReason && (
              <div className="rounded-lg border border-semantic-danger/30 bg-red-50 px-3.5 py-2.5 text-xs text-semantic-danger">
                <strong>Lý do từ chối trước đó:</strong> {detail.rejectionReason}
              </div>
            )}

            <div>
              <h4 className="font-semibold text-ocean-text mb-2">
                Tài liệu xác minh ({detail.documents?.length || 0})
              </h4>
              {detail.documents?.length > 0 ? (
                <div className="space-y-2">
                  {detail.documents.map((doc) => (
                    <div
                      key={doc.id}
                      className="flex items-center justify-between gap-3 rounded-lg border border-ocean-border/15 px-3 py-2"
                    >
                      <div className="min-w-0">
                        <div className="font-medium truncate">{doc.fileName}</div>
                        <div className="text-xs text-ocean-text/60">
                          {DOCUMENT_TYPE_LABELS[doc.documentType] || doc.documentType} ·{' '}
                          {Math.max(1, Math.round((doc.fileSize || 0) / 1024))} KB · Tải lên{' '}
                          {formatDateTime(doc.uploadedAt)}
                        </div>
                      </div>
                      <Button
                        size="sm"
                        variant="secondary"
                        onClick={() => handleDownloadProtectedDocument(doc)}
                      >
                        <Download className="h-3.5 w-3.5" /> Xem / Tải
                      </Button>
                    </div>
                  ))}
                </div>
              ) : (
                <p className="text-xs text-ocean-text/60">Chưa có tài liệu đính kèm nào.</p>
              )}
            </div>

            {detail.logs?.length > 0 && (
              <div>
                <h4 className="font-semibold text-ocean-text mb-2">Lịch sử xử lý</h4>
                <div className="space-y-1.5 max-h-40 overflow-y-auto">
                  {detail.logs.map((l) => (
                    <div
                      key={l.id}
                      className="text-xs border-l-2 border-ocean-primary/40 pl-2.5 py-0.5"
                    >
                      <span className="font-medium">{l.details}</span>
                      <span className="text-ocean-text/55">
                        {' '}
                        · {l.actorName} ({formatDateTime(l.createdAt)})
                      </span>
                    </div>
                  ))}
                </div>
              </div>
            )}

            {detail.status === 'PENDING' && !actionMode && (
              <div className="flex flex-wrap justify-end gap-2 pt-4 border-t border-ocean-border/10">
                <Button
                  variant="secondary"
                  disabled={processing}
                  onClick={() => {
                    setActionMode('MORE_INFO');
                    setActionReason('');
                  }}
                >
                  <FileWarning className="h-4 w-4" /> Yêu cầu bổ sung
                </Button>
                <Button
                  variant="danger"
                  disabled={processing}
                  onClick={() => {
                    setActionMode('REJECT');
                    setActionReason('');
                  }}
                >
                  <XCircle className="h-4 w-4" /> Từ chối
                </Button>
                <Button
                  variant="success"
                  loading={processing}
                  onClick={() => handleApprove(detail)}
                >
                  <CheckCircle2 className="h-4 w-4" /> Phê duyệt hồ sơ
                </Button>
              </div>
            )}

            {detail.status === 'NEED_MORE_INFO' && !actionMode && (
              <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
                <Button
                  variant="danger"
                  disabled={processing}
                  onClick={() => {
                    setActionMode('REJECT');
                    setActionReason('');
                  }}
                >
                  <XCircle className="h-4 w-4" /> Từ chối hồ sơ
                </Button>
              </div>
            )}

            {(detail.status === 'PENDING' || detail.status === 'NEED_MORE_INFO') && actionMode && (
              <form
                onSubmit={handleReasonSubmit}
                className="space-y-3 pt-4 border-t border-ocean-border/10"
              >
                <Textarea
                  label={
                    actionMode === 'MORE_INFO'
                      ? 'Thông tin/tài liệu yêu cầu cư dân bổ sung (bắt buộc)'
                      : 'Lý do từ chối (bắt buộc)'
                  }
                  required
                  placeholder={
                    actionMode === 'MORE_INFO'
                      ? 'Ví dụ: Vui lòng tải lên thêm bản chụp trang có số căn hộ trên HĐMB hoặc CCCD rõ nét...'
                      : 'Nêu rõ giấy tờ không hợp lệ hoặc lý do từ chối...'
                  }
                  value={actionReason}
                  onChange={(e) => setActionReason(e.target.value)}
                />
                <div className="flex justify-end gap-2">
                  <Button variant="secondary" onClick={() => setActionMode(null)}>
                    Quay lại
                  </Button>
                  <Button
                    type="submit"
                    variant={actionMode === 'MORE_INFO' ? 'primary' : 'danger'}
                    loading={processing}
                  >
                    {actionMode === 'MORE_INFO' ? 'Gửi yêu cầu bổ sung' : 'Xác nhận từ chối'}
                  </Button>
                </div>
              </form>
            )}
          </div>
        )}
      </Modal>

      {/* Modal: Offline Direct Registration */}
      <Modal
        open={offlineOpen}
        onClose={() => setOfflineOpen(false)}
        title="Tiếp nhận đăng ký cư dân trực tiếp tại Ban quản lý (OFFLINE)"
        maxWidth="max-w-3xl"
      >
        <form onSubmit={handleOfflineSubmit} className="space-y-4">
          <div className="rounded-xl border border-ocean-border/20 bg-ocean-surface/40 p-4 space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span className="text-xs font-semibold uppercase text-ocean-text/70">
                1. Xác định căn hộ
              </span>
              <div className="flex gap-2">
                <Button
                  type="button"
                  size="sm"
                  variant={offlineLookupMode === 'CODE' ? 'primary' : 'secondary'}
                  onClick={() => setOfflineLookupMode('CODE')}
                >
                  Tìm theo mã căn hộ
                </Button>
                <Button
                  type="button"
                  size="sm"
                  variant={offlineLookupMode === 'LOCATION' ? 'primary' : 'secondary'}
                  onClick={() => setOfflineLookupMode('LOCATION')}
                >
                  Tìm theo Tòa / Tầng / Số căn
                </Button>
              </div>
            </div>

            {offlineLookupMode === 'CODE' ? (
              <div className="grid grid-cols-1 sm:grid-cols-3 gap-2 items-end">
                <Input
                  label="Mã căn hộ"
                  placeholder="VD: A1205"
                  value={offlineCode}
                  onChange={(e) => setOfflineCode(e.target.value.toUpperCase())}
                />
                <Input
                  label="Số tầng (tùy chọn)"
                  type="number"
                  placeholder="VD: 12"
                  value={offlineFloorInput}
                  onChange={(e) => setOfflineFloorInput(e.target.value)}
                />
                <Button
                  type="button"
                  loading={offlineAptLoading}
                  onClick={handleLookupOfflineApartment}
                >
                  <Search className="h-4 w-4" /> Tìm căn hộ
                </Button>
              </div>
            ) : (
              <div className="grid grid-cols-1 sm:grid-cols-4 gap-2 items-end">
                <Select
                  label="Tòa nhà"
                  value={offlineBuildingId}
                  onChange={(e) => setOfflineBuildingId(e.target.value)}
                >
                  <option value="">Chọn tòa</option>
                  {buildings.map((b) => (
                    <option key={b.id} value={b.id}>
                      {b.name} ({b.code})
                    </option>
                  ))}
                </Select>
                <Input
                  label="Tầng"
                  type="number"
                  placeholder="VD: 12"
                  value={offlineFloorInput}
                  onChange={(e) => setOfflineFloorInput(e.target.value)}
                />
                <Input
                  label="Số căn hộ"
                  placeholder="VD: 05"
                  value={offlineAptNum}
                  onChange={(e) => setOfflineAptNum(e.target.value)}
                />
                <Button
                  type="button"
                  loading={offlineAptLoading}
                  onClick={handleLookupOfflineApartment}
                >
                  <Search className="h-4 w-4" /> Tra cứu
                </Button>
              </div>
            )}

            {offlineAptInfo && (
              <div className="rounded-lg border border-semantic-success/30 bg-emerald-50/70 px-3 py-2 text-xs text-ocean-text">
                Căn hộ đã chọn: <strong>{offlineAptInfo.apartmentCode}</strong> —{' '}
                {offlineAptInfo.buildingName || 'Tòa nhà'} · {offlineAptInfo.floorName} · Số căn{' '}
                {offlineAptInfo.apartmentNumber} · {offlineAptInfo.area} m²
              </div>
            )}
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Họ và tên cư dân"
              required
              value={offlineForm.fullName}
              onChange={(e) => setOfflineForm((f) => ({ ...f, fullName: e.target.value }))}
            />
            <Input
              label="Số điện thoại"
              required
              placeholder="0901234567"
              value={offlineForm.phone}
              onChange={(e) => setOfflineForm((f) => ({ ...f, phone: e.target.value }))}
            />
            <Input
              label="Email (nếu có)"
              type="email"
              value={offlineForm.email}
              onChange={(e) => setOfflineForm((f) => ({ ...f, email: e.target.value }))}
            />
            <Input
              label="Số CCCD / CMND"
              value={offlineForm.idCardNumber}
              onChange={(e) => setOfflineForm((f) => ({ ...f, idCardNumber: e.target.value }))}
            />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <Select
              label="Loại quan hệ"
              value={offlineForm.requestType}
              onChange={(e) => setOfflineForm((f) => ({ ...f, requestType: e.target.value }))}
            >
              <option value="OWNERSHIP">Đăng ký quyền sở hữu</option>
              <option value="TENANCY">Đăng ký thuê căn hộ</option>
              <option value="FAMILY_MEMBER">Thành viên gia đình</option>
            </Select>
            <Input
              label="Ngày bắt đầu"
              type="date"
              required
              value={offlineForm.startDate}
              onChange={(e) => setOfflineForm((f) => ({ ...f, startDate: e.target.value }))}
            />
            {offlineForm.requestType === 'TENANCY' && (
              <Input
                label="Ngày kết thúc hợp đồng"
                type="date"
                required
                value={offlineForm.endDate}
                onChange={(e) => setOfflineForm((f) => ({ ...f, endDate: e.target.value }))}
              />
            )}
          </div>

          {offlineForm.requestType === 'OWNERSHIP' && (
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 items-end">
              <Select
                label="Hình thức sở hữu"
                value={offlineForm.ownershipType}
                onChange={(e) =>
                  setOfflineForm((f) => ({
                    ...f,
                    ownershipType: e.target.value,
                    ownershipPercentage: e.target.value === 'SOLE' ? '100' : '50',
                  }))
                }
              >
                <option value="SOLE">Chủ sở hữu duy nhất</option>
                <option value="CO_OWNER">Đồng sở hữu</option>
              </Select>
              <Input
                label="Tỷ lệ sở hữu (%)"
                type="number"
                step="0.01"
                disabled={offlineForm.ownershipType === 'SOLE'}
                value={offlineForm.ownershipPercentage}
                onChange={(e) =>
                  setOfflineForm((f) => ({ ...f, ownershipPercentage: e.target.value }))
                }
              />
              <Input
                label="Số GCN / Hợp đồng mua bán"
                value={offlineForm.ownershipCertificateNo}
                onChange={(e) =>
                  setOfflineForm((f) => ({ ...f, ownershipCertificateNo: e.target.value }))
                }
              />
              <label className="sm:col-span-3 flex items-center gap-2 text-xs text-ocean-text">
                <input
                  type="checkbox"
                  checked={offlineForm.alsoResiding}
                  onChange={(e) =>
                    setOfflineForm((f) => ({ ...f, alsoResiding: e.target.checked }))
                  }
                />
                Chủ sở hữu trực tiếp cư trú tại căn hộ này
              </label>
            </div>
          )}

          {offlineForm.requestType === 'TENANCY' && (
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <Input
                label="Tên bên cho thuê"
                value={offlineForm.landlordName}
                onChange={(e) => setOfflineForm((f) => ({ ...f, landlordName: e.target.value }))}
              />
              <Input
                label="SĐT bên cho thuê"
                value={offlineForm.landlordPhone}
                onChange={(e) => setOfflineForm((f) => ({ ...f, landlordPhone: e.target.value }))}
              />
            </div>
          )}

          {offlineForm.requestType === 'FAMILY_MEMBER' && (
            <Input
              label="Tên chủ sở hữu / chủ hộ bảo lãnh"
              value={offlineForm.sponsorName}
              onChange={(e) => setOfflineForm((f) => ({ ...f, sponsorName: e.target.value }))}
            />
          )}

          <Textarea
            label="Ghi chú tiếp nhận tại quầy"
            placeholder="Thông tin giấy tờ đã đối chiếu bản gốc tại văn phòng BQL..."
            value={offlineForm.note}
            onChange={(e) => setOfflineForm((f) => ({ ...f, note: e.target.value }))}
          />

          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button type="button" variant="secondary" onClick={() => setOfflineOpen(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={offlineSubmitting}>
              Lưu hồ sơ chờ xác minh
            </Button>
          </div>
        </form>
      </Modal>
    </>
  );
}
