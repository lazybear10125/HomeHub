import { Download, Upload } from 'lucide-react';
import { formatCurrency, formatDate, formatDateTime } from '../../../utils/formatters';
import { Badge, Button, Checkbox, Input, Select, Textarea } from '../../../components/ui';
import { Modal } from '../../../components/modal';

export function ContractModals({
  AlertTriangle,
  CONTRACT_STATUS_META,
  CONTRACT_TYPE_LABELS,
  CalendarPlus,
  CheckCircle2,
  DataTable,
  Eye,
  FileCheck2,
  FileWarning,
  SIGNER_ROLE_LABELS,
  XCircle,
  apartments,
  canManage,
  detail,
  editingContract,
  extendModal,
  extractApiError,
  fileAdapter,
  form,
  formOpen,
  handleDownloadFile,
  handleResidentSelect,
  handleSaveContract,
  handleUploadInDetail,
  handleVerify,
  previewBlob,
  previewLoading,
  previewMime,
  previewUrl,
  reasonModal,
  renderWarningBadge,
  residents,
  setDetail,
  setExtendModal,
  setForm,
  setFormOpen,
  setPendingFile,
  setReasonModal,
  submitExtend,
  submitReasonAction,
  submitting,
  toast,
}) {
  return (
    <>
      <Modal
        open={formOpen}
        onClose={() => setFormOpen(false)}
        title={
          editingContract
            ? `Cập nhật hợp đồng ${editingContract.contractCode}`
            : 'Tạo hợp đồng căn hộ mới'
        }
        maxWidth="max-w-3xl"
      >
        <form onSubmit={handleSaveContract} className="space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <Input
              label="Mã hợp đồng"
              required
              value={form.contractCode}
              onChange={(e) => setForm({ ...form, contractCode: e.target.value.toUpperCase() })}
            />
            <Select
              label="Loại hợp đồng"
              value={form.contractType}
              onChange={(e) =>
                setForm({
                  ...form,
                  contractType: e.target.value,
                  signerRole:
                    e.target.value === 'SALE'
                      ? 'BUYER'
                      : e.target.value === 'RENT'
                        ? 'TENANT'
                        : 'OTHER',
                })
              }
            >
              {Object.entries(CONTRACT_TYPE_LABELS).map(([k, v]) => (
                <option key={k} value={k}>
                  {v}
                </option>
              ))}
            </Select>
            <Select
              label="Căn hộ liên quan"
              required
              value={form.apartmentId}
              onChange={(e) => setForm({ ...form, apartmentId: e.target.value })}
            >
              <option value="">-- Chọn căn hộ --</option>
              {apartments.map((a) => (
                <option key={a.id} value={a.id}>
                  {a.apartmentCode} ({a.buildingName})
                </option>
              ))}
            </Select>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Select
              label="Chọn cư dân có sẵn (tùy chọn)"
              value={form.signerResidentId}
              onChange={(e) => handleResidentSelect(e.target.value)}
            >
              <option value="">-- Nhập mới hoặc tự liên kết --</option>
              {residents.map((r) => (
                <option key={r.id} value={r.id}>
                  {r.fullName} ({r.phone})
                </option>
              ))}
            </Select>
            <Select
              label="Vai trò người ký"
              value={form.signerRole}
              onChange={(e) => setForm({ ...form, signerRole: e.target.value })}
            >
              {Object.entries(SIGNER_ROLE_LABELS).map(([k, v]) => (
                <option key={k} value={k}>
                  {v}
                </option>
              ))}
            </Select>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <Input
              label="Họ tên người ký"
              required
              value={form.signerName}
              onChange={(e) => setForm({ ...form, signerName: e.target.value })}
            />
            <Input
              label="Số điện thoại"
              value={form.signerPhone}
              onChange={(e) => setForm({ ...form, signerPhone: e.target.value })}
            />
            <Input
              label="Email"
              type="email"
              value={form.signerEmail}
              onChange={(e) => setForm({ ...form, signerEmail: e.target.value })}
            />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-4 gap-3">
            <Input
              label="Ngày ký"
              type="date"
              value={form.signedDate}
              onChange={(e) => setForm({ ...form, signedDate: e.target.value })}
            />
            <Input
              label="Ngày bắt đầu"
              type="date"
              required
              value={form.startDate}
              onChange={(e) => setForm({ ...form, startDate: e.target.value })}
            />
            <Input
              label={form.contractType === 'RENT' ? 'Ngày kết thúc (bắt buộc)' : 'Ngày kết thúc'}
              type="date"
              required={form.contractType === 'RENT'}
              value={form.endDate}
              onChange={(e) => setForm({ ...form, endDate: e.target.value })}
            />
            <Input
              label="Giá trị hợp đồng (VNĐ)"
              type="number"
              min="0"
              value={form.contractValue}
              onChange={(e) => setForm({ ...form, contractValue: e.target.value })}
            />
          </div>

          {form.contractType === 'SALE' && (
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 items-center bg-ocean-surface/70 rounded-lg p-3">
              <Input
                label="Tỷ lệ sở hữu (%)"
                type="number"
                min="0.01"
                max="100"
                step="0.01"
                value={form.ownershipPercentage}
                onChange={(e) => setForm({ ...form, ownershipPercentage: e.target.value })}
              />
              <Checkbox
                label="Chủ sở hữu trực tiếp cư trú tại căn hộ"
                checked={form.alsoResiding}
                onChange={(e) => setForm({ ...form, alsoResiding: e.target.checked })}
              />
            </div>
          )}

          <div>
            <label className="block text-sm font-medium text-ocean-text mb-1">
              File scan hợp đồng bảo mật (PDF, JPG, JPEG, PNG)
            </label>
            <input
              type="file"
              accept="application/pdf,image/jpeg,image/png"
              onChange={(e) => setPendingFile(e.target.files?.[0] || null)}
              className="text-sm"
            />
          </div>

          <Textarea
            label="Ghi chú"
            rows={2}
            value={form.note}
            onChange={(e) => setForm({ ...form, note: e.target.value })}
          />

          <Checkbox
            label="Gửi trạng thái Chờ xác minh (PENDING)"
            checked={form.submitForVerification}
            onChange={(e) => setForm({ ...form, submitForVerification: e.target.checked })}
          />

          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setFormOpen(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={submitting}>
              Lưu hợp đồng
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(detail)}
        onClose={() => setDetail(null)}
        title={detail ? `Chi tiết hợp đồng ${detail.contractCode}` : 'Chi tiết hợp đồng'}
        maxWidth="max-w-4xl"
      >
        {detail && (
          <div className="space-y-5 text-sm">
            <div className="flex flex-wrap items-center justify-between gap-2 bg-ocean-surface p-3 rounded-lg">
              <div className="flex flex-wrap items-center gap-2">
                <Badge variant="info">{detail.apartmentCode}</Badge>
                <Badge variant={CONTRACT_STATUS_META[detail.status]?.variant || 'neutral'}>
                  {CONTRACT_STATUS_META[detail.status]?.label || detail.status}
                </Badge>
                {renderWarningBadge(detail)}
              </div>
              <div className="flex flex-wrap gap-2">
                {detail.hasDocument && (
                  <Button size="sm" variant="secondary" onClick={() => handleDownloadFile(detail)}>
                    <Download className="h-3.5 w-3.5" /> Tải file hợp đồng
                  </Button>
                )}
                {canManage &&
                  ['DRAFT', 'PENDING', 'NEED_MORE_INFO', 'REJECTED'].includes(detail.status) && (
                    <>
                      <label className="inline-flex items-center gap-1.5 px-2.5 py-1.5 text-xs rounded border border-ocean-border/25 bg-white hover:bg-ocean-surface cursor-pointer font-medium">
                        <Upload className="h-3.5 w-3.5" /> Tải file scan
                        <input
                          type="file"
                          className="hidden"
                          accept="application/pdf,image/jpeg,image/png"
                          onChange={(e) => handleUploadInDetail(e.target.files?.[0])}
                        />
                      </label>
                      <Button size="sm" variant="success" onClick={() => handleVerify(detail)}>
                        <CheckCircle2 className="h-3.5 w-3.5" /> Xác minh
                      </Button>
                      <Button
                        size="sm"
                        variant="secondary"
                        onClick={() =>
                          setReasonModal({
                            open: true,
                            mode: 'MORE_INFO',
                            contractId: detail.id,
                            reason: '',
                          })
                        }
                      >
                        <FileWarning className="h-3.5 w-3.5" /> Yêu cầu bổ sung
                      </Button>
                      <Button
                        size="sm"
                        variant="danger"
                        onClick={() =>
                          setReasonModal({
                            open: true,
                            mode: 'REJECT',
                            contractId: detail.id,
                            reason: '',
                          })
                        }
                      >
                        <XCircle className="h-3.5 w-3.5" /> Từ chối
                      </Button>
                    </>
                  )}
                {canManage && ['ACTIVE', 'EXPIRED'].includes(detail.status) && (
                  <>
                    <Button
                      size="sm"
                      variant="secondary"
                      onClick={() =>
                        setExtendModal({
                          open: true,
                          contractId: detail.id,
                          newEndDate: detail.endDate || new Date().toISOString().slice(0, 10),
                          note: '',
                        })
                      }
                    >
                      <CalendarPlus className="h-3.5 w-3.5" /> Gia hạn
                    </Button>
                    <Button
                      size="sm"
                      variant="danger"
                      onClick={() =>
                        setReasonModal({
                          open: true,
                          mode: 'TERMINATE',
                          contractId: detail.id,
                          reason: '',
                        })
                      }
                    >
                      <AlertTriangle className="h-3.5 w-3.5" /> Chấm dứt
                    </Button>
                  </>
                )}
              </div>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
              <div>
                Loại hợp đồng: <strong>{CONTRACT_TYPE_LABELS[detail.contractType]}</strong>
              </div>
              <div>
                Người ký: <strong>{detail.signerName}</strong>
              </div>
              <div>
                Vai trò: <strong>{SIGNER_ROLE_LABELS[detail.signerRole]}</strong>
              </div>
              <div>
                Ngày ký: <strong>{detail.signedDate ? formatDate(detail.signedDate) : '—'}</strong>
              </div>
              <div>
                Ngày bắt đầu: <strong>{formatDate(detail.startDate)}</strong>
              </div>
              <div>
                Ngày kết thúc:{' '}
                <strong>{detail.endDate ? formatDate(detail.endDate) : 'Không thời hạn'}</strong>
              </div>
              <div>
                Giá trị:{' '}
                <strong>
                  {detail.contractValue != null ? formatCurrency(detail.contractValue) : '—'}
                </strong>
              </div>
              <div>
                Người tạo: <strong>{detail.createdByName || '—'}</strong>
              </div>
              <div>
                Người xác minh: <strong>{detail.verifiedByName || 'Chưa xác minh'}</strong>
              </div>
            </div>

            {detail.rejectionReason && (
              <div className="rounded-lg border border-red-200 bg-red-50 p-3 text-red-800">
                <strong>Lý do từ chối / bổ sung:</strong> {detail.rejectionReason}
              </div>
            )}
            {detail.terminationReason && (
              <div className="rounded-lg border border-amber-200 bg-amber-50 p-3 text-amber-800">
                <strong>Lý do chấm dứt:</strong> {detail.terminationReason}
              </div>
            )}

            <div className="space-y-2">
              <div className="font-semibold text-ocean-text flex items-center gap-2">
                <FileCheck2 className="h-4 w-4 text-ocean-primary" /> Xem trước tài liệu hợp đồng
                (bảo mật)
              </div>
              {!detail.hasDocument ? (
                <div className="rounded-lg border border-dashed border-ocean-border/25 p-4 text-xs text-ocean-text/60">
                  Chưa có file hợp đồng nào được tải lên.
                </div>
              ) : previewLoading ? (
                <div className="text-xs text-ocean-text/60">Đang tải bản xem trước bảo mật...</div>
              ) : previewUrl ? (
                previewMime.includes('pdf') ? (
                  fileAdapter.isNativeFileHandler() ? (
                    <div className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-ocean-border/20 bg-ocean-surface/60 p-3.5 text-xs">
                      <div className="min-w-0">
                        <div className="font-semibold text-ocean-text truncate">
                          {detail.documentFileName || `${detail.contractCode}.pdf`}
                        </div>
                        <div className="text-ocean-text/65 mt-0.5">
                          Tài liệu PDF bảo mật — mở bằng trình xem PDF trên thiết bị
                        </div>
                      </div>
                      <Button
                        size="sm"
                        onClick={async () => {
                          try {
                            await fileAdapter.openBlobFile({
                              blob: previewBlob,
                              fileName: detail.documentFileName || `${detail.contractCode}.pdf`,
                              contentType: 'application/pdf',
                            });
                          } catch (err) {
                            toast.error(extractApiError(err, 'Không thể mở file PDF'));
                          }
                        }}
                      >
                        <Eye className="h-3.5 w-3.5" /> Mở xem PDF
                      </Button>
                    </div>
                  ) : (
                    <iframe
                      src={previewUrl}
                      title={`Xem trước ${detail.contractCode}`}
                      className="w-full h-80 rounded-lg border border-ocean-border/20"
                    />
                  )
                ) : (
                  <img
                    src={previewUrl}
                    alt={detail.documentFileName}
                    className="max-h-80 rounded-lg border border-ocean-border/20 object-contain"
                  />
                )
              ) : (
                <div className="text-xs text-ocean-text/60">
                  Không thể hiển thị trực tiếp, vui lòng dùng nút Tải file hợp đồng.
                </div>
              )}
            </div>

            <div>
              <h4 className="font-semibold text-ocean-text mb-2">Lịch sử xử lý hợp đồng</h4>
              <DataTable
                data={detail.histories || []}
                columns={[
                  { key: 'action', title: 'Hành động', render: (h) => <strong>{h.action}</strong> },
                  { key: 'toStatus', title: 'Trạng thái mới', render: (h) => h.toStatus || '—' },
                  { key: 'detail', title: 'Chi tiết' },
                  { key: 'actorName', title: 'Người thực hiện' },
                  {
                    key: 'createdAt',
                    title: 'Thời gian',
                    render: (h) => formatDateTime(h.createdAt),
                  },
                ]}
              />
            </div>
          </div>
        )}
      </Modal>

      <Modal
        open={reasonModal.open}
        onClose={() => setReasonModal({ open: false, mode: '', contractId: null, reason: '' })}
        title={
          reasonModal.mode === 'REJECT'
            ? 'Từ chối hợp đồng'
            : reasonModal.mode === 'MORE_INFO'
              ? 'Yêu cầu bổ sung hồ sơ hợp đồng'
              : 'Chấm dứt hợp đồng'
        }
      >
        <form onSubmit={submitReasonAction} className="space-y-4">
          <Textarea
            label="Lý do chi tiết (bắt buộc)"
            required
            rows={4}
            value={reasonModal.reason}
            onChange={(e) => setReasonModal({ ...reasonModal, reason: e.target.value })}
          />
          <div className="flex justify-end gap-2">
            <Button
              variant="secondary"
              onClick={() =>
                setReasonModal({ open: false, mode: '', contractId: null, reason: '' })
              }
            >
              Hủy
            </Button>
            <Button
              type="submit"
              variant={reasonModal.mode === 'MORE_INFO' ? 'primary' : 'danger'}
              loading={submitting}
            >
              Xác nhận
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={extendModal.open}
        onClose={() => setExtendModal({ open: false, contractId: null, newEndDate: '', note: '' })}
        title="Gia hạn hợp đồng"
      >
        <form onSubmit={submitExtend} className="space-y-4">
          <Input
            label="Ngày kết thúc mới"
            type="date"
            required
            value={extendModal.newEndDate}
            onChange={(e) => setExtendModal({ ...extendModal, newEndDate: e.target.value })}
          />
          <Textarea
            label="Ghi chú gia hạn"
            rows={3}
            value={extendModal.note}
            onChange={(e) => setExtendModal({ ...extendModal, note: e.target.value })}
          />
          <div className="flex justify-end gap-2">
            <Button
              variant="secondary"
              onClick={() =>
                setExtendModal({ open: false, contractId: null, newEndDate: '', note: '' })
              }
            >
              Hủy
            </Button>
            <Button type="submit" loading={submitting}>
              Lưu gia hạn
            </Button>
          </div>
        </form>
      </Modal>
    </>
  );
}
