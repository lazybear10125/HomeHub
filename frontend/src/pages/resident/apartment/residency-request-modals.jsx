import { AlertCircle, Download, FileUp, HelpCircle, Search } from 'lucide-react';
import {
  DOCUMENT_TYPE_LABELS,
  RESIDENCY_REQUEST_STATUS_META,
  RESIDENCY_REQUEST_TYPE_LABELS,
  formatDate,
  formatDateTime,
} from '../../../utils/formatters';
import { Badge, Button, Checkbox, Input, Select, Textarea } from '../../../components/ui';
import { Modal } from '../../../components/modal';

export function ResidencyRequestModals({
  CheckCircle2,
  REGISTRATION_CHANNEL_LABELS,
  REQUEST_TYPE_OPTIONS,
  buildings,
  detailRequest,
  editingRejectedReq,
  forgotApartmentNumber,
  forgotBuildingId,
  forgotCodeOpen,
  forgotFloorNumber,
  handleCreateInvitation,
  handleDownloadProtectedDocument,
  handleLookupApartment,
  handleLookupByLocation,
  handleSubmitRequest,
  handleUploadDocument,
  inviteApt,
  inviteForm,
  lookingUp,
  lookingUpLocation,
  lookupApt,
  lookupError,
  lookupStatusMeta,
  openUploadModal,
  reqForm,
  requestModalOpen,
  setDetailRequest,
  setForgotApartmentNumber,
  setForgotBuildingId,
  setForgotCodeOpen,
  setForgotFloorNumber,
  setInviteApt,
  setInviteForm,
  setLookupApt,
  setLookupError,
  setReqForm,
  setRequestModalOpen,
  setUploadDocType,
  setUploadFile,
  setUploadTargetReq,
  submittingInvite,
  submittingReq,
  uploadDocType,
  uploadTargetReq,
  uploadingDoc,
}) {
  return (
    <>
      {/* Modal: Create / Resubmit Request */}
      <Modal
        open={requestModalOpen}
        onClose={() => setRequestModalOpen(false)}
        title={
          editingRejectedReq
            ? `Bổ sung & gửi lại hồ sơ căn hộ ${editingRejectedReq.apartmentCode}`
            : 'Gửi yêu cầu liên kết căn hộ'
        }
        maxWidth="max-w-2xl"
      >
        <form onSubmit={handleSubmitRequest} className="space-y-4">
          {!editingRejectedReq && (
            <div className="space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <label className="block text-sm font-medium text-ocean-text">
                  Mã căn hộ & Số tầng (để xác thực đúng căn hộ)
                  <span className="text-semantic-danger ml-0.5">*</span>
                </label>
                <button
                  type="button"
                  onClick={() => setForgotCodeOpen((prev) => !prev)}
                  className="inline-flex items-center gap-1 text-xs font-medium text-ocean-primary hover:underline"
                >
                  <HelpCircle className="h-3.5 w-3.5" />
                  {forgotCodeOpen ? 'Đóng hướng dẫn tra cứu' : 'Bạn không nhớ mã căn hộ?'}
                </button>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-12 gap-2">
                <div className="sm:col-span-5">
                  <input
                    type="text"
                    value={reqForm.apartmentCode}
                    onChange={(e) => {
                      const nextCode = e.target.value.toUpperCase();
                      setReqForm((prev) => ({ ...prev, apartmentCode: nextCode }));
                      if (lookupApt && lookupApt.apartmentCode !== nextCode.trim()) {
                        setLookupApt(null);
                      }
                      if (lookupError) setLookupError('');
                    }}
                    placeholder="Mã căn hộ (VD: A1205)"
                    className="w-full rounded-lg border border-ocean-border/25 bg-white px-3 py-2 text-sm text-ocean-text placeholder:text-ocean-text/45 focus:border-ocean-primary focus:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary/25 uppercase"
                  />
                </div>
                <div className="sm:col-span-3">
                  <input
                    type="number"
                    min="1"
                    value={reqForm.floorNumber}
                    onChange={(e) => {
                      const nextFloor = e.target.value;
                      setReqForm((prev) => ({ ...prev, floorNumber: nextFloor }));
                      if (lookupApt && String(lookupApt.floorNumber) !== nextFloor) {
                        setLookupApt(null);
                      }
                      if (lookupError) setLookupError('');
                    }}
                    placeholder="Số tầng (VD: 12)"
                    className="w-full rounded-lg border border-ocean-border/25 bg-white px-3 py-2 text-sm text-ocean-text placeholder:text-ocean-text/45 focus:border-ocean-primary focus:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary/25"
                  />
                </div>
                <div className="sm:col-span-4">
                  <Button
                    type="button"
                    variant="secondary"
                    className="w-full"
                    loading={lookingUp}
                    onClick={() => handleLookupApartment()}
                  >
                    <Search className="h-4 w-4" /> Kiểm tra căn hộ
                  </Button>
                </div>
              </div>

              {forgotCodeOpen && (
                <div className="rounded-xl border border-ocean-primary/25 bg-ocean-surface/50 p-3.5 space-y-3 text-xs">
                  <div className="font-semibold text-ocean-text">
                    Hướng dẫn & Tra cứu nhanh khi không nhớ mã căn hộ
                  </div>
                  <p className="text-ocean-text/75 leading-relaxed">
                    Bạn có thể kiểm tra mã căn hộ trên Hợp đồng mua bán/thuê, Thông báo phí hàng
                    tháng, hoặc chọn chính xác Tòa nhà + Tầng + Số căn hộ bên dưới (nếu vẫn gặp khó
                    khăn, vui lòng liên hệ Văn phòng Ban quản lý để được hỗ trợ).
                  </p>
                  <div className="grid grid-cols-1 sm:grid-cols-4 gap-2 items-end">
                    <Select
                      label="Tòa nhà"
                      value={forgotBuildingId}
                      onChange={(e) => setForgotBuildingId(e.target.value)}
                    >
                      <option value="">Chọn tòa</option>
                      {buildings.map((b) => (
                        <option key={b.id} value={b.id}>
                          {b.name} ({b.code})
                        </option>
                      ))}
                    </Select>
                    <Input
                      label="Số tầng"
                      type="number"
                      min="1"
                      placeholder="VD: 12"
                      value={forgotFloorNumber}
                      onChange={(e) => setForgotFloorNumber(e.target.value)}
                    />
                    <Input
                      label="Số căn hộ"
                      placeholder="VD: 05"
                      value={forgotApartmentNumber}
                      onChange={(e) => setForgotApartmentNumber(e.target.value)}
                    />
                    <Button
                      type="button"
                      size="sm"
                      loading={lookingUpLocation}
                      onClick={handleLookupByLocation}
                    >
                      Tìm mã căn hộ
                    </Button>
                  </div>
                </div>
              )}

              {lookupApt && (
                <div className="rounded-lg border border-semantic-success/30 bg-green-50/70 p-3 text-xs text-ocean-text space-y-1.5">
                  <div className="flex items-center justify-between gap-2">
                    <span className="inline-flex items-center gap-1.5 font-semibold text-semantic-success">
                      <CheckCircle2 className="h-4 w-4" />
                      Đã xác nhận căn hộ {lookupApt.apartmentCode}
                    </span>
                    <Badge variant={lookupStatusMeta.variant}>{lookupStatusMeta.label}</Badge>
                  </div>
                  <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 text-ocean-text/80">
                    <div>
                      Tòa nhà: <strong>{lookupApt.buildingName || '—'}</strong>
                    </div>
                    <div>
                      Tầng: <strong>{lookupApt.floorName}</strong>
                    </div>
                    <div>
                      Số căn: <strong>{lookupApt.apartmentNumber || '—'}</strong>
                    </div>
                    <div>
                      Diện tích: <strong>{lookupApt.area} m²</strong>
                    </div>
                  </div>
                </div>
              )}

              {lookupError && (
                <div
                  role="alert"
                  className="flex items-start gap-2 rounded-lg border border-semantic-danger/30 bg-red-50 px-3 py-2 text-xs text-semantic-danger"
                >
                  <AlertCircle className="h-4 w-4 mt-0.5 shrink-0" />
                  <span>{lookupError}</span>
                </div>
              )}
            </div>
          )}

          {!editingRejectedReq && (
            <div className="space-y-2">
              <span className="block text-sm font-medium text-ocean-text">
                Chọn loại quan hệ với căn hộ
              </span>
              <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
                {REQUEST_TYPE_OPTIONS.map((opt) => {
                  const Icon = opt.icon;
                  const active = reqForm.requestType === opt.value;
                  return (
                    <button
                      key={opt.value}
                      type="button"
                      onClick={() =>
                        setReqForm((prev) => ({
                          ...prev,
                          requestType: opt.value,
                          documentType: opt.defaultDocType,
                        }))
                      }
                      className={`text-left rounded-xl border p-3 transition-colors ${
                        active
                          ? 'border-ocean-primary bg-ocean-surface text-ocean-primary-strong'
                          : 'border-ocean-border/20 bg-white hover:bg-ocean-surface/50'
                      }`}
                    >
                      <Icon className="h-4 w-4 text-ocean-primary mb-1.5" />
                      <div className="text-xs font-semibold">{opt.label}</div>
                      <div className="text-[11px] text-ocean-text/65 mt-0.5 leading-snug">
                        {opt.desc}
                      </div>
                    </button>
                  );
                })}
              </div>
            </div>
          )}

          {reqForm.requestType === 'OWNERSHIP' && (
            <div className="space-y-3 rounded-lg border border-ocean-border/15 bg-ocean-surface/30 p-3.5">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <Select
                  label="Hình thức sở hữu"
                  value={reqForm.ownershipType}
                  onChange={(e) =>
                    setReqForm((prev) => ({
                      ...prev,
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
                  min="0.01"
                  max="100"
                  disabled={reqForm.ownershipType === 'SOLE'}
                  value={reqForm.ownershipPercentage}
                  onChange={(e) =>
                    setReqForm((prev) => ({
                      ...prev,
                      ownershipPercentage: e.target.value,
                    }))
                  }
                />
              </div>
              <Input
                label="Số Giấy chứng nhận / Sổ hồng (nếu có)"
                placeholder="VD: CS 123456"
                value={reqForm.ownershipCertificateNo}
                onChange={(e) =>
                  setReqForm((prev) => ({
                    ...prev,
                    ownershipCertificateNo: e.target.value,
                  }))
                }
              />
              <Checkbox
                label="Tôi cũng trực tiếp sinh sống tại căn hộ này"
                checked={reqForm.alsoResiding}
                onChange={(e) =>
                  setReqForm((prev) => ({
                    ...prev,
                    alsoResiding: e.target.checked,
                  }))
                }
              />
            </div>
          )}

          {reqForm.requestType === 'FAMILY_MEMBER' && (
            <div className="rounded-lg border border-ocean-border/15 bg-ocean-surface/30 p-3.5">
              <Input
                label="Tên chủ sở hữu / chủ hộ bảo lãnh (nếu có)"
                placeholder="VD: Nguyễn Văn An"
                value={reqForm.sponsorName}
                onChange={(e) => setReqForm((prev) => ({ ...prev, sponsorName: e.target.value }))}
              />
            </div>
          )}

          {reqForm.requestType === 'TENANCY' && (
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 rounded-lg border border-ocean-border/15 bg-ocean-surface/30 p-3.5">
              <Input
                label="Tên bên cho thuê (tùy chọn)"
                placeholder="Nguyễn Văn Chủ Nhà"
                value={reqForm.landlordName}
                onChange={(e) => setReqForm((prev) => ({ ...prev, landlordName: e.target.value }))}
              />
              <Input
                label="SĐT bên cho thuê (tùy chọn)"
                placeholder="0901234567"
                value={reqForm.landlordPhone}
                onChange={(e) => setReqForm((prev) => ({ ...prev, landlordPhone: e.target.value }))}
              />
            </div>
          )}

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label={
                reqForm.requestType === 'OWNERSHIP'
                  ? 'Ngày bắt đầu sở hữu'
                  : reqForm.requestType === 'TENANCY'
                    ? 'Ngày bắt đầu thuê'
                    : 'Ngày bắt đầu cư trú'
              }
              type="date"
              required
              value={reqForm.startDate}
              onChange={(e) => setReqForm((prev) => ({ ...prev, startDate: e.target.value }))}
            />

            {reqForm.requestType === 'TENANCY' ? (
              <Input
                label="Ngày kết thúc thuê"
                type="date"
                required
                value={reqForm.endDate}
                onChange={(e) => setReqForm((prev) => ({ ...prev, endDate: e.target.value }))}
              />
            ) : (
              <Input
                label="Số CCCD/CMND (tùy chọn để đối chiếu)"
                placeholder="001090001122"
                value={reqForm.idCardNumber}
                onChange={(e) => setReqForm((prev) => ({ ...prev, idCardNumber: e.target.value }))}
              />
            )}
          </div>

          {reqForm.requestType === 'TENANCY' && (
            <Input
              label="Số CCCD/CMND người thuê (tùy chọn)"
              placeholder="001090001122"
              value={reqForm.idCardNumber}
              onChange={(e) => setReqForm((prev) => ({ ...prev, idCardNumber: e.target.value }))}
            />
          )}

          <Textarea
            label="Thông tin bổ sung cho Ban quản lý"
            placeholder={
              reqForm.requestType === 'FAMILY_MEMBER'
                ? 'Ghi rõ họ tên chủ hộ và quan hệ gia đình (VD: Con của chủ hộ Nguyễn Văn A)...'
                : 'Thông tin xác minh thêm (nếu có)...'
            }
            value={reqForm.note}
            onChange={(e) => setReqForm((prev) => ({ ...prev, note: e.target.value }))}
          />

          <div className="rounded-lg border border-dashed border-ocean-border/30 p-3.5 space-y-3">
            <div className="text-xs font-semibold text-ocean-text">
              Giấy tờ minh chứng đính kèm (nếu có — PDF/JPG/PNG/WEBP, tối đa 5MB)
            </div>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <Select
                label="Loại tài liệu"
                value={reqForm.documentType}
                onChange={(e) => setReqForm((prev) => ({ ...prev, documentType: e.target.value }))}
              >
                {Object.entries(DOCUMENT_TYPE_LABELS).map(([k, v]) => (
                  <option key={k} value={k}>
                    {v}
                  </option>
                ))}
              </Select>
              <div className="space-y-2">
                <label className="block text-sm font-medium text-ocean-text">
                  Chọn tệp tài liệu
                </label>
                <input
                  type="file"
                  accept=".pdf,image/jpeg,image/png,image/webp"
                  onChange={(e) =>
                    setReqForm((prev) => ({
                      ...prev,
                      file: e.target.files?.[0] || null,
                    }))
                  }
                  className="block w-full text-xs text-ocean-text file:mr-3 file:rounded-lg file:border file:border-ocean-border/20 file:bg-ocean-surface file:px-3 file:py-1.5 file:text-xs file:font-medium file:text-ocean-primary-strong hover:file:bg-ocean-surface-muted"
                />
              </div>
            </div>
          </div>

          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setRequestModalOpen(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={submittingReq}>
              {editingRejectedReq ? 'Gửi lại hồ sơ' : 'Gửi yêu cầu xác minh'}
            </Button>
          </div>
        </form>
      </Modal>

      {/* Modal: Request Detail */}
      <Modal
        open={Boolean(detailRequest)}
        onClose={() => setDetailRequest(null)}
        title={`Chi tiết hồ sơ căn hộ ${detailRequest?.apartmentCode || ''}`}
        maxWidth="max-w-2xl"
      >
        {detailRequest && (
          <div className="space-y-4 text-sm">
            <div className="grid grid-cols-2 gap-3 rounded-lg bg-ocean-surface/40 p-3.5 border border-ocean-border/15">
              <div>
                <span className="text-ocean-text/65">Mã căn hộ:</span>{' '}
                <strong>{detailRequest.apartmentCode}</strong> ({detailRequest.floorName})
              </div>
              <div>
                <span className="text-ocean-text/65">Trạng thái:</span>{' '}
                <Badge
                  variant={
                    RESIDENCY_REQUEST_STATUS_META[detailRequest.status]?.variant || 'neutral'
                  }
                >
                  {RESIDENCY_REQUEST_STATUS_META[detailRequest.status]?.label ||
                    detailRequest.status}
                </Badge>
              </div>
              <div>
                <span className="text-ocean-text/65">Loại quan hệ:</span>{' '}
                <strong>
                  {RESIDENCY_REQUEST_TYPE_LABELS[detailRequest.requestType]} (
                  {detailRequest.relationshipType})
                </strong>
              </div>
              <div>
                <span className="text-ocean-text/65">Kênh đăng ký:</span>{' '}
                <strong>
                  {REGISTRATION_CHANNEL_LABELS[detailRequest.channel] || 'Trực tuyến'}
                </strong>
              </div>
              <div>
                <span className="text-ocean-text/65">Từ ngày:</span>{' '}
                <strong>{formatDate(detailRequest.startDate)}</strong>
                {detailRequest.endDate ? ` → ${formatDate(detailRequest.endDate)}` : ''}
              </div>
              {detailRequest.requestType === 'OWNERSHIP' && (
                <div>
                  <span className="text-ocean-text/65">Tỷ lệ sở hữu:</span>{' '}
                  <strong>{detailRequest.ownershipPercentage ?? 100}%</strong>
                </div>
              )}
              {detailRequest.sponsorName && (
                <div>
                  <span className="text-ocean-text/65">Chủ hộ bảo lãnh:</span>{' '}
                  <strong>{detailRequest.sponsorName}</strong>
                </div>
              )}
              {detailRequest.landlordName && (
                <div>
                  <span className="text-ocean-text/65">Bên cho thuê:</span>{' '}
                  <strong>{detailRequest.landlordName}</strong>
                </div>
              )}
            </div>

            {detailRequest.rejectionReason && (
              <div
                className={`rounded-lg border p-3 text-xs ${
                  detailRequest.status === 'NEED_MORE_INFO'
                    ? 'border-amber-300 bg-amber-50 text-amber-800'
                    : 'border-semantic-danger/30 bg-red-50 text-semantic-danger'
                }`}
              >
                <strong>
                  {detailRequest.status === 'NEED_MORE_INFO'
                    ? 'Yêu cầu bổ sung từ Ban quản lý:'
                    : 'Lý do từ chối:'}
                </strong>{' '}
                {detailRequest.rejectionReason}
              </div>
            )}

            <div>
              <div className="flex items-center justify-between mb-2">
                <h4 className="font-semibold text-ocean-text">Tài liệu xác minh</h4>
                {(detailRequest.status === 'PENDING' ||
                  detailRequest.status === 'REJECTED' ||
                  detailRequest.status === 'NEED_MORE_INFO') && (
                  <Button
                    size="sm"
                    variant="secondary"
                    onClick={() => openUploadModal(detailRequest)}
                  >
                    <FileUp className="h-3.5 w-3.5" /> Tải thêm
                  </Button>
                )}
              </div>
              {detailRequest.documents?.length > 0 ? (
                <div className="space-y-2">
                  {detailRequest.documents.map((doc) => (
                    <div
                      key={doc.id}
                      className="flex items-center justify-between gap-3 rounded-lg border border-ocean-border/15 px-3 py-2"
                    >
                      <div className="min-w-0">
                        <div className="font-medium truncate">{doc.fileName}</div>
                        <div className="text-xs text-ocean-text/60">
                          {DOCUMENT_TYPE_LABELS[doc.documentType] || doc.documentType} ·{' '}
                          {Math.max(1, Math.round((doc.fileSize || 0) / 1024))} KB
                        </div>
                      </div>
                      <Button
                        size="sm"
                        variant="secondary"
                        onClick={() => handleDownloadProtectedDocument(doc)}
                      >
                        <Download className="h-3.5 w-3.5" /> Tải về
                      </Button>
                    </div>
                  ))}
                </div>
              ) : (
                <p className="text-xs text-ocean-text/60">Chưa có tài liệu nào được tải lên.</p>
              )}
            </div>

            {detailRequest.logs?.length > 0 && (
              <div>
                <h4 className="font-semibold text-ocean-text mb-2">Lịch sử xử lý</h4>
                <div className="space-y-1.5 max-h-40 overflow-y-auto">
                  {detailRequest.logs.map((l) => (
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
          </div>
        )}
      </Modal>

      {/* Modal: Upload Additional Document */}
      <Modal
        open={Boolean(uploadTargetReq)}
        onClose={() => setUploadTargetReq(null)}
        title={`Tải tài liệu cho hồ sơ ${uploadTargetReq?.apartmentCode || ''}`}
      >
        <form onSubmit={handleUploadDocument} className="space-y-4">
          <Select
            label="Loại tài liệu"
            value={uploadDocType}
            onChange={(e) => setUploadDocType(e.target.value)}
          >
            {Object.entries(DOCUMENT_TYPE_LABELS).map(([k, v]) => (
              <option key={k} value={k}>
                {v}
              </option>
            ))}
          </Select>

          <div className="space-y-2">
            <label className="block text-sm font-medium text-ocean-text">
              Chọn tệp (PDF, JPG, PNG, WEBP — tối đa 5MB)
            </label>
            <input
              type="file"
              accept=".pdf,image/jpeg,image/png,image/webp"
              onChange={(e) => setUploadFile(e.target.files?.[0] || null)}
              className="block w-full text-xs text-ocean-text file:mr-3 file:rounded-lg file:border file:border-ocean-border/20 file:bg-ocean-surface file:px-3 file:py-1.5 file:text-xs file:font-medium file:text-ocean-primary-strong"
            />
          </div>

          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setUploadTargetReq(null)}>
              Đóng
            </Button>
            <Button type="submit" loading={uploadingDoc}>
              Tải lên
            </Button>
          </div>
        </form>
      </Modal>

      {/* Modal: Invite Family Member */}
      <Modal
        open={Boolean(inviteApt)}
        onClose={() => setInviteApt(null)}
        title={`Mời thành viên tham gia căn hộ ${inviteApt?.apartmentCode || ''}`}
      >
        <form onSubmit={handleCreateInvitation} className="space-y-4">
          <Input
            label="Họ tên thành viên"
            required
            placeholder="Nguyễn Thị B"
            value={inviteForm.inviteeName}
            onChange={(e) => setInviteForm((p) => ({ ...p, inviteeName: e.target.value }))}
          />
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Số điện thoại"
              required
              placeholder="0901234567"
              value={inviteForm.inviteePhone}
              onChange={(e) => setInviteForm((p) => ({ ...p, inviteePhone: e.target.value }))}
            />
            <Input
              label="Email (nếu có)"
              type="email"
              placeholder="member@example.com"
              value={inviteForm.inviteeEmail}
              onChange={(e) => setInviteForm((p) => ({ ...p, inviteeEmail: e.target.value }))}
            />
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Select
              label="Vai trò cư trú"
              value={inviteForm.relationshipType}
              onChange={(e) => setInviteForm((p) => ({ ...p, relationshipType: e.target.value }))}
            >
              <option value="MEMBER">Thành viên gia đình</option>
              <option value="TENANT">Người thuê</option>
            </Select>
            <Input
              label="Ngày bắt đầu cư trú"
              type="date"
              required
              value={inviteForm.startDate}
              onChange={(e) => setInviteForm((p) => ({ ...p, startDate: e.target.value }))}
            />
          </div>
          <Textarea
            label="Ghi chú"
            placeholder="VD: Vợ/chồng/con/ông bà cư trú tại căn hộ..."
            value={inviteForm.note}
            onChange={(e) => setInviteForm((p) => ({ ...p, note: e.target.value }))}
          />
          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setInviteApt(null)}>
              Hủy
            </Button>
            <Button type="submit" loading={submittingInvite}>
              Gửi lời mời
            </Button>
          </div>
        </form>
      </Modal>
    </>
  );
}
