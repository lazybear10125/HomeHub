package com.buildingcare.service.ai;

import com.buildingcare.config.AiProperties;
import com.buildingcare.dto.finance.FinanceNotificationDtos;
import com.buildingcare.entity.Invoice;
import com.buildingcare.entity.InvoiceItem;
import com.buildingcare.entity.Payment;
import com.buildingcare.entity.enums.InvoiceStatus;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.repository.InvoiceRepository;
import com.buildingcare.repository.PaymentRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class FinanceNotificationAiService {

    private static final NumberFormat VND_FORMAT = NumberFormat.getInstance(Locale.forLanguageTag("vi-VN"));
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final LlmProviderClient llmProviderClient;
    private final AiProperties aiProperties;
    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public FinanceNotificationDtos.AiFinanceAnalysisResponse analyzeInvoices(
            FinanceNotificationDtos.AnalyzeFinanceRequest req) {

        List<Invoice> invoices = resolveTargetInvoices(
                req.getBillingMonth(), req.getBillingYear(), req.getApartmentId(), req.getInvoiceIds());

        BigDecimal totalAmount = invoices.stream()
                .map(Invoice::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal paidAmount = invoices.stream()
                .map(Invoice::getPaidAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal remainingAmount = invoices.stream()
                .map(Invoice::getRemainingAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Set<Long> apartmentIds = invoices.stream()
                .map(i -> i.getApartment().getId())
                .collect(Collectors.toCollection(LinkedHashSet::new));

        List<Long> resolvedIds = invoices.stream().map(Invoice::getId).toList();
        Integer periodMonth = req.getBillingMonth() != null ? req.getBillingMonth() : invoices.get(0).getBillingMonth();
        Integer periodYear = req.getBillingYear() != null ? req.getBillingYear() : invoices.get(0).getBillingYear();

        if (!llmProviderClient.isConfigured()) {
            return buildFallbackResponse(
                    invoices, resolvedIds, apartmentIds.size(), periodMonth, periodYear,
                    totalAmount, paidAmount, remainingAmount,
                    "Chưa cấu hình Gemini API key; sử dụng mẫu nhận xét tự động theo dữ liệu thực tế.");
        }

        try {
            String promptText = buildPromptText(invoices, periodMonth, periodYear, totalAmount, paidAmount, remainingAmount);
            LlmProviderClient.LlmPrompt prompt = new LlmProviderClient.LlmPrompt(
                    buildSystemInstruction(),
                    List.of(new LlmProviderClient.LlmTurn("user", promptText)),
                    buildResponseSchema()
            );

            String rawJson = llmProviderClient.generateStructuredJson(prompt);
            AiParsedPayload parsed = parseAndValidateAiJson(rawJson);
            String modelName = aiProperties.getModel() != null && !aiProperties.getModel().isBlank()
                    ? aiProperties.getModel()
                    : "gemini";

            return FinanceNotificationDtos.AiFinanceAnalysisResponse.builder()
                    .title(parsed.title())
                    .summary(parsed.summary())
                    .description(parsed.description())
                    .paymentReminder(parsed.paymentReminder())
                    .suggestedTone(parsed.suggestedTone())
                    .recommendation(parsed.recommendation())
                    .aiGenerated(true)
                    .modelName(modelName)
                    .invoiceCount(invoices.size())
                    .apartmentCount(apartmentIds.size())
                    .totalAmount(totalAmount)
                    .paidAmount(paidAmount)
                    .remainingAmount(remainingAmount)
                    .invoiceIds(resolvedIds)
                    .billingMonth(periodMonth)
                    .billingYear(periodYear)
                    .build();
        } catch (Exception ex) {
            log.warn("AI finance analysis failed, falling back to deterministic template: {}", ex.getMessage());
            return buildFallbackResponse(
                    invoices, resolvedIds, apartmentIds.size(), periodMonth, periodYear,
                    totalAmount, paidAmount, remainingAmount,
                    "Không thể tạo nhận xét bằng AI (" + ex.getMessage() + "). Hệ thống đã điền mẫu theo dữ liệu thực tế để kế toán chỉnh sửa.");
        }
    }

    private List<Invoice> resolveTargetInvoices(
            Integer billingMonth,
            Integer billingYear,
            Long apartmentId,
            List<Long> invoiceIds) {

        List<Invoice> raw;
        if (invoiceIds != null && !invoiceIds.isEmpty()) {
            raw = invoiceRepository.findAllById(invoiceIds).stream()
                    .filter(inv -> inv.getStatus() != InvoiceStatus.CANCELLED)
                    .toList();
        } else {
            raw = invoiceRepository.searchInvoices(
                    null, apartmentId, billingMonth, billingYear, null, PageRequest.of(0, 200))
                    .getContent()
                    .stream()
                    .filter(inv -> inv.getStatus() != InvoiceStatus.CANCELLED)
                    .toList();
        }

        if (raw.isEmpty()) {
            throw new BusinessException("Không tìm thấy hóa đơn hợp lệ trong phạm vi đã chọn để phân tích");
        }
        return raw;
    }

    private String buildSystemInstruction() {
        return """
                Bạn là trợ lý tài chính thông minh của Ban quản lý tòa nhà HomeHub BuildingCare.
                Nhiệm vụ: Phân tích dữ liệu hóa đơn/khoản phí thực tế và soạn nội dung thông báo gửi cư dân bằng tiếng Việt lịch sự, rõ ràng, dễ hiểu.
                QUY TẮC BẮT BUỘC:
                1. Chỉ sử dụng đúng số tiền, ngày tháng, kỳ thanh toán, mã căn hộ và trạng thái được cung cấp trong dữ liệu đầu vào.
                2. TUYỆT ĐỐI không tự bịa số tiền mới, không tự thay đổi trạng thái thanh toán, không xác nhận đã thanh toán nếu remainingAmount > 0.
                3. Trả về JSON hợp lệ đúng schema gồm: title, summary, description, paymentReminder, suggestedTone, recommendation.
                """;
    }

    private String buildPromptText(
            List<Invoice> invoices,
            Integer periodMonth,
            Integer periodYear,
            BigDecimal totalAmount,
            BigDecimal paidAmount,
            BigDecimal remainingAmount) {

        long paidCount = invoices.stream().filter(i -> i.getStatus() == InvoiceStatus.PAID).count();
        long overdueCount = invoices.stream().filter(i -> i.getStatus() == InvoiceStatus.OVERDUE).count();
        long unpaidOrPartialCount = invoices.stream()
                .filter(i -> i.getStatus() == InvoiceStatus.UNPAID || i.getStatus() == InvoiceStatus.PARTIALLY_PAID)
                .count();

        StringBuilder sb = new StringBuilder();
        sb.append("Dữ liệu tài chính thực tế:\n");
        sb.append("- Kỳ thanh toán: Tháng ").append(periodMonth).append("/").append(periodYear).append("\n");
        sb.append("- Tổng số hóa đơn: ").append(invoices.size())
          .append(" (Đã thanh toán: ").append(paidCount)
          .append(", Chưa thanh toán/Một phần: ").append(unpaidOrPartialCount)
          .append(", Quá hạn: ").append(overdueCount).append(")\n");
        sb.append("- Tổng phải thu: ").append(formatVnd(totalAmount)).append(" đ\n");
        sb.append("- Đã thanh toán: ").append(formatVnd(paidAmount)).append(" đ\n");
        sb.append("- Còn lại: ").append(formatVnd(remainingAmount)).append(" đ\n\n");

        sb.append("Chi tiết tối đa 15 hóa đơn đại diện:\n");
        invoices.stream().limit(15).forEach(inv -> {
            String feeNames = inv.getItems() == null || inv.getItems().isEmpty()
                    ? "Phí dịch vụ"
                    : inv.getItems().stream()
                        .map(InvoiceItem::getFeeNameSnapshot)
                        .distinct()
                        .collect(Collectors.joining(", "));

            List<Payment> payments = paymentRepository.findByInvoiceIdOrderByCreatedAtDesc(inv.getId());
            String paymentNote = payments.isEmpty()
                    ? "Chưa có giao dịch"
                    : payments.size() + " giao dịch (gần nhất: " + payments.get(0).getStatus() + ")";

            sb.append(String.format(
                    "- Căn hộ %s | Mã HĐ %s | Khoản phí: %s | Tổng: %s đ | Đã trả: %s đ | Còn nợ: %s đ | Hạn: %s | Trạng thái: %s | Lịch sử TT: %s%s\n",
                    inv.getApartment().getApartmentCode(),
                    inv.getInvoiceCode(),
                    feeNames,
                    formatVnd(inv.getTotalAmount()),
                    formatVnd(inv.getPaidAmount()),
                    formatVnd(inv.getRemainingAmount()),
                    inv.getDueDate() != null ? inv.getDueDate().format(DATE_FORMAT) : "N/A",
                    inv.getStatus().name(),
                    paymentNote,
                    inv.getNote() != null && !inv.getNote().isBlank() ? " | Ghi chú: " + inv.getNote() : ""
            ));
        });

        sb.append("\nHãy tạo JSON thông báo tài chính phù hợp để kế toán duyệt trước khi gửi cho cư dân.");
        return sb.toString();
    }

    private Map<String, Object> buildResponseSchema() {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("title", Map.of("type", "STRING"));
        props.put("summary", Map.of("type", "STRING"));
        props.put("description", Map.of("type", "STRING"));
        props.put("paymentReminder", Map.of("type", "STRING"));
        props.put("suggestedTone", Map.of("type", "STRING"));
        props.put("recommendation", Map.of("type", "STRING"));

        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "OBJECT");
        schema.put("properties", props);
        schema.put("required", List.of("title", "summary", "description", "paymentReminder", "suggestedTone", "recommendation"));
        return schema;
    }

    private AiParsedPayload parseAndValidateAiJson(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            throw new IllegalArgumentException("AI trả về phản hồi rỗng");
        }
        String cleaned = stripCodeFence(rawJson.trim());
        try {
            JsonNode root = objectMapper.readTree(cleaned);
            String title = requireNonBlankText(root, "title", 200);
            String summary = requireNonBlankText(root, "summary", 1000);
            String description = requireNonBlankText(root, "description", 4000);
            String paymentReminder = optionalText(root, "paymentReminder", 500);
            String suggestedTone = optionalText(root, "suggestedTone", 60);
            String recommendation = optionalText(root, "recommendation", 500);

            return new AiParsedPayload(
                    title,
                    summary,
                    description,
                    paymentReminder.isBlank() ? summary : paymentReminder,
                    suggestedTone.isBlank() ? "LICH_SU_NHAC_NHO" : suggestedTone,
                    recommendation.isBlank() ? "Kiểm tra lại nội dung và xác nhận gửi cho cư dân." : recommendation
            );
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("AI trả về JSON không hợp lệ: " + ex.getMessage(), ex);
        }
    }

    private String stripCodeFence(String text) {
        if (text.startsWith("```")) {
            int firstNewline = text.indexOf('\n');
            if (firstNewline > 0) {
                text = text.substring(firstNewline + 1);
            }
            if (text.endsWith("```")) {
                text = text.substring(0, text.length() - 3);
            }
        }
        return text.trim();
    }

    private String requireNonBlankText(JsonNode root, String field, int maxLen) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull() || node.asText("").isBlank()) {
            throw new IllegalArgumentException("Thiếu trường bắt buộc '" + field + "' từ AI");
        }
        String val = node.asText().trim();
        return val.length() > maxLen ? val.substring(0, maxLen) : val;
    }

    private String optionalText(JsonNode root, String field, int maxLen) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull()) {
            return "";
        }
        String val = node.asText("").trim();
        return val.length() > maxLen ? val.substring(0, maxLen) : val;
    }

    private FinanceNotificationDtos.AiFinanceAnalysisResponse buildFallbackResponse(
            List<Invoice> invoices,
            List<Long> resolvedIds,
            int apartmentCount,
            Integer periodMonth,
            Integer periodYear,
            BigDecimal totalAmount,
            BigDecimal paidAmount,
            BigDecimal remainingAmount,
            String fallbackReason) {

        boolean allPaid = remainingAmount.compareTo(BigDecimal.ZERO) <= 0;
        boolean hasOverdue = invoices.stream().anyMatch(i -> i.getStatus() == InvoiceStatus.OVERDUE);
        String periodLabel = String.format("%02d/%d", periodMonth, periodYear);

        String title;
        String summary;
        String paymentReminder;
        String suggestedTone;
        String recommendation;

        if (allPaid) {
            title = "Xác nhận hoàn tất khoản phí kỳ " + periodLabel;
            summary = "Khoản phí kỳ này đã được thanh toán đầy đủ. Cảm ơn cư dân đã thực hiện nghĩa vụ thanh toán đúng hạn.";
            paymentReminder = "Không còn dư nợ cần thanh toán trong kỳ " + periodLabel + ".";
            suggestedTone = "CAM_ON_THANG_THIEN";
            recommendation = "Gửi thông báo xác nhận và cảm ơn cư dân.";
        } else if (hasOverdue) {
            title = "Nhắc nhở khoản phí quá hạn kỳ " + periodLabel;
            summary = "Khoản phí hiện đang quá hạn thanh toán. Vui lòng kiểm tra thông tin và liên hệ ban quản lý nếu cần hỗ trợ.";
            paymentReminder = "Số tiền còn lại cần thanh toán: " + formatVnd(remainingAmount) + " đ. Vui lòng thanh toán sớm để tránh phát sinh gián đoạn dịch vụ.";
            suggestedTone = "KHAN_TRUONG_LICH_SU";
            recommendation = "Ưu tiên gửi nhắc nhở thanh toán đến các căn hộ còn dư nợ quá hạn.";
        } else {
            title = "Thông báo chi tiết khoản phí dịch vụ kỳ " + periodLabel;
            summary = "Kỳ thanh toán này vẫn còn khoản phí chưa được hoàn tất. Cư dân vui lòng kiểm tra chi tiết và thực hiện thanh toán trước thời hạn quy định.";
            paymentReminder = "Tổng số tiền còn lại: " + formatVnd(remainingAmount) + " đ. Quý cư dân có thể thanh toán trực tiếp qua mục Hóa đơn.";
            suggestedTone = "NHAC_NHO_LICH_SU";
            recommendation = "Kiểm tra danh sách căn hộ chưa thanh toán và xác nhận gửi thông báo.";
        }

        String description = String.format(
                "Kính gửi Quý cư dân,\n\nBan quản lý xin gửi thông tin tổng hợp các khoản phí kỳ %s (%d hóa đơn tại %d căn hộ):\n"
                        + "- Tổng phát sinh: %s đ\n- Đã thanh toán: %s đ\n- Còn phải thanh toán: %s đ\n\n%s",
                periodLabel,
                invoices.size(),
                apartmentCount,
                formatVnd(totalAmount),
                formatVnd(paidAmount),
                formatVnd(remainingAmount),
                summary
        );

        return FinanceNotificationDtos.AiFinanceAnalysisResponse.builder()
                .title(title)
                .summary(summary)
                .description(description)
                .paymentReminder(paymentReminder)
                .suggestedTone(suggestedTone)
                .recommendation(recommendation)
                .aiGenerated(false)
                .modelName("RULE_BASED_FALLBACK")
                .fallbackReason(fallbackReason)
                .invoiceCount(invoices.size())
                .apartmentCount(apartmentCount)
                .totalAmount(totalAmount)
                .paidAmount(paidAmount)
                .remainingAmount(remainingAmount)
                .invoiceIds(resolvedIds)
                .billingMonth(periodMonth)
                .billingYear(periodYear)
                .build();
    }

    private String formatVnd(BigDecimal amount) {
        return VND_FORMAT.format(amount != null ? amount : BigDecimal.ZERO);
    }

    private record AiParsedPayload(
            String title,
            String summary,
            String description,
            String paymentReminder,
            String suggestedTone,
            String recommendation
    ) {}
}
