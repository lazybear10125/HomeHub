import { Download, Eye, Image as ImageIcon, Printer, Share2 } from "lucide-react";
import {
  buildPaymentQrUrl,
  formatCurrency,
  formatDate,
  formatDateTime,
  INVOICE_STATUS_META,
  resolveMediaUrl,
} from "../utils/formatters";
import { isNativePlatform } from "../platform";
import { Button, Badge } from "./ui";

export function InvoicePrintPreview({
  invoice,
  onPrint,
  onOpenPdf,
  onDownloadPdf,
  onDownloadPng,
  onShare,
  exporting = false,
}) {
  if (!invoice) return null;

  const isNative = isNativePlatform();
  const statusMeta = INVOICE_STATUS_META[invoice.status] || {
    label: invoice.status,
    variant: "neutral",
  };
  const items = invoice.items || [];
  const qrSrc =
    invoice.paymentAccount &&
    invoice.remainingAmount > 0 &&
    invoice.status !== "CANCELLED"
      ? buildPaymentQrUrl(
          invoice.paymentAccount.qrTemplateUrl,
          invoice.remainingAmount,
          invoice.transferContent || invoice.invoiceCode,
        )
      : null;

  return (
    <div className="space-y-4">
      <div className="print-hidden flex flex-wrap items-center justify-between gap-2 pb-3 border-b border-ocean-border/15">
        <span className="text-xs text-ocean-text/65">
          Khổ A4 chuẩn · Tên file: HOADON_
          {invoice.invoiceCode}_{invoice.apartmentCode}
        </span>
        <div className="flex flex-wrap gap-2">
          {isNative && onOpenPdf ? (
            <Button
              size="sm"
              variant="secondary"
              loading={exporting}
              onClick={onOpenPdf}
            >
              <Eye className="h-3.5 w-3.5" /> Xem PDF
            </Button>
          ) : (
            <Button size="sm" variant="secondary" onClick={onPrint}>
              <Printer className="h-3.5 w-3.5" /> In hóa đơn (A4)
            </Button>
          )}
          <Button
            size="sm"
            variant="secondary"
            loading={exporting}
            onClick={onDownloadPdf}
          >
            <Download className="h-3.5 w-3.5" /> Tải PDF
          </Button>
          <Button
            size="sm"
            variant="secondary"
            loading={exporting}
            onClick={onDownloadPng}
          >
            <ImageIcon className="h-3.5 w-3.5" /> Tải PNG
          </Button>
          <Button
            size="sm"
            variant="primary"
            loading={exporting}
            onClick={onShare}
          >
            <Share2 className="h-3.5 w-3.5" /> Chia sẻ
          </Button>
        </div>
      </div>

      <div className="invoice-print-wrapper bg-white border border-ocean-border/20 rounded-xl p-6 sm:p-8 text-sm text-ocean-text shadow-sm">
        {/* Top Management Header + Prominent Code */}
        <div className="flex flex-col sm:flex-row justify-between gap-4 pb-5 border-b-2 border-ocean-primary/30">
          <div className="flex items-start gap-3">
            {invoice.buildingLogoUrl && (
              <img
                src={resolveMediaUrl(invoice.buildingLogoUrl)}
                alt="Logo tòa nhà"
                className="h-12 w-12 rounded-lg object-contain border border-ocean-border/15 bg-white shrink-0"
              />
            )}
            <div className="space-y-0.5">
              <div className="text-base font-bold text-ocean-primary-strong">
                {invoice.buildingName || "HomeHub BuildingCare"}
              </div>
              {invoice.buildingAddress && (
                <div className="text-xs text-ocean-text/70">
                  Địa chỉ: {invoice.buildingAddress}
                </div>
              )}
              {invoice.buildingPhone && (
                <div className="text-xs text-ocean-text/70">
                  Hotline BQL: {invoice.buildingPhone}
                </div>
              )}
            </div>
          </div>

          <div className="rounded-lg border border-ocean-primary/35 bg-ocean-surface/70 px-4 py-2.5 text-right shrink-0">
            <div className="text-xs text-ocean-text/65 uppercase tracking-wide">
              Mã hóa đơn
            </div>
            <div className="text-base font-bold text-ocean-primary-strong">
              {invoice.invoiceCode}
            </div>
            <div className="text-xs mt-0.5">
              Kỳ thanh toán:{" "}
              <strong>
                {invoice.billingMonth}/{invoice.billingYear}
              </strong>
            </div>
            <div className="mt-1">
              <Badge variant={statusMeta.variant}>{statusMeta.label}</Badge>
            </div>
          </div>
        </div>

        <h2 className="text-center text-lg font-bold tracking-wide text-ocean-primary-strong my-5">
          HÓA ĐƠN DỊCH VỤ CHUNG CƯ
        </h2>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 mb-5 rounded-lg border border-ocean-border/15 p-4 bg-slate-50/60">
          <div className="space-y-1">
            <div>
              Căn hộ: <strong>{invoice.apartmentCode}</strong>
              {invoice.apartmentNumber
                ? ` (Phòng ${invoice.apartmentNumber})`
                : ""}
            </div>
            <div>
              Tầng:{" "}
              <strong>
                {invoice.floorName ||
                  (invoice.floorNumber != null
                    ? `Tầng ${invoice.floorNumber}`
                    : "—")}
              </strong>
            </div>
            <div>
              Người chịu trách nhiệm TT:{" "}
              <strong>{invoice.payerName || "Chủ hộ / Cư dân"}</strong>
              {invoice.payerPhone ? ` · ${invoice.payerPhone}` : ""}
            </div>
          </div>
          <div className="space-y-1 sm:text-right">
            <div>
              Ngày lập hóa đơn:{" "}
              <strong>{formatDateTime(invoice.createdAt)}</strong>
            </div>
            <div>
              Hạn thanh toán:{" "}
              <strong className="text-ocean-primary-strong">
                {formatDate(invoice.dueDate)}
              </strong>
            </div>
            <div>
              Người lập phiếu:{" "}
              <strong>{invoice.createdByName || "Ban quản lý"}</strong>
            </div>
          </div>
        </div>

        {/* Fee Items Table */}
        <div className="overflow-x-auto mb-5">
          <table className="invoice-print-table w-full border-collapse text-sm">
            <thead>
              <tr className="bg-ocean-primary-strong text-white text-xs uppercase">
                <th className="border border-ocean-border/20 px-2.5 py-2 text-center w-12">
                  STT
                </th>
                <th className="border border-ocean-border/20 px-3 py-2 text-left">
                  Khoản phí / Chỉ số
                </th>
                <th className="border border-ocean-border/20 px-2.5 py-2 text-center w-24">
                  ĐVT
                </th>
                <th className="border border-ocean-border/20 px-2.5 py-2 text-right w-20">
                  SL
                </th>
                <th className="border border-ocean-border/20 px-3 py-2 text-right w-28">
                  Đơn giá
                </th>
                <th className="border border-ocean-border/20 px-3 py-2 text-right w-32">
                  Thành tiền
                </th>
              </tr>
            </thead>
            <tbody>
              {items.map((item, idx) => (
                <tr
                  key={item.id || idx}
                  className={idx % 2 === 1 ? "bg-slate-50/70" : "bg-white"}
                >
                  <td className="border border-ocean-border/15 px-2.5 py-2 text-center">
                    {idx + 1}
                  </td>
                  <td className="border border-ocean-border/15 px-3 py-2">
                    <div className="font-medium text-ocean-text">
                      {item.feeName}
                    </div>
                    {item.note && (
                      <div className="text-xs text-ocean-text/60">
                        {item.note}
                      </div>
                    )}
                  </td>
                  <td className="border border-ocean-border/15 px-2.5 py-2 text-center">
                    {item.unit}
                  </td>
                  <td className="border border-ocean-border/15 px-2.5 py-2 text-right">
                    {item.quantity}
                  </td>
                  <td className="border border-ocean-border/15 px-3 py-2 text-right">
                    {formatCurrency(item.unitPrice)}
                  </td>
                  <td className="border border-ocean-border/15 px-3 py-2 text-right font-semibold">
                    {formatCurrency(item.amount)}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>

        {/* Summary & Note */}
        <div className="invoice-print-keep flex flex-col sm:flex-row justify-between gap-4 mb-5">
          <div className="text-xs text-ocean-text/75 space-y-1 max-w-md">
            {invoice.note && (
              <>
                <div className="font-semibold text-ocean-text">Ghi chú:</div>
                <p className="whitespace-pre-line">{invoice.note}</p>
              </>
            )}
          </div>
          <div className="w-full sm:w-80 rounded-lg border border-ocean-primary/30 bg-ocean-surface/60 p-3.5 space-y-1.5">
            <div className="flex justify-between">
              <span>Tổng cộng:</span>
              <strong>{formatCurrency(invoice.totalAmount)}</strong>
            </div>
            <div className="flex justify-between">
              <span>Đã thanh toán:</span>
              <span className="font-medium text-semantic-success">
                {formatCurrency(invoice.paidAmount)}
              </span>
            </div>
            <div className="flex justify-between pt-1.5 border-t border-ocean-border/15 text-base font-bold text-ocean-primary-strong">
              <span>Còn phải thu:</span>
              <span
                className={
                  invoice.remainingAmount > 0
                    ? "text-semantic-danger"
                    : "text-semantic-success"
                }
              >
                {formatCurrency(invoice.remainingAmount)}
              </span>
            </div>
          </div>
        </div>

        {/* Payment Instructions */}
        {invoice.paymentAccount &&
          invoice.remainingAmount > 0 &&
          invoice.status !== "CANCELLED" && (
            <div className="invoice-print-keep rounded-lg border border-ocean-primary/35 bg-slate-50/70 p-4 mb-6 flex flex-col sm:flex-row items-center justify-between gap-4">
              <div className="space-y-1 text-xs sm:text-sm">
                <div className="font-bold text-ocean-primary-strong">
                  THÔNG TIN CHUYỂN KHOẢN
                </div>
                <div>
                  Số tài khoản (STK):{" "}
                  <strong className="text-base">
                    {invoice.paymentAccount.accountNumber}
                  </strong>
                </div>
              </div>
              {qrSrc && (
                <img
                  src={qrSrc}
                  alt="QR thanh toán"
                  className="h-28 w-28 rounded-lg border border-ocean-primary/25 bg-white object-contain shrink-0"
                />
              )}
            </div>
          )}

        {/* Signatures & Footer */}
        <div className="invoice-print-keep grid grid-cols-2 gap-6 pt-2 text-center text-xs text-ocean-text/70">
          <div>
            <div className="font-semibold text-ocean-text">
              ĐẠI DIỆN CƯ DÂN / NGƯỜI NỘP
            </div>
            <div className="italic">(Ký, ghi rõ họ tên)</div>
            <div className="h-14" />
          </div>
          <div>
            <div className="font-semibold text-ocean-text">
              BAN QUẢN LÝ / KẾ TOÁN
            </div>
            <div className="italic">(Ký, đóng dấu xác nhận)</div>
            <div className="h-14" />
          </div>
        </div>
      </div>
    </div>
  );
}
