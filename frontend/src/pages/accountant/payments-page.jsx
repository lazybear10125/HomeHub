import { useEffect, useState } from "react";
import { Check, Download, Landmark, X } from "lucide-react";
import { financeApi } from "../../services/endpoints";
import { useAuth } from "../../contexts/auth-context";
import { useToast } from "../../contexts/toast-context";
import { useDebounce } from "../../hooks/use-debounce";
import {
  DEFAULT_QR_TEMPLATE_URL,
  extractApiError,
  formatCurrency,
  formatDateTime,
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
      const url = window.URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = `phieu-thu-${code || id}.pdf`;
      a.click();
      window.URL.revokeObjectURL(url);
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const handleSaveBank = async (e) => {
    e.preventDefault();
    const payload = {
      ...bankForm,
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
          data={items}
          loading={loading}
          error={error}
          onRetry={() => load(page)}
          columns={[
            {
              key: "paymentCode",
              title: "Mã GD",
              render: (p) => (
                <span className="font-semibold">{p.paymentCode}</span>
              ),
            },
            { key: "invoiceCode", title: "Hóa đơn" },
            { key: "apartmentCode", title: "Căn hộ" },
            { key: "paymentMethod", title: "Phương thức" },
            {
              key: "amount",
              title: "Số tiền",
              render: (p) => <strong>{formatCurrency(p.amount)}</strong>,
            },
            {
              key: "transactionReference",
              title: "Mã tham chiếu",
              render: (p) => p.transactionReference || "—",
            },
            {
              key: "proofImageUrl",
              title: "Chứng từ",
              render: (p) =>
                p.proofImageUrl ? (
                  <Button
                    size="sm"
                    variant="ghost"
                    onClick={() =>
                      setPreviewUrl(resolveMediaUrl(p.proofImageUrl))
                    }
                  >
                    Xem ảnh
                  </Button>
                ) : (
                  "—"
                ),
            },
            {
              key: "status",
              title: "Trạng thái",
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
              render: (p) => formatDateTime(p.paidAt),
            },
            {
              key: "actions",
              title: "Thao tác",
              render: (p) => (
                <div className="flex flex-wrap gap-1">
                  {canConfirm && p.status === "PENDING" && (
                    <>
                      <Button
                        size="sm"
                        variant="success"
                        onClick={() => handleConfirm(p.id)}
                      >
                        <Check className="h-3.5 w-3.5" /> Duyệt
                      </Button>
                      <Button
                        size="sm"
                        variant="danger"
                        onClick={() => setRejectTarget(p)}
                      >
                        <X className="h-3.5 w-3.5" /> Từ chối
                      </Button>
                    </>
                  )}
                  {p.status === "CONFIRMED" && (
                    <Button
                      size="sm"
                      variant="secondary"
                      onClick={() => handleDownloadReceipt(p.id, p.paymentCode)}
                    >
                      <Download className="h-3.5 w-3.5" /> Phiếu thu PDF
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
          <div className="grid grid-cols-2 gap-3">
            <Input
              label="Tên ngân hàng"
              required
              value={bankForm.bankName}
              onChange={(e) =>
                setBankForm({ ...bankForm, bankName: e.target.value })
              }
            />
            <Input
              label="Mã ngân hàng (VCB, TCB...)"
              required
              value={bankForm.bankCode}
              onChange={(e) =>
                setBankForm({ ...bankForm, bankCode: e.target.value })
              }
            />
          </div>
          <Input
            label="Số tài khoản"
            required
            value={bankForm.accountNumber}
            onChange={(e) =>
              setBankForm({ ...bankForm, accountNumber: e.target.value })
            }
          />
          <Input
            label="Chủ tài khoản"
            required
            value={bankForm.accountHolder}
            onChange={(e) =>
              setBankForm({ ...bankForm, accountHolder: e.target.value })
            }
          />
          <div className="rounded-lg border border-ocean-border/15 bg-ocean-surface/60 p-3 flex flex-col sm:flex-row items-center gap-4">
            <img
              src={resolveQrTemplateUrl(DEFAULT_QR_TEMPLATE_URL)}
              alt="Ảnh QR thanh toán mặc định"
              className="w-32 h-32 rounded-lg border border-ocean-border/20 bg-white object-contain p-1 shrink-0"
            />
            <div className="text-xs text-ocean-text/75 space-y-1">
              <div className="font-semibold text-ocean-text">Ảnh QR thanh toán mặc định</div>
              <p>Hệ thống tự động sử dụng ảnh QR mặc định (<code className="font-mono">{DEFAULT_QR_TEMPLATE_URL}</code>) khi hiển thị hướng dẫn chuyển khoản trên hóa đơn.</p>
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
