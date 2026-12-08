import { useEffect, useState } from 'react';
import { CreditCard, Eye, Layers, Plus } from 'lucide-react';
import { buildingApi, financeApi } from '../../services/endpoints';
import { useAuth } from '../../contexts/auth-context';
import { useToast } from '../../contexts/toast-context';
import { useDebounce } from '../../hooks/use-debounce';
import {
  extractApiError,
  formatCurrency,
  formatDate,
  INVOICE_STATUS_META,
  PAYMENT_STATUS_META,
} from '../../utils/formatters';
import { Badge, Button, Card, Input, Select, Textarea } from '../../components/ui';
import { DataTable, Pagination, SearchFilterBar } from '../../components/data-table';
import { Modal } from '../../components/modal';
import { FileUpload } from '../../components/file-upload';

export function InvoicesPage({ residentMode = false }) {
  const toast = useToast();
  const { hasAnyRole } = useAuth();
  const canCreate = !residentMode && hasAnyRole(['ADMIN', 'ACCOUNTANT']);

  const [invoices, setInvoices] = useState([]);
  const [apartments, setApartments] = useState([]);
  const [fees, setFees] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [keyword, setKeyword] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [detailInvoice, setDetailInvoice] = useState(null);
  const [singleModal, setSingleModal] = useState(false);
  const [batchModal, setBatchModal] = useState(false);
  const [payModal, setPayModal] = useState(false);

  const now = new Date();
  const [singleForm, setSingleForm] = useState({
    apartmentId: '',
    billingMonth: now.getMonth() + 1,
    billingYear: now.getFullYear(),
    note: '',
    items: [],
  });
  const [batchForm, setBatchForm] = useState({
    billingMonth: now.getMonth() + 1,
    billingYear: now.getFullYear(),
    note: '',
  });
  const [payForm, setPayForm] = useState({
    amount: '',
    paymentMethod: 'BANK_TRANSFER',
    transactionReference: '',
    note: '',
    attachments: [],
    autoConfirm: false,
  });
  const [submitting, setSubmitting] = useState(false);

  const debouncedKeyword = useDebounce(keyword);

  const load = async (targetPage = page) => {
    setLoading(true);
    setError('');
    try {
      if (residentMode) {
        const list = await financeApi.myInvoices();
        setInvoices(list || []);
        setTotalPages(1);
        setTotalElements(list?.length || 0);
      } else {
        const [invRes, aptRes, feeList] = await Promise.all([
          financeApi.invoices({
            keyword: debouncedKeyword || undefined,
            status: statusFilter || undefined,
            page: targetPage,
            size: 10,
          }),
          buildingApi.apartments({ page: 0, size: 200 }),
          financeApi.fees(true),
        ]);
        setInvoices(invRes.content || []);
        setPage(invRes.page);
        setTotalPages(invRes.totalPages);
        setTotalElements(invRes.totalElements);
        setApartments(aptRes.content || []);
        setFees(feeList || []);
      }
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load(0);
  }, [debouncedKeyword, statusFilter, residentMode]);

  const openDetail = async (id) => {
    try {
      setDetailInvoice(await financeApi.getInvoice(id));
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const handleCreateSingle = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      const manualItems = singleForm.items
        .filter((it) => it.feeTypeId && Number(it.quantity) > 0)
        .map((it) => ({
          feeTypeId: Number(it.feeTypeId),
          quantity: Number(it.quantity),
        }));
      await financeApi.createInvoice({
        apartmentId: Number(singleForm.apartmentId),
        billingMonth: Number(singleForm.billingMonth),
        billingYear: Number(singleForm.billingYear),
        note: singleForm.note,
        items: manualItems.length ? manualItems : undefined,
      });
      toast.success('Đã tạo hóa đơn');
      setSingleModal(false);
      load(0);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleMarkOverdue = async () => {
    try {
      const res = await financeApi.markOverdue();
      toast.success(`Đã cập nhật ${res.updatedCount || 0} hóa đơn quá hạn`);
      load(page);
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const handleBatch = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      const res = await financeApi.generateBatch({
        billingMonth: Number(batchForm.billingMonth),
        billingYear: Number(batchForm.billingYear),
        note: batchForm.note,
        includeAutoFees: true,
      });
      toast.success(`Đã tạo ${res.createdCount} hóa đơn (bỏ qua ${res.skippedCount} căn hộ)`);
      setBatchModal(false);
      load(0);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const openPayModal = (invoice) => {
    setPayForm({
      amount: String(invoice.remainingAmount),
      paymentMethod: residentMode ? 'BANK_TRANSFER' : 'CASH',
      transactionReference: '',
      note: '',
      attachments: [],
      autoConfirm: !residentMode,
    });
    setPayModal(true);
  };

  const handleCreatePayment = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      await financeApi.createPayment({
        invoiceId: detailInvoice.id,
        amount: Number(payForm.amount),
        paymentMethod: payForm.paymentMethod,
        transactionReference: payForm.transactionReference || null,
        transferContent: detailInvoice.transferContent,
        proofImageUrl: payForm.attachments?.[0]?.fileUrl || null,
        note: payForm.note,
        autoConfirm: !residentMode && payForm.autoConfirm,
      });
      toast.success(
        residentMode
          ? 'Đã gửi thông tin chuyển khoản. Kế toán sẽ kiểm tra và xác nhận.'
          : 'Đã ghi nhận thanh toán'
      );
      setPayModal(false);
      await openDetail(detailInvoice.id);
      load(page);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">
            {residentMode ? 'Hóa đơn & Thanh toán' : 'Quản lý hóa đơn'}
          </h1>
          <p className="text-sm text-ocean-text/65 mt-1">Theo dõi chi tiết phí hàng tháng, hạn thanh toán và công nợ</p>
        </div>
        {canCreate && (
          <div className="flex flex-wrap gap-2">
            <Button variant="secondary" onClick={handleMarkOverdue}>
              Cập nhật quá hạn
            </Button>
            <Button variant="secondary" onClick={() => setBatchModal(true)}>
              <Layers className="h-4 w-4" /> Tạo hóa đơn hàng loạt
            </Button>
            <Button
              onClick={() => {
                setSingleForm({ ...singleForm, apartmentId: apartments[0]?.id || '', items: [] });
                setSingleModal(true);
              }}
            >
              <Plus className="h-4 w-4" /> Tạo hóa đơn lẻ
            </Button>
          </div>
        )}
      </div>

      <Card>
        {!residentMode && (
          <SearchFilterBar searchValue={keyword} onSearchChange={setKeyword} searchPlaceholder="Tìm mã hóa đơn, mã căn hộ...">
            <Select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)} className="w-48">
              <option value="">Mọi trạng thái</option>
              {Object.entries(INVOICE_STATUS_META).map(([k, v]) => (
                <option key={k} value={k}>{v.label}</option>
              ))}
            </Select>
          </SearchFilterBar>
        )}

        <DataTable
          data={invoices}
          loading={loading}
          error={error}
          onRetry={() => load(page)}
          columns={[
            { key: 'invoiceCode', title: 'Mã hóa đơn', render: (i) => <span className="font-semibold text-ocean-primary-strong">{i.invoiceCode}</span> },
            { key: 'apartmentCode', title: 'Căn hộ' },
            { key: 'period', title: 'Kỳ', render: (i) => `${i.billingMonth}/${i.billingYear}` },
            { key: 'dueDate', title: 'Hạn thanh toán', render: (i) => formatDate(i.dueDate) },
            { key: 'totalAmount', title: 'Tổng tiền', render: (i) => <strong>{formatCurrency(i.totalAmount)}</strong> },
            { key: 'paidAmount', title: 'Đã thu', render: (i) => formatCurrency(i.paidAmount) },
            { key: 'remainingAmount', title: 'Còn nợ', render: (i) => <span className="text-semantic-danger font-medium">{formatCurrency(i.remainingAmount)}</span> },
            {
              key: 'status',
              title: 'Trạng thái',
              render: (i) => {
                const m = INVOICE_STATUS_META[i.status] || { label: i.status, variant: 'neutral' };
                return <Badge variant={m.variant}>{m.label}</Badge>;
              },
            },
            {
              key: 'actions',
              title: 'Thao tác',
              render: (i) => (
                <Button size="sm" variant="secondary" onClick={() => openDetail(i.id)}>
                  <Eye className="h-3.5 w-3.5" /> Chi tiết
                </Button>
              ),
            },
          ]}
        />
        {!residentMode && (
          <Pagination page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={(p) => load(p)} />
        )}
      </Card>

      <Modal
        open={Boolean(detailInvoice)}
        onClose={() => setDetailInvoice(null)}
        title={`Chi tiết hóa đơn ${detailInvoice?.invoiceCode || ''}`}
        maxWidth="max-w-3xl"
      >
        {detailInvoice && (
          <div className="space-y-5 text-sm">
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 bg-ocean-surface p-3 rounded-lg">
              <div><span className="text-ocean-text/65">Căn hộ:</span> <strong>{detailInvoice.apartmentCode}</strong></div>
              <div><span className="text-ocean-text/65">Kỳ:</span> <strong>{detailInvoice.billingMonth}/{detailInvoice.billingYear}</strong></div>
              <div><span className="text-ocean-text/65">Tổng tiền:</span> <strong>{formatCurrency(detailInvoice.totalAmount)}</strong></div>
              <div><span className="text-ocean-text/65">Còn nợ:</span> <strong className="text-semantic-danger">{formatCurrency(detailInvoice.remainingAmount)}</strong></div>
            </div>

            <div>
              <h4 className="font-semibold text-ocean-text mb-2">Chi tiết các khoản phí</h4>
              <DataTable
                data={detailInvoice.items || []}
                columns={[
                  { key: 'feeName', title: 'Khoản phí' },
                  { key: 'unit', title: 'Đơn vị' },
                  { key: 'quantity', title: 'Số lượng' },
                  { key: 'unitPrice', title: 'Đơn giá', render: (x) => formatCurrency(x.unitPrice) },
                  { key: 'amount', title: 'Thành tiền', render: (x) => <strong>{formatCurrency(x.amount)}</strong> },
                ]}
              />
            </div>

            {detailInvoice.remainingAmount > 0 && detailInvoice.paymentAccount && (
              <div className="rounded-lg border border-ocean-primary/30 bg-ocean-surface-muted/60 p-4 flex flex-col sm:flex-row gap-4 items-center justify-between">
                <div className="space-y-1">
                  <div className="font-semibold text-ocean-primary-strong">Thông tin chuyển khoản ngân hàng</div>
                  <div>Ngân hàng: <strong>{detailInvoice.paymentAccount.bankName} ({detailInvoice.paymentAccount.bankCode})</strong></div>
                  <div>Số tài khoản: <strong>{detailInvoice.paymentAccount.accountNumber}</strong></div>
                  <div>Chủ tài khoản: <strong>{detailInvoice.paymentAccount.accountHolder}</strong></div>
                  <div>Nội dung CK: <strong className="text-ocean-primary-strong">{detailInvoice.transferContent}</strong></div>
                </div>
                {detailInvoice.paymentAccount.qrTemplateUrl && (
                  <img
                    src={`${detailInvoice.paymentAccount.qrTemplateUrl}?amount=${Math.round(detailInvoice.remainingAmount)}&addInfo=${encodeURIComponent(detailInvoice.transferContent)}`}
                    alt="QR chuyển khoản"
                    className="h-32 w-32 rounded-lg border border-ocean-primary/30 bg-white object-contain"
                  />
                )}
              </div>
            )}

            <div>
              <div className="flex items-center justify-between mb-2">
                <h4 className="font-semibold text-ocean-text">Lịch sử thanh toán</h4>
                {detailInvoice.remainingAmount > 0 && (residentMode || hasAnyRole(['ADMIN', 'ACCOUNTANT'])) && (
                  <Button size="sm" onClick={() => openPayModal(detailInvoice)}>
                    <CreditCard className="h-3.5 w-3.5" />
                    {residentMode ? 'Báo đã chuyển khoản' : 'Ghi nhận thanh toán'}
                  </Button>
                )}
              </div>
              <DataTable
                data={detailInvoice.payments || []}
                emptyTitle="Chưa có giao dịch thanh toán"
                columns={[
                  { key: 'paymentCode', title: 'Mã GD' },
                  { key: 'paymentMethod', title: 'Phương thức' },
                  { key: 'amount', title: 'Số tiền', render: (p) => formatCurrency(p.amount) },
                  { key: 'transactionReference', title: 'Mã tham chiếu', render: (p) => p.transactionReference || '—' },
                  {
                    key: 'status',
                    title: 'Trạng thái',
                    render: (p) => {
                      const m = PAYMENT_STATUS_META[p.status] || { label: p.status, variant: 'neutral' };
                      return <Badge variant={m.variant}>{m.label}</Badge>;
                    },
                  },
                ]}
              />
            </div>
          </div>
        )}
      </Modal>

      <Modal open={singleModal} onClose={() => setSingleModal(false)} title="Tạo hóa đơn cho căn hộ">
        <form onSubmit={handleCreateSingle} className="space-y-4">
          <Select label="Căn hộ" required value={singleForm.apartmentId} onChange={(e) => setSingleForm({ ...singleForm, apartmentId: e.target.value })}>
            <option value="">-- Chọn căn hộ --</option>
            {apartments.map((a) => (
              <option key={a.id} value={a.id}>{a.apartmentCode} ({a.area} m²)</option>
            ))}
          </Select>
          <div className="grid grid-cols-2 gap-3">
            <Input label="Tháng" type="number" min={1} max={12} value={singleForm.billingMonth} onChange={(e) => setSingleForm({ ...singleForm, billingMonth: e.target.value })} />
            <Input label="Năm" type="number" min={2020} max={2100} value={singleForm.billingYear} onChange={(e) => setSingleForm({ ...singleForm, billingYear: e.target.value })} />
          </div>
          <p className="text-xs text-ocean-text/65">
            Để trống danh sách khoản phí bên dưới nếu muốn hệ thống tự tính theo diện tích & xe. Hoặc chọn chi tiết từng khoản (ví dụ: điện, nước, quản lý):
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
          <Textarea label="Ghi chú" value={singleForm.note} onChange={(e) => setSingleForm({ ...singleForm, note: e.target.value })} />
          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setSingleModal(false)}>Hủy</Button>
            <Button type="submit" loading={submitting}>Tạo hóa đơn</Button>
          </div>
        </form>
      </Modal>

      <Modal open={batchModal} onClose={() => setBatchModal(false)} title="Tạo hóa đơn hàng loạt theo tháng">
        <form onSubmit={handleBatch} className="space-y-4">
          <div className="grid grid-cols-2 gap-3">
            <Input label="Tháng" type="number" min={1} max={12} value={batchForm.billingMonth} onChange={(e) => setBatchForm({ ...batchForm, billingMonth: e.target.value })} />
            <Input label="Năm" type="number" min={2020} max={2100} value={batchForm.billingYear} onChange={(e) => setBatchForm({ ...batchForm, billingYear: e.target.value })} />
          </div>
          <Textarea label="Ghi chú chung" value={batchForm.note} onChange={(e) => setBatchForm({ ...batchForm, note: e.target.value })} />
          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setBatchModal(false)}>Hủy</Button>
            <Button type="submit" loading={submitting}>Tạo hàng loạt</Button>
          </div>
        </form>
      </Modal>

      <Modal open={payModal} onClose={() => setPayModal(false)} title={residentMode ? 'Gửi thông tin chuyển khoản' : 'Ghi nhận thanh toán'}>
        <form onSubmit={handleCreatePayment} className="space-y-4">
          <Input label="Số tiền thanh toán (VNĐ)" type="number" required value={payForm.amount} onChange={(e) => setPayForm({ ...payForm, amount: e.target.value })} />
          {!residentMode && (
            <Select label="Phương thức" value={payForm.paymentMethod} onChange={(e) => setPayForm({ ...payForm, paymentMethod: e.target.value })}>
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
          <Textarea label="Ghi chú" value={payForm.note} onChange={(e) => setPayForm({ ...payForm, note: e.target.value })} />
          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setPayModal(false)}>Hủy</Button>
            <Button type="submit" loading={submitting}>Gửi thanh toán</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
