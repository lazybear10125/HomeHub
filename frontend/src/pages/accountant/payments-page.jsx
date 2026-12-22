import { useEffect, useState } from "react";
import { Check, Download, Landmark, X } from "lucide-react";
import { financeApi } from "../../services/endpoints";
import { useAuth } from "../../contexts/auth-context";
import { useToast } from "../../contexts/toast-context";
import { useDebounce } from "../../hooks/use-debounce";
import { fileAdapter } from "../../platform";
import {
  DEFAULT_QR_TEMPLATE_URL,
  extractApiError,
  formatCurrency,
  formatDateTime,
  PAYMENT_METHOD_LABELS,
  PAYMENT_STATUS_META,
  resolveMediaUrl,
  resolveQrTemplateUrl,
} from "../../utils/formatters";
import {
  Badge,
  Button,
  Card,
  Input,
  Select,
  Textarea,
} from "../../components/ui";
import {
  DataTable,
  Pagination,
  SearchFilterBar,
} from "../../components/data-table";
import { ImagePreviewModal, Modal } from "../../components/modal";

export function PaymentsPage() {
  const toast = useToast();
  const { hasAnyRole } = useAuth();
  const canConfirm = hasAnyRole(["ADMIN", "ACCOUNTANT"]);

  const [items, setItems] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [keyword, setKeyword] = useState("");
  const [statusFilter, setStatusFilter] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const [rejectTarget, setRejectTarget] = useState(null);
  const [rejectReason, setRejectReason] = useState("");
  const [previewUrl, setPreviewUrl] = useState(null);

  const [bankModal, setBankModal] = useState(false);
  const [accounts, setAccounts] = useState([]);
  const [bankForm, setBankForm] = useState({
    bankName: "",
    bankCode: "",
    accountNumber: "",
    accountHolder: "",
    qrTemplateUrl: DEFAULT_QR_TEMPLATE_URL,
  });

  const debouncedKeyword = useDebounce(keyword);

  const load = async (targetPage = page) => {
    setLoading(true);
    setError("");
    try {
      const [res, accs] = await Promise.all([
        financeApi.payments({
          keyword: debouncedKeyword || undefined,
          status: statusFilter || undefined,
          page: targetPage,
          size: 10,
        }),
        financeApi.paymentAccounts(),
      ]);
      setItems(res.content || []);
      setPage(res.page);
      setTotalPages(res.totalPages);
      setTotalElements(res.totalElements);
      setAccounts(accs || []);
      if (accs?.length) {
        setBankForm({
          ...accs[0],
          qrTemplateUrl: accs[0].qrTemplateUrl?.trim() || DEFAULT_QR_TEMPLATE_URL,
        });
      } else {
        setBankForm({
          bankName: "",
          bankCode: "",
          accountNumber: "",
          accountHolder: "",
          qrTemplateUrl: DEFAULT_QR_TEMPLATE_URL,
        });
      }
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load(0);
  }, [debouncedKeyword, statusFilter]);

  const handleConfirm = async (id) => {
    try {
      await financeApi.confirmPayment(id);
      toast.success("Đã xác nhận thanh toán");
      load(page);
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const handleReject = async (e) => {
    e.preventDefault();
    try {
      await financeApi.rejectPayment(rejectTarget.id, rejectReason);
      toast.success("Đã từ chối thanh toán");
      setRejectTarget(null);
      setRejectReason("");
      load(page);
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const handleDownloadReceipt = async (id, code) => {
    try {
      const blob = await financeApi.downloadPaymentReceiptPdf(id);
      const result = await fileAdapter.downloadBlobFile({
        blob,
        fileName: `phieu-thu-${code || id}.pdf`,
        contentType: "application/pdf",
        openPrompt: fileAdapter.isNativeFileHandler(),
      });
      if (result.mode === "native" && result.savedToDocuments) {
        toast.success(`Đã lưu phiếu thu vào ${result.savedLocation}`);
      }
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const handleSaveBank = async (e) => {
    e.preventDefault();
    const payload = {
      ...bankForm,
      bankName: (bankForm.bankName || "").trim() || "Ngân hàng",
      bankCode: (bankForm.bankCode || "").trim() || "BANK",
      accountHolder: (bankForm.accountHolder || "").trim() || "HOMEHUB",
      accountNumber: (bankForm.accountNumber || "").trim(),
      qrTemplateUrl: DEFAULT_QR_TEMPLATE_URL,
    };
    try {
      if (bankForm.id) {
        await financeApi.updatePaymentAccount(bankForm.id, payload);
      } else {
        await financeApi.createPaymentAccount(payload);
      }
      toast.success("Đã lưu tài khoản nhận tiền");
      setBankModal(false);
      load(page);
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">
            Quản lý thanh toán & Đối soát
          </h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Kiểm tra giao dịch chuyển khoản, ghi nhận tiền mặt và xác nhận công
            nợ
          </p>
        </div>
        {canConfirm && (
          <Button variant="secondary" onClick={() => setBankModal(true)}>
            <Landmark className="h-4 w-4" /> Cấu hình tài khoản nhận tiền
          </Button>
        )}
      </div>

      <Card>
        <SearchFilterBar
          searchValue={keyword}
          onSearchChange={setKeyword}
          searchPlaceholder="Tìm mã GD, mã hóa đơn, căn hộ..."
        >
          <Select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="w-44"
          >
            <option value="">Mọi trạng thái</option>
            <option value="PENDING">Chờ xác nhận</option>
            <option value="CONFIRMED">Đã xác nhận</option>
            <option value="REJECTED">Bị từ chối</option>
          </Select>
        </SearchFilterBar>

        <DataTable
          compact
          data={items}
          loading={loading}
          error={error}
          onRetry={() => load(page)}
          columns={[
            {
              key: "paymentCode",
              title: "Giao dịch",
              render: (p) => (
                <div className="min-w-0 max-w-[150px]">
                  <div className="font-semibold text-ocean-text whitespace-nowrap">
                    {p.paymentCode}
                  </div>
                  <div
                    className="text-xs text-ocean-text/55 truncate"
                    title={p.transactionReference || ""}
                  >
                    {p.transactionReference || "—"}
                  </div>
                </div>
              ),
            },
            {
              key: "invoiceCode",
              title: "Hóa đơn",
              render: (p) => (
                <div className="whitespace-nowrap">
                  <div className="font-medium text-ocean-text">{p.invoiceCode}</div>
                  <div className="text-xs text-ocean-text/60">Căn hộ {p.apartmentCode}</div>
                </div>
              ),
            },
            {
              key: "paymentMethod",
              title: "Phương thức",
              tdClassName: "whitespace-nowrap",
              render: (p) => (
                <div>
                  <div>{PAYMENT_METHOD_LABELS[p.paymentMethod] || p.paymentMethod}</div>
                  {p.proofImageUrl && (
                    <button
                      type="button"
                      onClick={() => setPreviewUrl(resolveMediaUrl(p.proofImageUrl))}
                      className="text-xs text-ocean-primary hover:underline mt-0.5"
                    >
                      Xem chứng từ
                    </button>
                  )}
                </div>
              ),
            },
            {
              key: "amount",
              title: "Số tiền",
              className: "whitespace-nowrap",
              tdClassName: "whitespace-nowrap",
              render: (p) => <strong>{formatCurrency(p.amount)}</strong>,
            },
            {
              key: "status",
              title: "Trạng thái",
              className: "whitespace-nowrap",
              tdClassName: "whitespace-nowrap",
              render: (p) => {
                const m = PAYMENT_STATUS_META[p.status] || {
                  label: p.status,
                  variant: "neutral",
                };
                return <Badge variant={m.variant}>{m.label}</Badge>;
              },
            },
            {
              key: "paidAt",
              title: "Thời gian",
              className: "whitespace-nowrap",
              tdClassName: "whitespace-nowrap text-xs text-ocean-text/75",
              render: (p) => formatDateTime(p.paidAt),
            },
            {
              key: "actions",
              title: "Thao tác",
              className: "text-right whitespace-nowrap",
              tdClassName: "whitespace-nowrap",
              render: (p) => (
                <div className="flex items-center justify-end gap-1">
                  {canConfirm && p.status === "PENDING" && (
                    <>
                      <Button
                        size="sm"
                        variant="success"
                        className="!px-2 !gap-1"
                        onClick={() => handleConfirm(p.id)}
                      >
                        <Check className="h-3.5 w-3.5 shrink-0" /> Duyệt
                      </Button>
                      <Button
                        size="sm"
                        variant="danger"
                        className="!px-2 !gap-1"
                        onClick={() => setRejectTarget(p)}
                      >
                        <X className="h-3.5 w-3.5 shrink-0" /> Từ chối
                      </Button>
                    </>
                  )}
                  {p.status === "CONFIRMED" && (
                    <Button
                      size="sm"
                      variant="secondary"
                      className="!px-2 !gap-1"
                      onClick={() => handleDownloadReceipt(p.id, p.paymentCode)}
                    >
                      <Download className="h-3.5 w-3.5 shrink-0" /> Phiếu thu PDF
                    </Button>
                  )}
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
        open={Boolean(rejectTarget)}
        onClose={() => setRejectTarget(null)}
        title="Từ chối thanh toán"
      >
        <form onSubmit={handleReject} className="space-y-4">
          <Textarea
            label="Lý do từ chối"
            required
            value={rejectReason}
            onChange={(e) => setRejectReason(e.target.value)}
          />
          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setRejectTarget(null)}>
              Hủy
            </Button>
            <Button type="submit" variant="danger">
              Từ chối
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={bankModal}
        onClose={() => setBankModal(false)}
        title="Tài khoản ngân hàng nhận tiền"
      >
        <form onSubmit={handleSaveBank} className="space-y-4">
          <Input
            label="Số tài khoản (STK)"
            required
            placeholder="Nhập số tài khoản nhận tiền"
            value={bankForm.accountNumber}
            onChange={(e) =>
              setBankForm({ ...bankForm, accountNumber: e.target.value })
            }
          />
          <div className="rounded-lg border border-ocean-border/15 bg-ocean-surface/60 p-4 flex flex-col items-center gap-2 text-center">
            <img
              src={resolveQrTemplateUrl(DEFAULT_QR_TEMPLATE_URL)}
              alt="Mã QR thanh toán mặc định"
              className="w-40 h-40 rounded-lg border border-ocean-border/20 bg-white object-contain p-1"
            />
            <div className="text-xs font-medium text-ocean-text/80">
              Mã QR thanh toán mặc định
            </div>
          </div>
          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setBankModal(false)}>
              Hủy
            </Button>
            <Button type="submit">Lưu cấu hình</Button>
          </div>
        </form>
      </Modal>

      <ImagePreviewModal
        imageUrl={previewUrl}
        onClose={() => setPreviewUrl(null)}
      />
    </div>
  );
}
