import { Download, Image as ImageIcon, Printer, Share2 } from 'lucide-react';
import {
  buildPaymentQrUrl,
  formatCurrency,
  PAYMENT_METHOD_LABELS,
  PAYMENT_STATUS_META,
} from '../../../utils/formatters';
import { Badge, Button, Input, Select, Textarea } from '../../../components/ui';
import { Modal } from '../../../components/modal';
import { FileUpload } from '../../../components/file-upload';
import { InvoicePrintPreview } from '../../../components/finance/invoice-print-preview';

export function InvoiceModals({
  CreditCard,
  DataTable,
  Edit2,
  XCircle,
  apartments,
  batchForm,
  batchModal,
  canCreate,
  cancelModal,
  detailInvoice,
  editForm,
  editInvoiceModal,
  exporting,
  extractApiError,
  fees,
  fileAdapter,
  financeApi,
  handleBatch,
  handleCancelInvoice,
  handleCreatePayment,
  handleCreateSingle,
  handleDownloadPdf,
  handleDownloadPng,
  handleOpenPdf,
  handleShareInvoice,
  handleUpdateInvoice,
  hasAnyRole,
  openEditInvoiceModal,
  openPayModal,
  payForm,
  payModal,
  previewInvoice,
  residentMode,
  setBatchForm,
  setBatchModal,
  setCancelModal,
  setDetailInvoice,
  setEditForm,
  setEditInvoiceModal,
  setPayForm,
  setPayModal,
  setPreviewInvoice,
  setSingleForm,
  setSingleModal,
  singleForm,
  singleModal,
  submitting,
  toast,
}) {
  return (
    <>
      <Modal
        open={Boolean(detailInvoice)}
        onClose={() => setDetailInvoice(null)}
        title={`Chi tiết hóa đơn ${detailInvoice?.invoiceCode || ''}`}
        maxWidth="max-w-3xl"
      >
        {detailInvoice && (
          <div className="space-y-5 text-sm">
            <div className="flex flex-wrap justify-end gap-2">
              {canCreate &&
                detailInvoice.paidAmount === 0 &&
                !['PAID', 'PARTIALLY_PAID', 'CANCELLED'].includes(detailInvoice.status) && (
                  <>
                    <Button
                      size="sm"
                      variant="secondary"
                      onClick={() => openEditInvoiceModal(detailInvoice)}
                    >
                      <Edit2 className="h-3.5 w-3.5" /> Sửa hóa đơn
                    </Button>
                    <Button
                      size="sm"
                      variant="danger"
                      onClick={() =>
                        setCancelModal({ open: true, invoice: detailInvoice, reason: '' })
                      }
                    >
                      <XCircle className="h-3.5 w-3.5" /> Hủy hóa đơn
                    </Button>
                  </>
                )}
              <Button
                size="sm"
                variant="secondary"
                onClick={() => setPreviewInvoice(detailInvoice)}
              >
                <Printer className="h-3.5 w-3.5" /> Xem trước & In (A4)
              </Button>
              <Button
                size="sm"
                variant="secondary"
                loading={exporting}
                onClick={() => handleDownloadPdf(detailInvoice)}
              >
                <Download className="h-3.5 w-3.5" /> Tải PDF
              </Button>
              <Button
                size="sm"
                variant="secondary"
                loading={exporting}
                onClick={() => handleDownloadPng(detailInvoice)}
              >
                <ImageIcon className="h-3.5 w-3.5" /> Tải PNG
              </Button>
              <Button
                size="sm"
                variant="primary"
                loading={exporting}
                onClick={() => handleShareInvoice(detailInvoice)}
              >
                <Share2 className="h-3.5 w-3.5" /> Chia sẻ
              </Button>
            </div>
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 bg-ocean-surface p-3 rounded-lg">
              <div>
                <span className="text-ocean-text/65">Căn hộ:</span>{' '}
                <strong>{detailInvoice.apartmentCode}</strong>
              </div>
              <div>
                <span className="text-ocean-text/65">Kỳ:</span>{' '}
                <strong>
                  {detailInvoice.billingMonth}/{detailInvoice.billingYear}
                </strong>
              </div>
              <div>
                <span className="text-ocean-text/65">Tổng tiền:</span>{' '}
                <strong>{formatCurrency(detailInvoice.totalAmount)}</strong>
              </div>
              <div>
                <span className="text-ocean-text/65">Còn nợ:</span>{' '}
                <strong className="text-semantic-danger">
                  {formatCurrency(detailInvoice.remainingAmount)}
                </strong>
              </div>
            </div>

            <div>
              <h4 className="font-semibold text-ocean-text mb-2">Chi tiết các khoản phí</h4>
              <DataTable
                data={detailInvoice.items || []}
                columns={[
                  { key: 'feeName', title: 'Khoản phí' },
                  { key: 'unit', title: 'Đơn vị' },
                  { key: 'quantity', title: 'Số lượng' },
                  {
                    key: 'unitPrice',
                    title: 'Đơn giá',
                    render: (x) => formatCurrency(x.unitPrice),
                  },
                  {
                    key: 'amount',
                    title: 'Thành tiền',
                    render: (x) => <strong>{formatCurrency(x.amount)}</strong>,
                  },
                ]}
              />
            </div>

            {detailInvoice.remainingAmount > 0 && detailInvoice.paymentAccount && (
              <div className="rounded-lg border border-ocean-primary/30 bg-ocean-surface-muted/60 p-4 flex flex-col sm:flex-row gap-4 items-center justify-between">
                <div className="space-y-1">
                  <div className="font-semibold text-ocean-primary-strong">
                    Thông tin chuyển khoản
                  </div>
                  <div>
                    Số tài khoản (STK):{' '}
                    <strong className="text-base">
                      {detailInvoice.paymentAccount.accountNumber}
                    </strong>
                  </div>
                </div>
                <img
                  src={buildPaymentQrUrl(
                    detailInvoice.paymentAccount.qrTemplateUrl,
                    detailInvoice.remainingAmount,
                    detailInvoice.transferContent || detailInvoice.invoiceCode,
                  )}
                  alt="QR chuyển khoản"
                  className="h-32 w-32 rounded-lg border border-ocean-primary/30 bg-white object-contain"
                />
              </div>
            )}

            <div>
              <div className="flex items-center justify-between mb-2">
                <h4 className="font-semibold text-ocean-text">Lịch sử thanh toán</h4>
                {detailInvoice.remainingAmount > 0 &&
                  (residentMode || hasAnyRole(['ADMIN', 'ACCOUNTANT'])) && (
                    <Button size="sm" onClick={() => openPayModal(detailInvoice)}>
                      <CreditCard className="h-3.5 w-3.5" />
                      {residentMode ? 'Báo đã chuyển khoản' : 'Ghi nhận thanh toán'}
                    </Button>
                  )}
              </div>
              <DataTable
                compact
                data={detailInvoice.payments || []}
                emptyTitle="Chưa có giao dịch thanh toán"
                columns={[
                  {
                    key: 'paymentCode',
                    title: 'Mã GD',
                    className: 'whitespace-nowrap',
                    tdClassName: 'whitespace-nowrap font-semibold',
                  },
                  {
                    key: 'paymentMethod',
                    title: 'Phương thức',
                    className: 'whitespace-nowrap',
                    tdClassName: 'whitespace-nowrap',
                    render: (p) => PAYMENT_METHOD_LABELS[p.paymentMethod] || p.paymentMethod,
                  },
                  {
                    key: 'amount',
                    title: 'Số tiền',
                    className: 'whitespace-nowrap',
                    tdClassName: 'whitespace-nowrap',
                    render: (p) => formatCurrency(p.amount),
                  },
                  {
                    key: 'transactionReference',
                    title: 'Mã tham chiếu',
                    render: (p) => p.transactionReference || '—',
                  },
                  {
                    key: 'status',
                    title: 'Trạng thái',
                    render: (p) => {
                      const m = PAYMENT_STATUS_META[p.status] || {
                        label: p.status,
                        variant: 'neutral',
                      };
                      return <Badge variant={m.variant}>{m.label}</Badge>;
                    },
                  },
                  {
                    key: 'receipt',
                    title: 'Phiếu thu',
                    render: (p) =>
                      p.status === 'CONFIRMED' ? (
                        <Button
                          size="sm"
                          variant="ghost"
                          onClick={async () => {
                            try {
                              const blob = await financeApi.downloadPaymentReceiptPdf(p.id);
                              await fileAdapter.downloadBlobFile({
                                blob,
                                fileName: `phieu-thu-${p.paymentCode}.pdf`,
                                contentType: 'application/pdf',
                                openPrompt: fileAdapter.isNativeFileHandler(),
                              });
                            } catch (err) {
                              toast.error(extractApiError(err));
                            }
                          }}
                        >
                          <Download className="h-3.5 w-3.5" /> PDF
                        </Button>
                      ) : (
                        '—'
                      ),
                  },
                ]}
              />
            </div>
          </div>
        )}
      </Modal>

      <Modal
        open={singleModal}
        onClose={() => setSingleModal(false)}
        title="Tạo hóa đơn cho căn hộ"
      >
        <form onSubmit={handleCreateSingle} className="space-y-4">
          <Select
            label="Căn hộ"
            required
            value={singleForm.apartmentId}
            onChange={(e) => setSingleForm({ ...singleForm, apartmentId: e.target.value })}
          >
            <option value="">-- Chọn căn hộ --</option>
            {apartments.map((a) => (
              <option key={a.id} value={a.id}>
                {a.apartmentCode} ({a.area} m²)
              </option>
            ))}
          </Select>
          <div className="grid grid-cols-2 gap-3">
            <Input
              label="Tháng"
              type="number"
              min={1}
              max={12}
              value={singleForm.billingMonth}
              onChange={(e) => setSingleForm({ ...singleForm, billingMonth: e.target.value })}
            />
            <Input
              label="Năm"
              type="number"
              min={2020}
              max={2100}
              value={singleForm.billingYear}
              onChange={(e) => setSingleForm({ ...singleForm, billingYear: e.target.value })}
            />
          </div>
          <p className="text-xs text-ocean-text/65">
            Để trống danh sách khoản phí bên dưới nếu muốn hệ thống tự tính theo diện tích & xe.
            Hoặc chọn chi tiết từng khoản (ví dụ: điện, nước, quản lý):
          </p>
          <div className="space-y-2">
            {singleForm.items.map((item, idx) => (
              <div key={idx} className="grid grid-cols-12 gap-2 items-end">
                <div className="col-span-7">
                  <Select
                    label={idx === 0 ? 'Loại phí' : undefined}
                    value={item.feeTypeId}
                    onChange={(e) => {
                      const next = [...singleForm.items];
                      next[idx] = { ...next[idx], feeTypeId: e.target.value };
                      setSingleForm({ ...singleForm, items: next });
                    }}
                  >
                    <option value="">-- Chọn loại phí --</option>
                    {fees.map((f) => (
                      <option key={f.id} value={f.id}>
                        {f.name} ({formatCurrency(f.defaultUnitPrice)}/{f.unit})
                      </option>
                    ))}
                  </Select>
                </div>
                <div className="col-span-3">
                  <Input
                    label={idx === 0 ? 'Số lượng' : undefined}
                    type="number"
                    step="0.01"
                    min="0"
                    value={item.quantity}
                    onChange={(e) => {
                      const next = [...singleForm.items];
                      next[idx] = { ...next[idx], quantity: e.target.value };
                      setSingleForm({ ...singleForm, items: next });
                    }}
                  />
                </div>
                <div className="col-span-2">
                  <Button
                    size="sm"
                    variant="ghost"
                    onClick={() =>
                      setSingleForm({
                        ...singleForm,
                        items: singleForm.items.filter((_, i) => i !== idx),
                      })
                    }
                  >
                    Xóa
                  </Button>
                </div>
              </div>
            ))}
            <Button
              size="sm"
              variant="secondary"
              onClick={() =>
                setSingleForm({
                  ...singleForm,
                  items: [...singleForm.items, { feeTypeId: fees[0]?.id || '', quantity: 1 }],
                })
              }
            >
              + Thêm dòng phí thủ công
            </Button>
          </div>
          <Textarea
            label="Ghi chú"
            value={singleForm.note}
            onChange={(e) => setSingleForm({ ...singleForm, note: e.target.value })}
          />
          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setSingleModal(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={submitting}>
              Tạo hóa đơn
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={batchModal}
        onClose={() => setBatchModal(false)}
        title="Tạo hóa đơn hàng loạt theo tháng"
      >
        <form onSubmit={handleBatch} className="space-y-4">
          <div className="grid grid-cols-2 gap-3">
            <Input
              label="Tháng"
              type="number"
              min={1}
              max={12}
              value={batchForm.billingMonth}
              onChange={(e) => setBatchForm({ ...batchForm, billingMonth: e.target.value })}
            />
            <Input
              label="Năm"
              type="number"
              min={2020}
              max={2100}
              value={batchForm.billingYear}
              onChange={(e) => setBatchForm({ ...batchForm, billingYear: e.target.value })}
            />
          </div>
          <Textarea
            label="Ghi chú chung"
            value={batchForm.note}
            onChange={(e) => setBatchForm({ ...batchForm, note: e.target.value })}
          />
          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setBatchModal(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={submitting}>
              Tạo hàng loạt
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={payModal}
        onClose={() => setPayModal(false)}
        title={residentMode ? 'Gửi thông tin chuyển khoản' : 'Ghi nhận thanh toán'}
      >
        <form onSubmit={handleCreatePayment} className="space-y-4">
          <Input
            label="Số tiền thanh toán (VNĐ)"
            type="number"
            required
            value={payForm.amount}
            onChange={(e) => setPayForm({ ...payForm, amount: e.target.value })}
          />
          {!residentMode && (
            <Select
              label="Phương thức"
              value={payForm.paymentMethod}
              onChange={(e) => setPayForm({ ...payForm, paymentMethod: e.target.value })}
            >
              <option value="CASH">Tiền mặt tại văn phòng</option>
              <option value="BANK_TRANSFER">Chuyển khoản ngân hàng</option>
            </Select>
          )}
          <Input
            label="Mã giao dịch / Số chứng từ"
            placeholder="VD: VCB123456"
            value={payForm.transactionReference}
            onChange={(e) => setPayForm({ ...payForm, transactionReference: e.target.value })}
          />
          <FileUpload
            label="Ảnh biên lai / chứng từ (tùy chọn)"
            maxFiles={1}
            files={payForm.attachments}
            onChange={(attachments) => setPayForm({ ...payForm, attachments })}
          />
          <Textarea
            label="Ghi chú"
            value={payForm.note}
            onChange={(e) => setPayForm({ ...payForm, note: e.target.value })}
          />
          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setPayModal(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={submitting}>
              Gửi thanh toán
            </Button>
          </div>
        </form>
      </Modal>
      <Modal
        open={Boolean(previewInvoice)}
        onClose={() => setPreviewInvoice(null)}
        title={
          previewInvoice
            ? `Xem trước & In hóa đơn ${previewInvoice.invoiceCode}`
            : 'Xem trước hóa đơn'
        }
        maxWidth="max-w-4xl"
      >
        <InvoicePrintPreview
          invoice={previewInvoice}
          exporting={exporting}
          onPrint={() => window.print()}
          onOpenPdf={() => handleOpenPdf(previewInvoice)}
          onDownloadPdf={() => handleDownloadPdf(previewInvoice)}
          onDownloadPng={() => handleDownloadPng(previewInvoice)}
          onShare={() => handleShareInvoice(previewInvoice)}
        />
      </Modal>

      <Modal
        open={editInvoiceModal}
        onClose={() => setEditInvoiceModal(false)}
        title="Điều chỉnh hóa đơn chưa thanh toán"
        maxWidth="max-w-2xl"
      >
        <form onSubmit={handleUpdateInvoice} className="space-y-4">
          <Input
            label="Hạn thanh toán"
            type="date"
            value={editForm.dueDate}
            onChange={(e) => setEditForm({ ...editForm, dueDate: e.target.value })}
          />
          <div className="space-y-2">
            {editForm.items.map((item, idx) => (
              <div key={idx} className="grid grid-cols-12 gap-2 items-end">
                <div className="col-span-7">
                  <Select
                    label={idx === 0 ? 'Loại phí' : undefined}
                    value={item.feeTypeId}
                    onChange={(e) => {
                      const next = [...editForm.items];
                      next[idx] = { ...next[idx], feeTypeId: e.target.value };
                      setEditForm({ ...editForm, items: next });
                    }}
                  >
                    <option value="">-- Chọn loại phí --</option>
                    {fees.map((f) => (
                      <option key={f.id} value={f.id}>
                        {f.name} ({formatCurrency(f.defaultUnitPrice)}/{f.unit})
                      </option>
                    ))}
                  </Select>
                </div>
                <div className="col-span-3">
                  <Input
                    label={idx === 0 ? 'Số lượng' : undefined}
                    type="number"
                    step="0.01"
                    min="0"
                    value={item.quantity}
                    onChange={(e) => {
                      const next = [...editForm.items];
                      next[idx] = { ...next[idx], quantity: e.target.value };
                      setEditForm({ ...editForm, items: next });
                    }}
                  />
                </div>
                <div className="col-span-2">
                  <Button
                    size="sm"
                    variant="ghost"
                    onClick={() =>
                      setEditForm({
                        ...editForm,
                        items: editForm.items.filter((_, i) => i !== idx),
                      })
                    }
                  >
                    Xóa
                  </Button>
                </div>
              </div>
            ))}
            <Button
              size="sm"
              variant="secondary"
              onClick={() =>
                setEditForm({
                  ...editForm,
                  items: [...editForm.items, { feeTypeId: fees[0]?.id || '', quantity: 1 }],
                })
              }
            >
              + Thêm dòng phí
            </Button>
          </div>
          <Textarea
            label="Ghi chú"
            value={editForm.note}
            onChange={(e) => setEditForm({ ...editForm, note: e.target.value })}
          />
          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setEditInvoiceModal(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={submitting}>
              Lưu điều chỉnh
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={cancelModal.open}
        onClose={() => setCancelModal({ open: false, invoice: null, reason: '' })}
        title={`Hủy hóa đơn ${cancelModal.invoice?.invoiceCode || ''}`}
      >
        <form onSubmit={handleCancelInvoice} className="space-y-4">
          <Textarea
            label="Lý do hủy hóa đơn (bắt buộc)"
            required
            rows={3}
            value={cancelModal.reason}
            onChange={(e) => setCancelModal({ ...cancelModal, reason: e.target.value })}
          />
          <div className="flex justify-end gap-2">
            <Button
              variant="secondary"
              onClick={() => setCancelModal({ open: false, invoice: null, reason: '' })}
            >
              Đóng
            </Button>
            <Button type="submit" variant="danger" loading={submitting}>
              Xác nhận hủy
            </Button>
          </div>
        </form>
      </Modal>
    </>
  );
}
