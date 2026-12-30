package com.buildingcare.service;

import com.buildingcare.dto.finance.FinanceDtos;
import com.buildingcare.entity.*;
import com.buildingcare.repository.ApartmentOwnerRepository;
import com.buildingcare.repository.ApartmentResidentRepository;
import com.buildingcare.repository.PaymentAccountRepository;
import com.buildingcare.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class FinanceMapper {

    private final PaymentRepository paymentRepository;
    private final PaymentAccountRepository paymentAccountRepository;
    private final ApartmentResidentRepository apartmentResidentRepository;
    private final ApartmentOwnerRepository apartmentOwnerRepository;
    private final SettingService settingService;

    public String buildDefaultTransferContent(Invoice invoice) {
        return invoice.getApartment().getApartmentCode() + " " + invoice.getInvoiceCode();
    }

    public FinanceDtos.FeeTypeResponse toFeeDto(FeeType f) {
        return FinanceDtos.FeeTypeResponse.builder()
                .id(f.getId())
                .code(f.getCode())
                .name(f.getName())
                .unit(f.getUnit())
                .calculationMethod(f.getCalculationMethod())
                .defaultUnitPrice(f.getDefaultUnitPrice())
                .category(f.getCategory())
                .active(f.isActive())
                .description(f.getDescription())
                .build();
    }

    public FinanceDtos.InvoiceResponse toInvoiceDto(Invoice i, boolean includeDetails) {
        Apartment apt = i.getApartment();
        FinanceDtos.InvoiceResponse.InvoiceResponseBuilder builder = FinanceDtos.InvoiceResponse.builder()
                .id(i.getId())
                .invoiceCode(i.getInvoiceCode())
                .apartmentId(apt.getId())
                .apartmentCode(apt.getApartmentCode())
                .apartmentNumber(apt.getApartmentNumber())
                .floorNumber(apt.getFloorNumber())
                .floorName(apt.getFloor() != null ? apt.getFloor().getName() : "Tầng " + apt.getFloorNumber())
                .billingMonth(i.getBillingMonth())
                .billingYear(i.getBillingYear())
                .dueDate(i.getDueDate())
                .totalAmount(i.getTotalAmount())
                .paidAmount(i.getPaidAmount())
                .remainingAmount(i.getRemainingAmount())
                .status(i.getStatus())
                .note(i.getNote())
                .transferContent(buildDefaultTransferContent(i))
                .createdByName(i.getCreatedBy().getFullName())
                .createdAt(i.getCreatedAt())
                .updatedAt(i.getUpdatedAt());

        if (includeDetails) {
            String buildingName = settingService.getValue("BUILDING_NAME",
                    apt.getBuilding() != null ? apt.getBuilding().getName() : "HomeHub BuildingCare");
            String buildingAddress = settingService.getValue("BUILDING_ADDRESS",
                    apt.getBuilding() != null ? apt.getBuilding().getAddress() : "");
            String buildingPhone = settingService.getValue("BUILDING_PHONE", "");
            String buildingLogo = settingService.getValue("BUILDING_LOGO_URL", "/logo-homehub.svg");
            builder.buildingName(buildingName)
                    .buildingAddress(buildingAddress)
                    .buildingPhone(buildingPhone)
                    .buildingLogoUrl(buildingLogo);

            Resident payer = null;
            List<ApartmentResident> activeRes = apartmentResidentRepository.findActiveWithUserByApartmentId(apt.getId());
            if (!activeRes.isEmpty()) {
                payer = activeRes.stream()
                        .filter(ApartmentResident::isPrimaryResident)
                        .findFirst()
                        .orElse(activeRes.get(0))
                        .getResident();
            } else {
                List<ApartmentResident> allActiveRes = apartmentResidentRepository.findByApartmentIdAndActiveTrue(apt.getId());
                if (!allActiveRes.isEmpty()) {
                    payer = allActiveRes.get(0).getResident();
                } else {
                    List<ApartmentOwner> owners = apartmentOwnerRepository.findByApartmentIdAndActiveTrue(apt.getId());
                    if (!owners.isEmpty()) {
                        payer = owners.get(0).getResident();
                    }
                }
            }
            if (payer != null) {
                builder.payerName(payer.getFullName()).payerPhone(payer.getPhone());
            }

            builder.items(i.getItems().stream()
                    .map(it -> FinanceDtos.InvoiceItemDto.builder()
                            .id(it.getId())
                            .feeTypeId(it.getFeeType().getId())
                            .feeName(it.getFeeNameSnapshot())
                            .unit(it.getUnitSnapshot())
                            .calculationMethod(it.getCalculationMethodSnapshot())
                            .quantity(it.getQuantity())
                            .unitPrice(it.getUnitPriceSnapshot())
                            .amount(it.getAmount())
                            .note(it.getNote())
                            .build())
                    .toList());
            builder.payments(paymentRepository.findByInvoiceIdOrderByCreatedAtDesc(i.getId()).stream()
                    .map(this::toPaymentDto)
                    .toList());
            builder.paymentAccount(paymentAccountRepository.findFirstByActiveTrueOrderByIdAsc()
                    .map(this::toAccountDto)
                    .orElse(null));
        }

        return builder.build();
    }

    public FinanceDtos.PaymentResponse toPaymentDto(Payment p) {
        return FinanceDtos.PaymentResponse.builder()
                .id(p.getId())
                .paymentCode(p.getPaymentCode())
                .invoiceId(p.getInvoice().getId())
                .invoiceCode(p.getInvoice().getInvoiceCode())
                .apartmentId(p.getApartment().getId())
                .apartmentCode(p.getApartment().getApartmentCode())
                .amount(p.getAmount())
                .paymentMethod(p.getPaymentMethod())
                .status(p.getStatus())
                .transactionReference(p.getTransactionReference())
                .transferContent(p.getTransferContent())
                .proofImageUrl(p.getProofImageUrl())
                .note(p.getNote())
                .rejectionReason(p.getRejectionReason())
                .recordedByName(p.getRecordedBy().getFullName())
                .confirmedByName(p.getConfirmedBy() != null ? p.getConfirmedBy().getFullName() : null)
                .paidAt(p.getPaidAt())
                .confirmedAt(p.getConfirmedAt())
                .createdAt(p.getCreatedAt())
                .build();
    }

    public FinanceDtos.PaymentAccountDto toAccountDto(PaymentAccount a) {
        return FinanceDtos.PaymentAccountDto.builder()
                .id(a.getId())
                .bankName(a.getBankName())
                .bankCode(a.getBankCode())
                .accountNumber(a.getAccountNumber())
                .accountHolder(a.getAccountHolder())
                .qrTemplateUrl((a.getQrTemplateUrl() == null || a.getQrTemplateUrl().isBlank())
                        ? "/img/QR.jpg"
                        : a.getQrTemplateUrl())
                .active(a.isActive())
                .build();
    }
}
