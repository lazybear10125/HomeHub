import { useCallback, useEffect, useState } from 'react';
import {
  BellPlus,
  CheckCircle2,
  Eye,
  History,
  RefreshCw,
  Save,
  Send,
  Sparkles,
} from 'lucide-react';
import { financeApi } from '../../services/endpoints';
import { useToast } from '../../contexts/toast-context';
import {
  extractApiError,
  formatCurrency,
  formatDate,
  formatDateTime,
  INVOICE_STATUS_META,
} from '../../utils/formatters';
import { Badge, Button, Input, Select, Textarea } from '../ui';
import { Modal } from '../modal';
import { useMediaQuery } from '../../hooks/use-media-query';

const BATCH_STATUS_META = {
  DRAFT: { label: 'Bản nháp', variant: 'neutral' },
  REVIEWED: { label: 'Đã duyệt', variant: 'info' },
  SENT: { label: 'Đã gửi', variant: 'success' },
  FAILED: { label: 'Thất bại', variant: 'danger' },
};

const EMPTY_IDS = [];

export function FinanceNotificationModal({
  open,
  onClose,
  apartments = [],
  defaultMonth,
  defaultYear,
  initialInvoiceIds = EMPTY_IDS,
}) {
  const isDesktop = useMediaQuery('(min-width: 768px)');
  const toast = useToast();
  const now = new Date();
  const [activeTab, setActiveTab] = useState('compose');
  const [billingMonth, setBillingMonth] = useState(defaultMonth || now.getMonth() + 1);
  const [billingYear, setBillingYear] = useState(defaultYear || now.getFullYear());
  const [apartmentId, setApartmentId] = useState('');
  const [invoiceIds, setInvoiceIds] = useState(initialInvoiceIds);

  const [draftId, setDraftId] = useState(null);
  const [title, setTitle] = useState('');
  const [summary, setSummary] = useState('');
  const [description, setDescription] = useState('');
  const [paymentReminder, setPaymentReminder] = useState('');
  const [suggestedTone, setSuggestedTone] = useState('');
  const [recommendation, setRecommendation] = useState('');
  const [aiGenerated, setAiGenerated] = useState(false);
  const [aiModel, setAiModel] = useState('');
  const [fallbackReason, setFallbackReason] = useState('');
  const [analysisSummary, setAnalysisSummary] = useState(null);

  const [analyzing, setAnalyzing] = useState(false);
  const [previewing, setPreviewing] = useState(false);
  const [previewData, setPreviewData] = useState(null);
  const [savingDraft, setSavingDraft] = useState(false);
  const [confirmSendOpen, setConfirmSendOpen] = useState(false);
  const [sending, setSending] = useState(false);

  const [stats, setStats] = useState(null);
  const [batches, setBatches] = useState([]);
  const [loadingHistory, setLoadingHistory] = useState(false);

  useEffect(() => {
    if (!open) return;
    const current = new Date();
    setBillingMonth(defaultMonth || current.getMonth() + 1);
    setBillingYear(defaultYear || current.getFullYear());
    setInvoiceIds(initialInvoiceIds);
    setConfirmSendOpen(false);
    setPreviewData(null);
    // Only initialize modal fields when the modal opens
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open]);

  const loadHistory = useCallback(async () => {
    setLoadingHistory(true);
    try {
      const [statsRes, listRes] = await Promise.all([
        financeApi.financeNotificationStats(),
        financeApi.financeNotifications({ page: 0, size: 15 }),
      ]);
      setStats(statsRes);
      setBatches(listRes?.content || []);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setLoadingHistory(false);
    }
  }, [toast]);

  useEffect(() => {
    if (open && activeTab === 'history') {
      loadHistory();
    }
  }, [open, activeTab, loadHistory]);

  const buildPayload = (extra = {}) => ({
    draftId: draftId || undefined,
    billingMonth: Number(billingMonth),
    billingYear: Number(billingYear),
    apartmentId: apartmentId ? Number(apartmentId) : undefined,
    invoiceIds: invoiceIds?.length ? invoiceIds : undefined,
    title: title.trim(),
    summary: summary.trim(),
    description: description.trim(),
    paymentReminder: paymentReminder.trim() || undefined,
    suggestedTone: suggestedTone.trim() || undefined,
    recommendation: recommendation.trim() || undefined,
    aiGenerated,
    aiModel: aiModel || undefined,
    ...extra,
  });

  const validateContent = () => {
    if (!title.trim()) {
      toast.error('Vui lòng nhập tiêu đề thông báo');
      return false;
    }
    if (!summary.trim()) {
      toast.error('Vui lòng nhập nhận xét ngắn');
      return false;
    }
    if (!description.trim()) {
      toast.error('Vui lòng nhập mô tả chi tiết');
      return false;
    }
    return true;
  };

  const handleAnalyzeAi = async () => {
    setAnalyzing(true);
    setFallbackReason('');
    try {
      const res = await financeApi.aiAnalyzeNotification({
        billingMonth: Number(billingMonth),
        billingYear: Number(billingYear),
        apartmentId: apartmentId ? Number(apartmentId) : undefined,
        invoiceIds: invoiceIds?.length ? invoiceIds : undefined,
      });
      setTitle(res.title || '');
      setSummary(res.summary || '');
      setDescription(res.description || '');
      setPaymentReminder(res.paymentReminder || '');
      setSuggestedTone(res.suggestedTone || '');
      setRecommendation(res.recommendation || '');
      setAiGenerated(Boolean(res.aiGenerated));
      setAiModel(res.modelName || '');
      setFallbackReason(res.fallbackReason || '');
      setAnalysisSummary(res);
      setPreviewData(null);
      setConfirmSendOpen(false);
      if (res.aiGenerated) {
        toast.success('AI đã tạo nhận xét và nội dung thông báo');
      } else {
        toast.info('Đã tạo mẫu thông báo theo dữ liệu thực tế (chế độ dự phòng)');
      }
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setAnalyzing(false);
    }
  };

  const handlePreview = async () => {
    if (!validateContent()) return;
    setPreviewing(true);
    try {
      const res = await financeApi.previewFinanceNotification(buildPayload());
      setPreviewData(res);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setPreviewing(false);
    }
  };

  const handleSaveDraft = async () => {
    if (!validateContent()) return;
    setSavingDraft(true);
    try {
      const res = await financeApi.saveFinanceNotificationDraft(
        buildPayload({ markReviewed: false }),
      );
      setDraftId(res.id);
      toast.success('Đã lưu bản nháp thông báo tài chính');
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSavingDraft(false);
    }
  };

  const handleConfirmSend = async () => {
    if (!validateContent()) return;
    setSending(true);
    try {
      const res = await financeApi.sendFinanceNotification(buildPayload({ confirmed: true }));
      if (res.status === 'FAILED') {
        toast.error(res.failureReason || 'Gửi thông báo thất bại');
      } else {
        toast.success(`Đã gửi thông báo tới ${res.sentCount}/${res.totalRecipients} cư dân`);
        setDraftId(null);
        setConfirmSendOpen(false);
        setPreviewData(null);
        setActiveTab('history');
        loadHistory();
      }
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSending(false);
    }
  };

  const handleLoadDraft = (batch) => {
    setDraftId(batch.id);
    setBillingMonth(batch.billingMonth || now.getMonth() + 1);
    setBillingYear(batch.billingYear || now.getFullYear());
    setApartmentId(batch.apartmentId ? String(batch.apartmentId) : '');
    setInvoiceIds(batch.invoiceIds || []);
    setTitle(batch.title || '');
    setSummary(batch.summary || '');
    setDescription(batch.description || '');
    setPaymentReminder(batch.paymentReminder || '');
    setSuggestedTone(batch.suggestedTone || '');
    setRecommendation(batch.recommendation || '');
    setAiGenerated(Boolean(batch.aiGenerated));
    setAiModel(batch.aiModel || '');
    setPreviewData(null);
    setConfirmSendOpen(false);
    setActiveTab('compose');
  };

  return (
    <Modal
      open={open}
      onClose={onClose}
      title="Thông báo tài chính thông minh (AI)"
      maxWidth="max-w-4xl"
    >
      <div className="space-y-4">
        <div className="flex flex-wrap items-center gap-2 border-b border-ocean-border/15 pb-3">
          <Button
            variant={activeTab === 'compose' ? 'primary' : 'secondary'}
            onClick={() => setActiveTab('compose')}
          >
            <BellPlus className="h-4 w-4" /> Soạn & Gửi thông báo
          </Button>
          <Button
            variant={activeTab === 'history' ? 'primary' : 'secondary'}
            onClick={() => setActiveTab('history')}
          >
            <History className="h-4 w-4" /> Lịch sử & Thống kê gửi
          </Button>
        </div>

        {activeTab === 'compose' ? (
          <div className="space-y-4">
            <div className="grid grid-cols-1 sm:grid-cols-4 gap-3 rounded-lg bg-ocean-surface-muted/40 p-3 border border-ocean-border/15">
              <Input
                label="Tháng"
                type="number"
                min={1}
                max={12}
                value={billingMonth}
                onChange={(e) => setBillingMonth(e.target.value)}
              />
              <Input
                label="Năm"
                type="number"
                min={2020}
                max={2100}
                value={billingYear}
                onChange={(e) => setBillingYear(e.target.value)}
              />
              <Select
                label="Phạm vi căn hộ"
                value={apartmentId}
                onChange={(e) => {
                  setApartmentId(e.target.value);
                  setInvoiceIds([]);
                }}
              >
                <option value="">Tất cả căn hộ trong kỳ</option>
                {apartments.map((a) => (
                  <option key={a.id} value={a.id}>
                    {a.apartmentCode}
                  </option>
                ))}
              </Select>
              <div className="flex items-end">
                <Button
                  type="button"
                  onClick={handleAnalyzeAi}
                  disabled={analyzing}
                  className="w-full"
                >
                  {analyzing ? (
                    <>
                      <RefreshCw className="h-4 w-4 animate-spin" /> Đang phân tích...
                    </>
                  ) : title ? (
                    <>
                      <RefreshCw className="h-4 w-4" /> Tạo lại nội dung AI
                    </>
                  ) : (
                    <>
                      <Sparkles className="h-4 w-4" /> AI tạo nhận xét
                    </>
                  )}
                </Button>
              </div>
            </div>

            {fallbackReason && (
              <div className="rounded-lg border border-amber-300 bg-amber-50 px-3 py-2 text-xs text-amber-800">
                {fallbackReason}
              </div>
            )}

            {analysisSummary && (
              <div className="flex flex-wrap items-center gap-2 text-xs text-ocean-text/80 rounded-lg border border-ocean-primary/20 bg-ocean-primary/5 px-3 py-2">
                <Badge variant={aiGenerated ? 'primary' : 'info'}>
                  {aiGenerated ? `AI: ${aiModel || 'Gemini'}` : 'Mẫu tự động'}
                </Badge>
                <span>
                  Phạm vi: <strong>{analysisSummary.invoiceCount}</strong> hóa đơn /{' '}
                  <strong>{analysisSummary.apartmentCount}</strong> căn hộ
                </span>
                <span>·</span>
                <span>
                  Tổng: <strong>{formatCurrency(analysisSummary.totalAmount)}</strong>
                </span>
                <span>·</span>
                <span>
                  Còn nợ:{' '}
                  <strong className="text-red-600">
                    {formatCurrency(analysisSummary.remainingAmount)}
                  </strong>
                </span>
                {recommendation && (
                  <span className="w-full text-ocean-text/70 mt-1">
                    <strong>Đề xuất AI:</strong> {recommendation}
                  </span>
                )}
              </div>
            )}

            <div className="space-y-3">
              <Input
                label="Tiêu đề thông báo"
                value={title}
                onChange={(e) => setTitle(e.target.value)}
                placeholder="VD: Thông báo khoản phí dịch vụ tháng 12/2026"
              />
              <Textarea
                label="Nhận xét ngắn (hiển thị trong thông báo)"
                rows={2}
                value={summary}
                onChange={(e) => setSummary(e.target.value)}
                placeholder="Nhận xét tổng quan tình hình thanh toán của kỳ..."
              />
              <Textarea
                label="Mô tả chi tiết khoản phí"
                rows={4}
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                placeholder="Nội dung chi tiết gửi đến cư dân..."
              />
              <Input
                label="Nhắc thanh toán (nếu cần)"
                value={paymentReminder}
                onChange={(e) => setPaymentReminder(e.target.value)}
                placeholder="VD: Quý cư dân vui lòng hoàn tất thanh toán trước ngày hạn."
              />
            </div>

            {previewData && (
              <div className="rounded-lg border border-ocean-primary/30 bg-white p-4 space-y-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="font-semibold text-ocean-text flex items-center gap-2">
                    <Eye className="h-4 w-4 text-ocean-primary" /> Bản xem trước thông báo
                  </div>
                  <div className="text-xs text-ocean-text/70">
                    Dự kiến gửi <strong>{previewData.estimatedRecipientCount}</strong> cư dân (
                    {previewData.apartmentCount} căn hộ · {previewData.invoiceCount} hóa đơn)
                  </div>
                </div>
                <div className="rounded-md bg-ocean-surface-muted/40 p-3 text-sm space-y-1.5">
                  <div className="font-semibold text-ocean-text">{previewData.title}</div>
                  <div className="text-ocean-text/85">{previewData.summary}</div>
                  <div className="whitespace-pre-line text-xs text-ocean-text/75">
                    {previewData.description}
                  </div>
                  {previewData.paymentReminder && (
                    <div className="text-xs font-medium text-amber-700 pt-1">
                      Lưu ý: {previewData.paymentReminder}
                    </div>
                  )}
                </div>
                {!isDesktop ? (
                  <div className="max-h-60 overflow-y-auto space-y-2">
                    {(previewData.invoices || []).slice(0, 10).map((inv) => {
                      const meta = INVOICE_STATUS_META[inv.status] || {
                        label: inv.status,
                        variant: 'neutral',
                      };
                      return (
                        <div
                          key={inv.id}
                          className="rounded-lg border border-ocean-border/15 bg-white p-2.5 text-xs space-y-1"
                        >
                          <div className="flex items-center justify-between gap-2">
                            <span className="font-semibold text-ocean-text">
                              {inv.apartmentCode} · {inv.invoiceCode}
                            </span>
                            <Badge variant={meta.variant}>{meta.label}</Badge>
                          </div>
                          <div className="flex items-center justify-between text-ocean-text/75">
                            <span>Hạn: {formatDate(inv.dueDate)}</span>
                            <strong className="text-ocean-text">
                              {formatCurrency(inv.remainingAmount)}
                            </strong>
                          </div>
                        </div>
                      );
                    })}
                  </div>
                ) : (
                  <div className="max-h-40 overflow-y-auto border border-ocean-border/15 rounded-md">
                    <table className="w-full text-xs">
                      <thead className="bg-ocean-surface-muted/60 text-ocean-text/70">
                        <tr>
                          <th className="px-2 py-1.5 text-left">Căn hộ</th>
                          <th className="px-2 py-1.5 text-left">Mã HĐ</th>
                          <th className="px-2 py-1.5 text-right">Còn nợ</th>
                          <th className="px-2 py-1.5 text-left">Hạn TT</th>
                          <th className="px-2 py-1.5 text-left">Trạng thái</th>
                        </tr>
                      </thead>
                      <tbody>
                        {(previewData.invoices || []).slice(0, 10).map((inv) => {
                          const meta = INVOICE_STATUS_META[inv.status] || {
                            label: inv.status,
                            variant: 'neutral',
                          };
                          return (
                            <tr key={inv.id} className="border-t border-ocean-border/10">
                              <td className="px-2 py-1.5 font-medium">{inv.apartmentCode}</td>
                              <td className="px-2 py-1.5">{inv.invoiceCode}</td>
                              <td className="px-2 py-1.5 text-right">
                                {formatCurrency(inv.remainingAmount)}
                              </td>
                              <td className="px-2 py-1.5">{formatDate(inv.dueDate)}</td>
                              <td className="px-2 py-1.5">
                                <Badge variant={meta.variant}>{meta.label}</Badge>
                              </td>
                            </tr>
                          );
                        })}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            )}

            {confirmSendOpen && (
              <div className="rounded-lg border border-emerald-300 bg-emerald-50 p-3 flex flex-wrap items-center justify-between gap-3">
                <div className="text-sm text-emerald-900">
                  Xác nhận gửi thông báo tài chính này tới cư dân thuộc phạm vi đã chọn?
                </div>
                <div className="flex items-center gap-2">
                  <Button
                    variant="secondary"
                    onClick={() => setConfirmSendOpen(false)}
                    disabled={sending}
                  >
                    Hủy
                  </Button>
                  <Button onClick={handleConfirmSend} disabled={sending}>
                    <CheckCircle2 className="h-4 w-4" />{' '}
                    {sending ? 'Đang gửi...' : 'Xác nhận gửi ngay'}
                  </Button>
                </div>
              </div>
            )}

            <div className="flex flex-wrap items-center justify-end gap-2 pt-2 border-t border-ocean-border/15">
              <Button
                type="button"
                variant="secondary"
                onClick={handlePreview}
                disabled={previewing}
              >
                <Eye className="h-4 w-4" /> {previewing ? 'Đang tải...' : 'Xem trước'}
              </Button>
              <Button
                type="button"
                variant="secondary"
                onClick={handleSaveDraft}
                disabled={savingDraft}
              >
                <Save className="h-4 w-4" /> {savingDraft ? 'Đang lưu...' : 'Lưu nháp'}
              </Button>
              <Button
                type="button"
                onClick={() => validateContent() && setConfirmSendOpen(true)}
                disabled={sending}
              >
                <Send className="h-4 w-4" /> Gửi thông báo
              </Button>
            </div>
          </div>
        ) : (
          <div className="space-y-4">
            {stats && (
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                <div className="rounded-lg border border-ocean-border/15 p-3">
                  <div className="text-xs text-ocean-text/60">Đợt thông báo đã gửi</div>
                  <div className="text-xl font-semibold text-ocean-text mt-1">
                    {stats.totalSentBatches}
                  </div>
                </div>
                <div className="rounded-lg border border-ocean-border/15 p-3">
                  <div className="text-xs text-ocean-text/60">Cư dân đã nhận</div>
                  <div className="text-xl font-semibold text-ocean-primary mt-1">
                    {stats.totalResidentsReceived}
                  </div>
                </div>
                <div className="rounded-lg border border-ocean-border/15 p-3">
                  <div className="text-xs text-ocean-text/60">Đã đọc / Chưa đọc</div>
                  <div className="text-xl font-semibold text-emerald-600 mt-1">
                    {stats.readCount}{' '}
                    <span className="text-sm text-ocean-text/50">/ {stats.unreadCount}</span>
                  </div>
                </div>
                <div className="rounded-lg border border-ocean-border/15 p-3">
                  <div className="text-xs text-ocean-text/60">Gửi thất bại</div>
                  <div className="text-xl font-semibold text-red-600 mt-1">
                    {stats.failedDeliveries}
                  </div>
                </div>
              </div>
            )}

            {loadingHistory ? (
              <div className="text-sm text-ocean-text/60 py-6 text-center">Đang tải lịch sử...</div>
            ) : batches.length === 0 ? (
              <div className="text-sm text-ocean-text/60 py-6 text-center">
                Chưa có thông báo tài chính nào.
              </div>
            ) : (
              <div className="space-y-2 max-h-96 overflow-y-auto">
                {batches.map((b) => {
                  const meta = BATCH_STATUS_META[b.status] || {
                    label: b.status,
                    variant: 'neutral',
                  };
                  return (
                    <div
                      key={b.id}
                      className="rounded-lg border border-ocean-border/15 p-3 flex flex-wrap items-center justify-between gap-3"
                    >
                      <div className="space-y-1 min-w-0 flex-1">
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="font-semibold text-sm text-ocean-text truncate">
                            {b.title}
                          </span>
                          <Badge variant={meta.variant}>{meta.label}</Badge>
                          {b.aiGenerated && <Badge variant="primary">AI</Badge>}
                        </div>
                        <div className="text-xs text-ocean-text/70 line-clamp-2">{b.summary}</div>
                        <div className="text-xs text-ocean-text/55">
                          Kỳ {b.billingMonth}/{b.billingYear} · Gửi {b.sentCount}/
                          {b.totalRecipients} cư dân · {formatDateTime(b.sentAt || b.createdAt)}
                        </div>
                      </div>
                      {b.status !== 'SENT' && (
                        <Button variant="secondary" size="sm" onClick={() => handleLoadDraft(b)}>
                          Mở sửa
                        </Button>
                      )}
                    </div>
                  );
                })}
              </div>
            )}
          </div>
        )}
      </div>
    </Modal>
  );
}
