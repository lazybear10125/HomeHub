package com.buildingcare.service;

import com.buildingcare.dto.finance.FinanceDtos;
import com.buildingcare.entity.enums.InvoiceStatus;
import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfTemplate;
import com.lowagie.text.pdf.PdfWriter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.Normalizer;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Generates A4 UTF-8 Vietnamese PDF documents (%PDF-1.4 via OpenPDF) and high-resolution PNG exports
 * using bundled NotoSans TrueType fonts for HomeHub invoices and payment receipts.
 */
@Slf4j
@Service
public class PdfDocumentService {

    private static final Color BRAND_TEAL = new Color(0, 125, 156);
    private static final Color BRAND_DARK = new Color(22, 78, 99);
    private static final Color SURFACE_TINT = new Color(240, 251, 253);
    private static final Color BORDER_GRAY = new Color(203, 213, 225);
    private static final Color TEXT_MAIN = new Color(13, 17, 23);
    private static final Color TEXT_MUTED = new Color(71, 85, 105);

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private volatile byte[] regularFontBytes;
    private volatile byte[] boldFontBytes;

    private byte[] loadFontBytes(boolean bold) {
        try {
            if (bold) {
                if (boldFontBytes == null) {
                    boldFontBytes = new ClassPathResource("fonts/NotoSans-Bold.ttf").getContentAsByteArray();
                }
                return boldFontBytes;
            }
            if (regularFontBytes == null) {
                regularFontBytes = new ClassPathResource("fonts/NotoSans-Regular.ttf").getContentAsByteArray();
            }
            return regularFontBytes;
        } catch (IOException ex) {
            throw new IllegalStateException("Không thể nạp font NotoSans nhúng", ex);
        }
    }

    private BaseFont createPdfBaseFont(boolean bold) {
        try {
            String name = bold ? "NotoSans-Bold.ttf" : "NotoSans-Regular.ttf";
            return BaseFont.createFont(
                    name,
                    BaseFont.IDENTITY_H,
                    BaseFont.EMBEDDED,
                    BaseFont.CACHED,
                    loadFontBytes(bold),
                    null
            );
        } catch (Exception ex) {
            throw new IllegalStateException("Không thể khởi tạo PDF TrueType font", ex);
        }
    }

    private java.awt.Font createAwtFont(boolean bold, float size) {
        try (ByteArrayInputStream in = new ByteArrayInputStream(loadFontBytes(bold))) {
            return java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, in).deriveFont(size);
        } catch (Exception ex) {
            return new java.awt.Font(java.awt.Font.SANS_SERIF, bold ? java.awt.Font.BOLD : java.awt.Font.PLAIN, Math.round(size));
        }
    }

    public byte[] renderInvoicePdf(FinanceDtos.InvoiceResponse dto) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 34, 34, 30, 48);
        try {
            PdfWriter writer = PdfWriter.getInstance(doc, out);
            writer.setPdfVersion(PdfWriter.VERSION_1_4);

            BaseFont bfReg = createPdfBaseFont(false);
            BaseFont bfBold = createPdfBaseFont(true);
            writer.setPageEvent(new InvoicePageFooter(bfReg, "HomeHub · Hóa đơn " + safe(dto.getInvoiceCode())));

            doc.open();

            Font fTitle = new Font(bfBold, 17, Font.NORMAL, BRAND_DARK);
            Font fH2 = new Font(bfBold, 11, Font.NORMAL, BRAND_DARK);
            Font fBold = new Font(bfBold, 9.5f, Font.NORMAL, TEXT_MAIN);
            Font fReg = new Font(bfReg, 9.5f, Font.NORMAL, TEXT_MAIN);
            Font fSmall = new Font(bfReg, 8.5f, Font.NORMAL, TEXT_MUTED);
            Font fWhiteBold = new Font(bfBold, 9.5f, Font.NORMAL, Color.WHITE);

            // Header Management Block + Invoice Number
            PdfPTable header = new PdfPTable(new float[]{62f, 38f});
            header.setWidthPercentage(100);
            header.setSpacingAfter(10f);

            PdfPCell mgmtCell = new PdfPCell();
            mgmtCell.setBorder(Rectangle.NO_BORDER);
            mgmtCell.setPaddingBottom(4f);
            mgmtCell.addElement(new Paragraph(safeOr(dto.getBuildingName(), "HomeHub BuildingCare"), fH2));
            if (hasText(dto.getBuildingAddress())) {
                mgmtCell.addElement(new Paragraph("Địa chỉ: " + dto.getBuildingAddress(), fSmall));
            }
            if (hasText(dto.getBuildingPhone())) {
                mgmtCell.addElement(new Paragraph("Hotline BQL: " + dto.getBuildingPhone(), fSmall));
            }
            header.addCell(mgmtCell);

            PdfPCell badgeCell = new PdfPCell();
            badgeCell.setBorder(Rectangle.BOX);
            badgeCell.setBorderColor(BRAND_TEAL);
            badgeCell.setBackgroundColor(SURFACE_TINT);
            badgeCell.setPadding(8f);
            Paragraph codePara = new Paragraph("MÃ HÓA ĐƠN: " + safe(dto.getInvoiceCode()), fBold);
            codePara.setAlignment(Element.ALIGN_RIGHT);
            badgeCell.addElement(codePara);
            Paragraph periodPara = new Paragraph("Kỳ thanh toán: " + dto.getBillingMonth() + "/" + dto.getBillingYear(), fReg);
            periodPara.setAlignment(Element.ALIGN_RIGHT);
            badgeCell.addElement(periodPara);
            Paragraph statusPara = new Paragraph("Trạng thái: " + translateStatus(dto.getStatus()), fBold);
            statusPara.setAlignment(Element.ALIGN_RIGHT);
            badgeCell.addElement(statusPara);
            header.addCell(badgeCell);

            doc.add(header);

            Paragraph docHeading = new Paragraph("HÓA ĐƠN DỊCH VỤ CHUNG CƯ", fTitle);
            docHeading.setAlignment(Element.ALIGN_CENTER);
            docHeading.setSpacingBefore(2f);
            docHeading.setSpacingAfter(10f);
            doc.add(docHeading);

            // Apartment & Payer Info Box
            PdfPTable infoTable = new PdfPTable(new float[]{50f, 50f});
            infoTable.setWidthPercentage(100);
            infoTable.setSpacingAfter(12f);

            PdfPCell leftInfo = new PdfPCell();
            leftInfo.setPadding(8f);
            leftInfo.setBorderColor(BORDER_GRAY);
            leftInfo.addElement(new Paragraph("Căn hộ: " + safe(dto.getApartmentCode())
                    + (hasText(dto.getFloorName()) ? " (" + dto.getFloorName() + ")" : ""), fBold));
            leftInfo.addElement(new Paragraph("Người chịu trách nhiệm TT: " + safeOr(dto.getPayerName(), "Chủ hộ / Cư dân"), fReg));
            if (hasText(dto.getPayerPhone())) {
                leftInfo.addElement(new Paragraph("Điện thoại liên hệ: " + dto.getPayerPhone(), fSmall));
            }
            infoTable.addCell(leftInfo);

            PdfPCell rightInfo = new PdfPCell();
            rightInfo.setPadding(8f);
            rightInfo.setBorderColor(BORDER_GRAY);
            rightInfo.addElement(new Paragraph("Ngày lập: " + (dto.getCreatedAt() != null ? dto.getCreatedAt().format(DT_FMT) : "—"), fReg));
            rightInfo.addElement(new Paragraph("Hạn thanh toán: " + (dto.getDueDate() != null ? dto.getDueDate().format(DATE_FMT) : "—"), fBold));
            rightInfo.addElement(new Paragraph("Người lập hóa đơn: " + safeOr(dto.getCreatedByName(), "Ban quản lý"), fSmall));
            infoTable.addCell(rightInfo);

            doc.add(infoTable);

            // Fee Items Table (repeats header cleanly across multiple pages)
            PdfPTable itemsTable = new PdfPTable(new float[]{7f, 38f, 12f, 11f, 15f, 17f});
            itemsTable.setWidthPercentage(100);
            itemsTable.setHeaderRows(1);
            itemsTable.setSpacingAfter(10f);

            String[] headers = {"STT", "Khoản phí / Chỉ số", "ĐVT", "Số lượng", "Đơn giá", "Thành tiền"};
            int[] alignments = {Element.ALIGN_CENTER, Element.ALIGN_LEFT, Element.ALIGN_CENTER,
                    Element.ALIGN_RIGHT, Element.ALIGN_RIGHT, Element.ALIGN_RIGHT};
            for (int i = 0; i < headers.length; i++) {
                PdfPCell hCell = new PdfPCell(new Phrase(headers[i], fWhiteBold));
                hCell.setBackgroundColor(BRAND_DARK);
                hCell.setBorderColor(BRAND_DARK);
                hCell.setHorizontalAlignment(alignments[i]);
                hCell.setPadding(6f);
                itemsTable.addCell(hCell);
            }

            List<FinanceDtos.InvoiceItemDto> items = dto.getItems() != null ? dto.getItems() : List.of();
            for (int idx = 0; idx < items.size(); idx++) {
                FinanceDtos.InvoiceItemDto it = items.get(idx);
                Color rowBg = (idx % 2 == 1) ? new Color(248, 250, 252) : Color.WHITE;

                itemsTable.addCell(makeBodyCell(String.valueOf(idx + 1), fReg, Element.ALIGN_CENTER, rowBg));
                String nameText = safe(it.getFeeName())
                        + (hasText(it.getNote()) ? "\n(" + it.getNote() + ")" : "");
                itemsTable.addCell(makeBodyCell(nameText, fReg, Element.ALIGN_LEFT, rowBg));
                itemsTable.addCell(makeBodyCell(safeOr(it.getUnit(), "—"), fReg, Element.ALIGN_CENTER, rowBg));
                itemsTable.addCell(makeBodyCell(it.getQuantity() != null ? it.getQuantity().stripTrailingZeros().toPlainString() : "0",
                        fReg, Element.ALIGN_RIGHT, rowBg));
                itemsTable.addCell(makeBodyCell(formatMoney(it.getUnitPrice()), fReg, Element.ALIGN_RIGHT, rowBg));
                itemsTable.addCell(makeBodyCell(formatMoney(it.getAmount()), fBold, Element.ALIGN_RIGHT, rowBg));
            }
            doc.add(itemsTable);

            // Totals Summary (kept unbroken together)
            PdfPTable totals = new PdfPTable(new float[]{60f, 40f});
            totals.setWidthPercentage(100);
            totals.setKeepTogether(true);
            totals.setSpacingAfter(10f);

            PdfPCell noteCell = new PdfPCell();
            noteCell.setBorder(Rectangle.NO_BORDER);
            noteCell.setPadding(4f);
            if (hasText(dto.getNote())) {
                noteCell.addElement(new Paragraph("Ghi chú hóa đơn:", fBold));
                noteCell.addElement(new Paragraph(dto.getNote(), fSmall));
            }
            totals.addCell(noteCell);

            PdfPCell sumCell = new PdfPCell();
            sumCell.setBorderColor(BORDER_GRAY);
            sumCell.setBackgroundColor(SURFACE_TINT);
            sumCell.setPadding(8f);
            sumCell.addElement(makeKeyValLine("Tổng cộng:", formatMoney(dto.getTotalAmount()) + " đ", fBold, fBold));
            sumCell.addElement(makeKeyValLine("Đã thanh toán:", formatMoney(dto.getPaidAmount()) + " đ", fReg, fReg));
            sumCell.addElement(makeKeyValLine("Còn phải thu:", formatMoney(dto.getRemainingAmount()) + " đ", fH2, fH2));
            totals.addCell(sumCell);
            doc.add(totals);

            // Payment Instructions (real configured account only, never fabricated)
            if (dto.getPaymentAccount() != null
                    && dto.getRemainingAmount() != null
                    && dto.getRemainingAmount().compareTo(BigDecimal.ZERO) > 0
                    && dto.getStatus() != InvoiceStatus.CANCELLED) {
                var acc = dto.getPaymentAccount();
                PdfPTable payBox = new PdfPTable(1);
                payBox.setWidthPercentage(100);
                payBox.setKeepTogether(true);
                payBox.setSpacingAfter(14f);

                PdfPCell payCell = new PdfPCell();
                payCell.setBorderColor(BRAND_TEAL);
                payCell.setPadding(8f);
                payCell.addElement(new Paragraph("THÔNG TIN CHUYỂN KHOẢN", fH2));
                payCell.addElement(new Paragraph("Số tài khoản (STK): " + safe(acc.getAccountNumber()), fBold));
                payBox.addCell(payCell);
                doc.add(payBox);
            }

            // Signature Block
            PdfPTable sig = new PdfPTable(new float[]{50f, 50f});
            sig.setWidthPercentage(100);
            sig.setKeepTogether(true);
            sig.setSpacingBefore(6f);

            PdfPCell leftSig = new PdfPCell();
            leftSig.setBorder(Rectangle.NO_BORDER);
            Paragraph pLeft = new Paragraph("ĐẠI DIỆN CƯ DÂN / NGƯỜI NỘP\n(Ký, ghi rõ họ tên)", fSmall);
            pLeft.setAlignment(Element.ALIGN_CENTER);
            leftSig.addElement(pLeft);
            sig.addCell(leftSig);

            PdfPCell rightSig = new PdfPCell();
            rightSig.setBorder(Rectangle.NO_BORDER);
            Paragraph pRight = new Paragraph("BAN QUẢN LÝ / KẾ TOÁN\n(Ký, đóng dấu xác nhận)", fSmall);
            pRight.setAlignment(Element.ALIGN_CENTER);
            rightSig.addElement(pRight);
            sig.addCell(rightSig);

            doc.add(sig);
            doc.close();
            return out.toByteArray();
        } catch (Exception ex) {
            log.error("Failed to generate invoice PDF {}", dto.getInvoiceCode(), ex);
            throw new IllegalStateException("Không thể tạo file PDF hóa đơn", ex);
        }
    }

    public byte[] renderInvoicePng(FinanceDtos.InvoiceResponse dto) {
        final int width = 1240;
        final int padX = 56;
        List<FinanceDtos.InvoiceItemDto> items = dto.getItems() != null ? dto.getItems() : List.of();

        java.awt.Font fTitle = createAwtFont(true, 34f);
        java.awt.Font fH2 = createAwtFont(true, 22f);
        java.awt.Font fBold = createAwtFont(true, 18f);
        java.awt.Font fReg = createAwtFont(false, 18f);
        java.awt.Font fSmall = createAwtFont(false, 15f);

        int rowHeight = 46;
        int itemsBlockHeight = 52 + Math.max(1, items.size()) * (rowHeight + 10);
        int estimatedHeight = Math.max(1754, 620 + itemsBlockHeight + 480);

        BufferedImage img = new BufferedImage(width, estimatedHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        g.setColor(Color.WHITE);
        g.fillRect(0, 0, width, estimatedHeight);

        int y = 52;
        // Top header bar
        g.setColor(BRAND_DARK);
        g.setFont(fH2);
        g.drawString(safeOr(dto.getBuildingName(), "HomeHub BuildingCare"), padX, y);
        g.setFont(fSmall);
        g.setColor(TEXT_MUTED);
        if (hasText(dto.getBuildingAddress())) {
            y += 24;
            g.drawString("Địa chỉ: " + dto.getBuildingAddress(), padX, y);
        }
        if (hasText(dto.getBuildingPhone())) {
            y += 22;
            g.drawString("Hotline BQL: " + dto.getBuildingPhone(), padX, y);
        }

        // Right invoice badge box
        int badgeW = 400;
        int badgeX = width - padX - badgeW;
        g.setColor(SURFACE_TINT);
        g.fillRoundRect(badgeX, 34, badgeW, 108, 12, 12);
        g.setColor(BRAND_TEAL);
        g.setStroke(new BasicStroke(2f));
        g.drawRoundRect(badgeX, 34, badgeW, 108, 12, 12);
        g.setColor(TEXT_MAIN);
        g.setFont(fBold);
        g.drawString("MÃ HĐ: " + safe(dto.getInvoiceCode()), badgeX + 18, 66);
        g.setFont(fReg);
        g.drawString("Kỳ: " + dto.getBillingMonth() + "/" + dto.getBillingYear(), badgeX + 18, 96);
        g.drawString("Trạng thái: " + translateStatus(dto.getStatus()), badgeX + 18, 126);

        y = Math.max(y + 44, 185);
        g.setColor(BRAND_DARK);
        g.setFont(fTitle);
        FontMetrics fmTitle = g.getFontMetrics();
        String title = "HÓA ĐƠN DỊCH VỤ CHUNG CƯ";
        g.drawString(title, (width - fmTitle.stringWidth(title)) / 2, y);
        y += 38;

        // Apartment & Payer card
        g.setColor(BORDER_GRAY);
        g.setStroke(new BasicStroke(1.5f));
        g.drawRoundRect(padX, y, width - padX * 2, 118, 10, 10);
        g.setColor(TEXT_MAIN);
        g.setFont(fBold);
        g.drawString("Căn hộ: " + safe(dto.getApartmentCode())
                + (hasText(dto.getFloorName()) ? " (" + dto.getFloorName() + ")" : ""), padX + 20, y + 34);
        g.setFont(fReg);
        g.drawString("Người chịu TT: " + safeOr(dto.getPayerName(), "Chủ hộ / Cư dân"), padX + 20, y + 66);
        if (hasText(dto.getPayerPhone())) {
            g.drawString("SĐT liên hệ: " + dto.getPayerPhone(), padX + 20, y + 96);
        }
        int col2X = width / 2 + 20;
        g.drawString("Ngày lập: " + (dto.getCreatedAt() != null ? dto.getCreatedAt().format(DT_FMT) : "—"), col2X, y + 34);
        g.setFont(fBold);
        g.drawString("Hạn thanh toán: " + (dto.getDueDate() != null ? dto.getDueDate().format(DATE_FMT) : "—"), col2X, y + 66);
        g.setFont(fSmall);
        g.drawString("Người lập: " + safeOr(dto.getCreatedByName(), "Ban quản lý"), col2X, y + 96);

        y += 148;

        // Table Header
        int tableW = width - padX * 2;
        int colStt = padX;
        int colName = padX + 68;
        int colUnit = padX + 540;
        int colQty = padX + 670;
        int colPrice = padX + 820;
        int colAmt = width - padX - 18;

        g.setColor(BRAND_DARK);
        g.fillRect(padX, y, tableW, 46);
        g.setColor(Color.WHITE);
        g.setFont(fBold);
        g.drawString("STT", colStt + 14, y + 30);
        g.drawString("Khoản phí / Chỉ số", colName, y + 30);
        g.drawString("ĐVT", colUnit, y + 30);
        g.drawString("SL", colQty + 18, y + 30);
        g.drawString("Đơn giá", colPrice, y + 30);
        drawRight(g, "Thành tiền", colAmt, y + 30);
        y += 46;

        for (int idx = 0; idx < items.size(); idx++) {
            FinanceDtos.InvoiceItemDto it = items.get(idx);
            int curRowH = hasText(it.getNote()) ? 64 : 46;
            g.setColor(idx % 2 == 1 ? new Color(248, 250, 252) : Color.WHITE);
            g.fillRect(padX, y, tableW, curRowH);
            g.setColor(BORDER_GRAY);
            g.drawRect(padX, y, tableW, curRowH);

            g.setColor(TEXT_MAIN);
            g.setFont(fReg);
            g.drawString(String.valueOf(idx + 1), colStt + 20, y + 30);
            g.drawString(abbreviateText(safe(it.getFeeName()), 36), colName, y + 30);
            if (hasText(it.getNote())) {
                g.setFont(fSmall);
                g.setColor(TEXT_MUTED);
                g.drawString(abbreviateText(it.getNote(), 46), colName, y + 52);
                g.setFont(fReg);
                g.setColor(TEXT_MAIN);
            }
            g.drawString(safeOr(it.getUnit(), "—"), colUnit, y + 30);
            g.drawString(it.getQuantity() != null ? it.getQuantity().stripTrailingZeros().toPlainString() : "0", colQty + 10, y + 30);
            g.drawString(formatMoney(it.getUnitPrice()), colPrice, y + 30);
            g.setFont(fBold);
            drawRight(g, formatMoney(it.getAmount()), colAmt, y + 30);
            y += curRowH;
        }

        y += 28;
        // Totals Box
        int sumBoxW = 460;
        int sumBoxX = width - padX - sumBoxW;
        g.setColor(SURFACE_TINT);
        g.fillRoundRect(sumBoxX, y, sumBoxW, 128, 10, 10);
        g.setColor(BRAND_TEAL);
        g.drawRoundRect(sumBoxX, y, sumBoxW, 128, 10, 10);

        g.setColor(TEXT_MAIN);
        g.setFont(fBold);
        g.drawString("Tổng tiền:", sumBoxX + 20, y + 36);
        drawRight(g, formatMoney(dto.getTotalAmount()) + " đ", width - padX - 20, y + 36);
        g.setFont(fReg);
        g.drawString("Đã thanh toán:", sumBoxX + 20, y + 70);
        drawRight(g, formatMoney(dto.getPaidAmount()) + " đ", width - padX - 20, y + 70);
        g.setColor(BRAND_DARK);
        g.setFont(fH2);
        g.drawString("Còn phải thu:", sumBoxX + 20, y + 108);
        drawRight(g, formatMoney(dto.getRemainingAmount()) + " đ", width - padX - 20, y + 108);

        if (hasText(dto.getNote())) {
            g.setColor(TEXT_MAIN);
            g.setFont(fBold);
            g.drawString("Ghi chú:", padX, y + 36);
            g.setFont(fSmall);
            g.setColor(TEXT_MUTED);
            g.drawString(abbreviateText(dto.getNote(), 58), padX, y + 64);
        }

        y += 156;

        if (dto.getPaymentAccount() != null
                && dto.getRemainingAmount() != null
                && dto.getRemainingAmount().compareTo(BigDecimal.ZERO) > 0
                && dto.getStatus() != InvoiceStatus.CANCELLED) {
            var acc = dto.getPaymentAccount();
            g.setColor(BORDER_GRAY);
            g.drawRoundRect(padX, y, tableW, 124, 10, 10);
            g.setColor(BRAND_DARK);
            g.setFont(fBold);
            g.drawString("THÔNG TIN CHUYỂN KHOẢN", padX + 20, y + 32);
            g.setColor(TEXT_MAIN);
            g.setFont(fBold);
            g.drawString("Số tài khoản (STK): " + safe(acc.getAccountNumber()), padX + 20, y + 72);
            y += 150;
        }

        // Signatures
        g.setColor(TEXT_MUTED);
        g.setFont(fSmall);
        g.drawString("ĐẠI DIỆN CƯ DÂN / NGƯỜI NỘP (Ký, ghi rõ họ tên)", padX + 40, y + 28);
        g.drawString("BAN QUẢN LÝ / KẾ TOÁN (Ký, đóng dấu xác nhận)", width - padX - 420, y + 28);

        int finalHeight = Math.max(820, y + 120);
        BufferedImage cropped = img.getSubimage(0, 0, width, Math.min(finalHeight, estimatedHeight));
        g.dispose();

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            ImageIO.write(cropped, "png", baos);
            return baos.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Không thể tạo ảnh PNG hóa đơn", ex);
        }
    }

    public byte[] renderTextDocument(String title, List<String> lines) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 38, 38, 36, 44);
        try {
            PdfWriter writer = PdfWriter.getInstance(doc, out);
            writer.setPdfVersion(PdfWriter.VERSION_1_4);
            BaseFont bfReg = createPdfBaseFont(false);
            BaseFont bfBold = createPdfBaseFont(true);
            writer.setPageEvent(new InvoicePageFooter(bfReg, "HomeHub BuildingCare"));
            doc.open();

            Font fTitle = new Font(bfBold, 14, Font.NORMAL, BRAND_DARK);
            Font fBody = new Font(bfReg, 10, Font.NORMAL, TEXT_MAIN);

            Paragraph pTitle = new Paragraph(safe(title), fTitle);
            pTitle.setSpacingAfter(10f);
            doc.add(pTitle);

            for (String line : lines) {
                doc.add(new Paragraph(safe(line), fBody));
            }
            doc.close();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Không thể tạo tài liệu PDF", ex);
        }
    }

    private PdfPCell makeBodyCell(String text, Font font, int alignment, Color bg) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setHorizontalAlignment(alignment);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setBackgroundColor(bg);
        cell.setBorderColor(BORDER_GRAY);
        cell.setPadding(6f);
        return cell;
    }

    private Paragraph makeKeyValLine(String label, String value, Font labelFont, Font valFont) {
        Paragraph p = new Paragraph();
        p.add(new Chunk(label + " ", labelFont));
        p.add(new Chunk(value, valFont));
        p.setSpacingAfter(2f);
        return p;
    }

    private void drawRight(Graphics2D g, String text, int rightX, int y) {
        int w = g.getFontMetrics().stringWidth(text);
        g.drawString(text, rightX - w, y);
    }

    private String translateStatus(InvoiceStatus status) {
        if (status == null) return "—";
        return switch (status) {
            case UNPAID -> "Chưa thanh toán";
            case PARTIALLY_PAID -> "Thanh toán một phần";
            case PAID -> "Đã thanh toán";
            case OVERDUE -> "Quá hạn";
            case CANCELLED -> "Đã hủy";
        };
    }

    private static String formatMoney(BigDecimal val) {
        BigDecimal safeVal = val != null ? val : BigDecimal.ZERO;
        DecimalFormatSymbols sym = new DecimalFormatSymbols(Locale.forLanguageTag("vi-VN"));
        sym.setGroupingSeparator('.');
        DecimalFormat df = new DecimalFormat("#,##0", sym);
        return df.format(safeVal);
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private static String safe(String s) {
        return s != null ? s : "";
    }

    private static String safeOr(String s, String fallback) {
        return (s != null && !s.isBlank()) ? s : fallback;
    }

    private static String abbreviateText(String s, int maxLen) {
        if (s == null) return "";
        return s.length() <= maxLen ? s : s.substring(0, maxLen - 1) + "…";
    }

    public static String toPdfAscii(String input) {
        if (input == null) {
            return "";
        }
        String replaced = input.replace('đ', 'd').replace('Đ', 'D');
        String normalized = Normalizer.normalize(replaced, Normalizer.Form.NFD);
        String stripped = normalized.replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        StringBuilder sb = new StringBuilder(stripped.length());
        for (int i = 0; i < stripped.length(); i++) {
            char c = stripped.charAt(i);
            sb.append((c >= 32 && c <= 126) ? c : ' ');
        }
        return sb.toString();
    }

    private static class InvoicePageFooter extends PdfPageEventHelper {
        private final BaseFont font;
        private final String leftText;
        private PdfTemplate totalPageTemplate;

        InvoicePageFooter(BaseFont font, String leftText) {
            this.font = font;
            this.leftText = leftText;
        }

        @Override
        public void onOpenDocument(PdfWriter writer, Document document) {
            totalPageTemplate = writer.getDirectContent().createTemplate(30, 14);
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            PdfContentByte cb = writer.getDirectContent();
            float y = document.bottomMargin() - 20f;
            ColumnText.showTextAligned(cb, Element.ALIGN_LEFT,
                    new Phrase(leftText, new Font(font, 8, Font.NORMAL, TEXT_MUTED)),
                    document.left(), y, 0);

            String pageLabel = "Trang " + writer.getPageNumber() + " / ";
            float rightX = document.right() - 16f;
            ColumnText.showTextAligned(cb, Element.ALIGN_RIGHT,
                    new Phrase(pageLabel, new Font(font, 8, Font.NORMAL, TEXT_MUTED)),
                    rightX, y, 0);
            cb.addTemplate(totalPageTemplate, rightX + 2f, y);
        }

        @Override
        public void onCloseDocument(PdfWriter writer, Document document) {
            totalPageTemplate.beginText();
            totalPageTemplate.setFontAndSize(font, 8);
            totalPageTemplate.setColorFill(TEXT_MUTED);
            totalPageTemplate.showText(String.valueOf(writer.getPageNumber()));
            totalPageTemplate.endText();
        }
    }

    public byte[] renderTextDocumentPdf(String title, String docCode, String content) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 42, 42, 42, 48);
            PdfWriter writer = PdfWriter.getInstance(doc, out);
            BaseFont regular = createPdfBaseFont(false);
            BaseFont bold = createPdfBaseFont(true);
            writer.setPageEvent(new InvoicePageFooter(regular, "HomeHub BuildingCare · " + (docCode != null ? docCode : "")));
            doc.open();

            Font titleFont = new Font(bold, 15, Font.BOLD, TEXT_MAIN);
            Font metaFont = new Font(regular, 9, Font.NORMAL, TEXT_MUTED);
            Font bodyFont = new Font(regular, 10.5f, Font.NORMAL, TEXT_MAIN);

            Paragraph pTitle = new Paragraph(title != null ? title : "Biên bản nghiệm thu", titleFont);
            pTitle.setSpacingAfter(6f);
            doc.add(pTitle);

            if (docCode != null && !docCode.isBlank()) {
                Paragraph pMeta = new Paragraph("Mã tài liệu: " + docCode, metaFont);
                pMeta.setSpacingAfter(14f);
                doc.add(pMeta);
            }

            for (String line : (content != null ? content : "").split("\\R")) {
                Paragraph p = new Paragraph(line.isEmpty() ? " " : line, bodyFont);
                p.setLeading(16f);
                doc.add(p);
            }

            doc.close();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Không thể xuất PDF biên bản nghiệm thu", ex);
        }
    }
}
