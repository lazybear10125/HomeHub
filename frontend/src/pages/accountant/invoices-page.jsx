import { useCallback, useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { CreditCard, Edit2, Eye, Layers, Plus, Printer, Sparkles, XCircle } from 'lucide-react';
import { buildingApi, financeApi } from '../../services/endpoints';
import { useAuth } from '../../contexts/auth-context';
import { useToast } from '../../contexts/toast-context';
import { confirmDanger } from '../../utils/swal';
import { useDebounce } from '../../hooks/use-debounce';
import { fileAdapter } from '../../platform';
import {
  extractApiError,
  formatCurrency,
  formatDate,
  INVOICE_STATUS_META,
} from '../../utils/formatters';
import { Badge, Button, Card, Select } from '../../components/ui';
import { DataTable, Pagination, SearchFilterBar } from '../../components/data-table';
import { InvoiceModals } from './invoices/invoice-modals';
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
              mobilePrimary: true,
              render: (i) => (
                <div className="md:whitespace-nowrap">
                  <div className="font-semibold text-ocean-primary-strong break-words">
                    {i.invoiceCode}
                  </div>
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
                <div className="flex flex-wrap items-center justify-start md:justify-end gap-1.5">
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

      <InvoiceModals
        CreditCard={CreditCard}
        DataTable={DataTable}
        Edit2={Edit2}
        XCircle={XCircle}
        apartments={apartments}
        batchForm={batchForm}
        batchModal={batchModal}
        canCreate={canCreate}
        cancelModal={cancelModal}
        detailInvoice={detailInvoice}
        editForm={editForm}
        editInvoiceModal={editInvoiceModal}
        exporting={exporting}
        extractApiError={extractApiError}
        fees={fees}
        fileAdapter={fileAdapter}
        financeApi={financeApi}
        handleBatch={handleBatch}
        handleCancelInvoice={handleCancelInvoice}
        handleCreatePayment={handleCreatePayment}
        handleCreateSingle={handleCreateSingle}
        handleDownloadPdf={handleDownloadPdf}
        handleDownloadPng={handleDownloadPng}
        handleOpenPdf={handleOpenPdf}
        handleShareInvoice={handleShareInvoice}
        handleUpdateInvoice={handleUpdateInvoice}
        hasAnyRole={hasAnyRole}
        openEditInvoiceModal={openEditInvoiceModal}
        openPayModal={openPayModal}
        payForm={payForm}
        payModal={payModal}
        previewInvoice={previewInvoice}
        residentMode={residentMode}
        setBatchForm={setBatchForm}
        setBatchModal={setBatchModal}
        setCancelModal={setCancelModal}
        setDetailInvoice={setDetailInvoice}
        setEditForm={setEditForm}
        setEditInvoiceModal={setEditInvoiceModal}
        setPayForm={setPayForm}
        setPayModal={setPayModal}
        setPreviewInvoice={setPreviewInvoice}
        setSingleForm={setSingleForm}
        setSingleModal={setSingleModal}
        singleForm={singleForm}
        singleModal={singleModal}
        submitting={submitting}
        toast={toast}
      />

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
