package com.buildingcare.dto.dashboard;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

public final class DashboardDtos {
    private DashboardDtos() {}

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CategoryCountDto {
        private String categoryName;
        private long count;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MonthlyRevenueDto {
        private String period;
        private int year;
        private int month;
        private BigDecimal billedAmount;
        private BigDecimal collectedAmount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TechnicianPerformanceDto {
        private Long technicianId;
        private String technicianName;
        private long assignedCount;
        private long inProgressCount;
        private long resolvedOrClosedCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AdminDashboardDto {
        private long totalApartments;
        private long occupiedApartments;
        private long emptyApartments;
        private long maintenanceApartments;
        private long commercialFloorsCount;
        private long residentialFloorsCount;
        private int hvacSimulatedFloor;
        private String hvacZoneLabel;
        private long totalResidents;
        private long pendingComplaints;
        private long inProgressComplaints;
        private long completedComplaints;
        private long totalInvoices;
        private BigDecimal totalRevenue;
        private BigDecimal totalDebt;
        private List<CategoryCountDto> complaintsByCategory;
        private List<MonthlyRevenueDto> monthlyRevenue;
        private List<TechnicianPerformanceDto> technicianPerformance;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ApartmentDebtDto {
        private Long apartmentId;
        private String apartmentCode;
        private BigDecimal totalBilled;
        private BigDecimal totalPaid;
        private BigDecimal remainingDebt;
        private long overdueCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FeeBreakdownDto {
        private String category;
        private BigDecimal billedAmount;
        private long itemCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AccountantDashboardDto {
        private long totalInvoices;
        private BigDecimal totalBilled;
        private BigDecimal totalCollected;
        private BigDecimal totalDebt;
        private long overdueInvoices;
        private long pendingPayments;
        private List<MonthlyRevenueDto> monthlyRevenue;
        private List<ApartmentDebtDto> apartmentDebts;
        private List<FeeBreakdownDto> feeCategoryBreakdown;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TechnicianDashboardDto {
        private long assignedCount;
        private long inProgressCount;
        private long completedCount;
        private long overdueCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResidentDashboardDto {
        private List<String> apartmentCodes;
        private long unpaidInvoicesCount;
        private BigDecimal totalDebt;
        private long activeComplaintsCount;
        private long unreadNotificationsCount;
    }
}
