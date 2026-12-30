import { useCallback, useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  CreditCard,
  Download,
  Edit2,
  Eye,
  Image as ImageIcon,
  Layers,
  Plus,
  Printer,
  Share2,
  Sparkles,
  XCircle,
} from 'lucide-react';
import { buildingApi, financeApi } from '../../services/endpoints';
import { useAuth } from '../../contexts/auth-context';
import { useToast } from '../../contexts/toast-context';
import { confirmDanger } from '../../utils/swal';
import { useDebounce } from '../../hooks/use-debounce';
import { fileAdapter } from '../../platform';
import {
  buildPaymentQrUrl,
  extractApiError,
  formatCurrency,
  formatDate,
  INVOICE_STATUS_META,
  PAYMENT_METHOD_LABELS,
  PAYMENT_STATUS_META,
} from '../../utils/formatters';
import { Badge, Button, Card, Input, Select, Textarea } from '../../components/ui';
import { DataTable, Pagination, SearchFilterBar } from '../../components/data-table';
import { Modal } from '../../components/modal';
import { FileUpload } from '../../components/file-upload';
import { InvoicePrintPreview } from '../../components/finance/invoice-print-preview';
import { FinanceNotificationModal } from '../../components/finance/finance-notification-modal';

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
  const [previewInvoice, setPreviewInvoice] = useState(null);
  const [editInvoiceModal, setEditInvoiceModal] = useState(false);
  const [editForm, setEditForm] = useState({
    id: null,
    dueDate: '',
    note: '',
    items: [],
    initialItems: [],
  });
  const [cancelModal, setCancelModal] = useState({ open: false, invoice: null, reason: '' });
  const [exporting, setExporting] = useState(false);
  const [singleModal, setSingleModal] = useState(false);
  const [batchModal, setBatchModal] = useState(false);
  const [payModal, setPayModal] = useState(false);
  const [notifModalOpen, setNotifModalOpen] = useState(false);
  const [searchParams] = useSearchParams();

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

  const load = useCallback(
    async (targetPage = 0) => {
      setLoading(true);
      setError('');
      try {
        if (residentMode) {
          const list = await financeApi.myInvoices();
          const kw = debouncedKeyword.trim().toLowerCase();
          const filtered = (list || []).filter((i) => {
            const matchKw =
              !kw ||
              i.invoiceCode?.toLowerCase().includes(kw) ||
              i.apartmentCode?.toLowerCase().includes(kw);
            const matchStatus = !statusFilter || i.status === statusFilter;
            return matchKw && matchStatus;
          });
          const pageSize = 10;
          const tp = Math.max(1, Math.ceil(filtered.length / pageSize));
          const safePage = Math.min(targetPage, tp - 1);
          setInvoices(filtered.slice(safePage * pageSize, (safePage + 1) * pageSize));
          setPage(safePage);
          setTotalPages(tp);
          setTotalElements(filtered.length);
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
    },
    [debouncedKeyword, statusFilter, residentMode],
  );

  useEffect(() => {
    load(0);
  }, [load]);

  const openDetail = useCallback(
    async (id) => {
      try {
        setDetailInvoice(await financeApi.getInvoice(id));
      } catch (err) {
        toast.error(extractApiError(err));
      }
    },
    [toast],
  );

  useEffect(() => {
    const targetId = searchParams.get('invoiceId');
    if (targetId) {
      openDetail(Number(targetId));
    }
  }, [searchParams, openDetail]);

  const openPrintPreview = async (id) => {
    try {
      setPreviewInvoice(await financeApi.getInvoice(id));
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const triggerDownloadBlob = async (blob, filename, contentType = 'application/pdf') => {
    const result = await fileAdapter.downloadBlobFile({
      blob,
      fileName: filename,
      contentType,
      openPrompt: fileAdapter.isNativeFileHandler(),
    });
    return result;
  };

  const handleOpenPdf = async (inv) => {
    setExporting(true);
    try {
      const blob = await financeApi.downloadInvoicePdf(inv.id);
      await fileAdapter.openBlobFile({
        blob,
        fileName: `HOADON_${inv.invoiceCode}_${inv.apartmentCode}.pdf`,
        contentType: 'application/pdf',
      });
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setExporting(false);
    }
  };

  const handleDownloadPdf = async (inv) => {
    setExporting(true);
    try {
      const blob = await financeApi.downloadInvoicePdf(inv.id);
      const result = await triggerDownloadBlob(
        blob,
        `HOADON_${inv.invoiceCode}_${inv.apartmentCode}.pdf`,
        'application/pdf',
      );
      toast.success(
        result?.mode === 'native' && result?.savedToDocuments
          ? `Đã lưu PDF vào ${result.savedLocation}`
          : 'Đã tải hóa đơn PDF',
      );
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setExporting(false);
    }
  };

  const handleDownloadPng = async (inv) => {
    setExporting(true);
    try {
      const blob = await financeApi.downloadInvoicePng(inv.id);
      const result = await triggerDownloadBlob(
        blob,
        `HOADON_${inv.invoiceCode}_${inv.apartmentCode}.png`,
        'image/png',
      );
      toast.success(
        result?.mode === 'native' && result?.savedToDocuments
          ? `Đã lưu ảnh vào ${result.savedLocation}`
          : 'Đã tải ảnh PNG hóa đơn',
      );
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setExporting(false);
    }
  };

  const handleShareInvoice = async (inv) => {
    setExporting(true);
    try {
      const blob = await financeApi.downloadInvoicePng(inv.id);
      const result = await fileAdapter.shareBlobFile({
        blob,
        fileName: `HOADON_${inv.invoiceCode}_${inv.apartmentCode}.png`,
        contentType: 'image/png',
        title: `Hóa đơn ${inv.invoiceCode} - ${inv.apartmentCode}`,
        text: `Hóa đơn dịch vụ căn hộ ${inv.apartmentCode} kỳ ${inv.billingMonth}/${inv.billingYear}: ${formatCurrency(inv.totalAmount)}`,
      });
      if (result?.mode === 'web-download-fallback') {
        toast.info('Trình duyệt chưa hỗ trợ chia sẻ trực tiếp — đã tải ảnh PNG để bạn gửi nhanh');
      }
    } catch (err) {
      if (err?.name !== 'AbortError') toast.error(extractApiError(err));
    } finally {
      setExporting(false);
    }
  };

  const openEditInvoiceModal = (inv) => {
    const mappedItems = (inv.items || []).map((it) => ({
      id: it.id ?? null,
      feeTypeId: it.feeTypeId ? String(it.feeTypeId) : '',
      quantity: it.quantity ?? 0,
    }));
    setEditForm({
      id: inv.id,
      dueDate: inv.dueDate || '',
      note: inv.note || '',
      items: mappedItems,
      initialItems: mappedItems.map((it) => ({ ...it })),
    });
    setEditInvoiceModal(true);
  };

  const handleUpdateInvoice = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      const normalizeItems = (list) =>
        (list || [])
          .filter((it) => it.feeTypeId && Number(it.quantity) > 0)
          .map((it) => ({
            id: it.id ?? null,
            feeTypeId: Number(it.feeTypeId),
            quantity: Number(it.quantity),
          }));
      const currentItems = normalizeItems(editForm.items);
      const initialItems = normalizeItems(editForm.initialItems);
      const itemsChanged =
        currentItems.length !== initialItems.length ||
        currentItems.some(
          (it, idx) =>
            it.id !== initialItems[idx].id ||
            it.feeTypeId !== initialItems[idx].feeTypeId ||
            it.quantity !== initialItems[idx].quantity,
        );

      const payload = {
        dueDate: editForm.dueDate || null,
        note: editForm.note,
      };
      if (itemsChanged) {
        payload.items = currentItems.map(({ id, feeTypeId, quantity }) =>
          id != null ? { id, feeTypeId, quantity } : { feeTypeId, quantity },
        );
      }

      const updated = await financeApi.updateInvoice(editForm.id, payload);
      toast.success('Đã điều chỉnh hóa đơn');
      setEditInvoiceModal(false);
      setDetailInvoice(updated);
      load(page);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleCancelInvoice = async (e) => {
    e.preventDefault();
    if (!cancelModal.invoice) return;
    const ok = await confirmDanger({
      title: `Hủy hóa đơn ${cancelModal.invoice.invoiceCode}?`,
      text: 'Hóa đơn hủy sẽ giữ lại trong lịch sử kế toán để kiểm toán (audit log) và đặt công nợ còn lại về 0đ.',
      confirmText: 'Xác nhận hủy',
    });
    if (!ok) return;

    setSubmitting(true);
    try {
      const updated = await financeApi.cancelInvoice(cancelModal.invoice.id, cancelModal.reason);
      toast.success('Đã hủy hóa đơn');
      setCancelModal({ open: false, invoice: null, reason: '' });
      setDetailInvoice(updated);
      load(page);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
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
          : 'Đã ghi nhận thanh toán',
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
          <p className="text-sm text-ocean-text/65 mt-1">
            Theo dõi chi tiết phí hàng tháng, hạn thanh toán và công nợ
          </p>
        </div>
        {canCreate && (
          <div className="flex flex-wrap gap-2">
            <Button variant="secondary" onClick={() => setNotifModalOpen(true)}>
              <Sparkles className="h-4 w-4" /> AI Thông báo phí
            </Button>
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
        <SearchFilterBar
          searchValue={keyword}
          onSearchChange={setKeyword}
          searchPlaceholder="Tìm mã hóa đơn, mã căn hộ..."
        >
          <Select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="w-48"
          >
            <option value="">Mọi trạng thái</option>
            {Object.entries(INVOICE_STATUS_META).map(([k, v]) => (
              <option key={k} value={k}>
                {v.label}
              </option>
            ))}
          </Select>
        </SearchFilterBar>

        <DataTable
          compact
          data={invoices}
          loading={loading}
          error={error}
          onRetry={() => load(page)}
          columns={[
            {
              key: 'invoiceCode',
              title: 'Hóa đơn',
              render: (i) => (
                <div className="whitespace-nowrap">
                  <div className="font-semibold text-ocean-primary-strong">{i.invoiceCode}</div>
                  <div className="text-xs text-ocean-text/60">
                    Căn hộ {i.apartmentCode} · Kỳ {i.billingMonth}/{i.billingYear}
                  </div>
                </div>
              ),
            },
            {
              key: 'dueDate',
              title: 'Hạn TT',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap text-xs text-ocean-text/80',
              render: (i) => formatDate(i.dueDate),
            },
            {
              key: 'totalAmount',
              title: 'Tổng / Đã thu',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (i) => (
                <div>
                  <strong>{formatCurrency(i.totalAmount)}</strong>
                  <div className="text-xs text-ocean-text/60">
                    Đã thu: {formatCurrency(i.paidAmount)}
                  </div>
                </div>
              ),
            },
            {
              key: 'remainingAmount',
              title: 'Còn nợ',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (i) => (
                <span
                  className={
                    Number(i.remainingAmount) > 0
                      ? 'text-semantic-danger font-semibold'
                      : 'text-semantic-success font-medium'
                  }
                >
                  {formatCurrency(i.remainingAmount)}
                </span>
              ),
            },
            {
              key: 'status',
              title: 'Trạng thái',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (i) => {
                const m = INVOICE_STATUS_META[i.status] || { label: i.status, variant: 'neutral' };
                return <Badge variant={m.variant}>{m.label}</Badge>;
              },
            },
            {
              key: 'actions',
              title: 'Thao tác',
              className: 'text-right whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (i) => (
                <div className="flex items-center justify-end gap-1">
                  <Button
                    size="sm"
                    variant="secondary"
                    className="!px-2 !gap-1"
                    onClick={() => openDetail(i.id)}
                  >
                    <Eye className="h-3.5 w-3.5 shrink-0" /> Chi tiết
                  </Button>
                  <Button
                    size="sm"
                    variant="ghost"
                    className="!px-2 !gap-1"
                    title="Xem trước & In hóa đơn"
                    onClick={() => openPrintPreview(i.id)}
                  >
                    <Printer className="h-3.5 w-3.5 shrink-0" /> In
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

      {canCreate && (
        <FinanceNotificationModal
          open={notifModalOpen}
          onClose={() => setNotifModalOpen(false)}
          apartments={apartments}
        />
      )}
    </div>
  );
}
