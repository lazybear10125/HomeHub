package com.buildingcare.service;

import com.buildingcare.dto.dashboard.DashboardDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import com.buildingcare.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final ApartmentRepository apartmentRepository;
    private final ResidentRepository residentRepository;
    private final ComplaintRepository complaintRepository;
    private final ComplaintAssignmentRepository assignmentRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final BuildingService buildingService;
    private final FloorRepository floorRepository;

    @Transactional(readOnly = true)
    public DashboardDtos.AdminDashboardDto getAdminDashboard() {
        long pending = complaintRepository.countByStatus(ComplaintStatus.PENDING)
                + complaintRepository.countByStatus(ComplaintStatus.CONFIRMED);
        long inProgress = complaintRepository.countByStatus(ComplaintStatus.ASSIGNED)
                + complaintRepository.countByStatus(ComplaintStatus.IN_PROGRESS)
                + complaintRepository.countByStatus(ComplaintStatus.WAITING_RESIDENT);
        long completed = complaintRepository.countByStatus(ComplaintStatus.RESOLVED)
                + complaintRepository.countByStatus(ComplaintStatus.CLOSED);

        List<DashboardDtos.CategoryCountDto> byCategory = complaintRepository.countGroupByCategory().stream()
                .map(row -> DashboardDtos.CategoryCountDto.builder()
                        .categoryName((String) row[0])
                        .count(((Number) row[1]).longValue())
                        .build())
                .toList();

        return DashboardDtos.AdminDashboardDto.builder()
                .totalApartments(apartmentRepository.countResidentialApartments())
                .occupiedApartments(apartmentRepository.countResidentialApartmentsByStatus(ApartmentStatus.OCCUPIED))
                .emptyApartments(apartmentRepository.countResidentialApartmentsByStatus(ApartmentStatus.EMPTY))
                .maintenanceApartments(apartmentRepository.countResidentialApartmentsByStatus(ApartmentStatus.MAINTENANCE))
                .commercialFloorsCount(floorRepository.countByZoneType(FloorZoneType.COMMERCIAL))
                .residentialFloorsCount(floorRepository.countByZoneType(FloorZoneType.RESIDENTIAL))
                .hvacSimulatedFloor(3)
                .hvacZoneLabel("Tầng 3 – Khu thương mại và giải trí")
                .totalResidents(residentRepository.countByDeletedAtIsNull())
                .pendingComplaints(pending)
                .inProgressComplaints(inProgress)
                .completedComplaints(completed)
                .totalInvoices(invoiceRepository.count())
                .totalRevenue(invoiceRepository.sumPaidAmount())
                .totalDebt(invoiceRepository.sumRemainingAmount())
                .complaintsByCategory(byCategory)
                .monthlyRevenue(getMonthlyRevenue())
                .technicianPerformance(buildTechnicianPerformance())
                .build();
    }

    @Transactional(readOnly = true)
    public DashboardDtos.AccountantDashboardDto getAccountantDashboard() {
        return getFinancialReport(null, null);
    }

    @Transactional(readOnly = true)
    public DashboardDtos.AccountantDashboardDto getFinancialReport(Integer year, Integer month) {
        List<Invoice> scoped = invoiceRepository.findWithItemsByPeriod(year, month);

        BigDecimal totalBilled = BigDecimal.ZERO;
        BigDecimal totalCollected = BigDecimal.ZERO;
        BigDecimal totalDebt = BigDecimal.ZERO;
        long overdueCount = 0;

        Map<Long, DashboardDtos.ApartmentDebtDto> debtByApartment = new LinkedHashMap<>();
        Map<String, DashboardDtos.FeeBreakdownDto> breakdownByCategory = new LinkedHashMap<>();

        for (Invoice inv : scoped) {
            if (inv.getStatus() == InvoiceStatus.CANCELLED) {
                continue;
            }
            totalBilled = totalBilled.add(inv.getTotalAmount());
            totalCollected = totalCollected.add(inv.getPaidAmount());
            totalDebt = totalDebt.add(inv.getRemainingAmount());
            if (inv.getStatus() == InvoiceStatus.OVERDUE) {
                overdueCount++;
            }

            Long aptId = inv.getApartment().getId();
            DashboardDtos.ApartmentDebtDto aptDto = debtByApartment.computeIfAbsent(aptId,
                    k -> DashboardDtos.ApartmentDebtDto.builder()
                            .apartmentId(aptId)
                            .apartmentCode(inv.getApartment().getApartmentCode())
                            .totalBilled(BigDecimal.ZERO)
                            .totalPaid(BigDecimal.ZERO)
                            .remainingDebt(BigDecimal.ZERO)
                            .overdueCount(0)
                            .build());
            aptDto.setTotalBilled(aptDto.getTotalBilled().add(inv.getTotalAmount()));
            aptDto.setTotalPaid(aptDto.getTotalPaid().add(inv.getPaidAmount()));
            aptDto.setRemainingDebt(aptDto.getRemainingDebt().add(inv.getRemainingAmount()));
            if (inv.getStatus() == InvoiceStatus.OVERDUE) {
                aptDto.setOverdueCount(aptDto.getOverdueCount() + 1);
            }

            for (InvoiceItem item : inv.getItems()) {
                String cat = item.getFeeType() != null && item.getFeeType().getCategory() != null
                        ? item.getFeeType().getCategory().name()
                        : "OTHER";
                DashboardDtos.FeeBreakdownDto feeDto = breakdownByCategory.computeIfAbsent(cat,
                        k -> DashboardDtos.FeeBreakdownDto.builder()
                                .category(cat)
                                .billedAmount(BigDecimal.ZERO)
                                .itemCount(0)
                                .build());
                feeDto.setBilledAmount(feeDto.getBilledAmount().add(item.getAmount()));
                feeDto.setItemCount(feeDto.getItemCount() + 1);
            }
        }

        List<DashboardDtos.ApartmentDebtDto> sortedDebts = debtByApartment.values().stream()
                .sorted(Comparator.comparing(DashboardDtos.ApartmentDebtDto::getRemainingDebt).reversed()
                        .thenComparing(DashboardDtos.ApartmentDebtDto::getApartmentCode))
                .toList();
        List<DashboardDtos.MonthlyRevenueDto> monthlyRevenue = getMonthlyRevenue().stream()
                .filter(m -> (year == null || m.getYear() == year) && (month == null || m.getMonth() == month))
                .toList();

        long activeInvoiceCount = scoped.stream().filter(i -> i.getStatus() != InvoiceStatus.CANCELLED).count();
        return DashboardDtos.AccountantDashboardDto.builder()
                .totalInvoices(activeInvoiceCount)
                .totalBilled(totalBilled)
                .totalCollected(totalCollected)
                .totalDebt(totalDebt)
                .overdueInvoices(overdueCount)
                .pendingPayments(paymentRepository.countByStatus(PaymentStatus.PENDING))
                .monthlyRevenue(monthlyRevenue)
                .apartmentDebts(sortedDebts)
                .feeCategoryBreakdown(new ArrayList<>(breakdownByCategory.values()))
                .build();
    }

    @Transactional(readOnly = true)
    public DashboardDtos.TechnicianDashboardDto getTechnicianDashboard() {
        Long techId = SecurityUtils.getCurrentUserId();
        List<ComplaintAssignment> tasks = assignmentRepository
                .findTechnicianAssignments(techId, true, Pageable.unpaged()).getContent();
        LocalDateTime now = LocalDateTime.now();

        long assigned = 0;
        long inProgress = 0;
        long completed = 0;
        long overdue = 0;

        for (ComplaintAssignment a : tasks) {
            ComplaintStatus s = a.getComplaint().getStatus();
            if (s == ComplaintStatus.ASSIGNED) {
                assigned++;
            } else if (s == ComplaintStatus.IN_PROGRESS || s == ComplaintStatus.WAITING_RESIDENT) {
                inProgress++;
            } else if (s == ComplaintStatus.RESOLVED || s == ComplaintStatus.CLOSED) {
                completed++;
            }
            if (a.getDueDate() != null && a.getDueDate().isBefore(now)
                    && s != ComplaintStatus.RESOLVED && s != ComplaintStatus.CLOSED) {
                overdue++;
            }
        }

        return DashboardDtos.TechnicianDashboardDto.builder()
                .assignedCount(assigned)
                .inProgressCount(inProgress)
                .completedCount(completed)
                .overdueCount(overdue)
                .build();
    }

    @Transactional(readOnly = true)
    public DashboardDtos.ResidentDashboardDto getResidentDashboard() {
        Long userId = SecurityUtils.getCurrentUserId();
        List<Long> aptIds = buildingService.getResidentActiveApartmentIds(userId);
        List<String> aptCodes = aptIds.isEmpty()
                ? List.of()
                : apartmentRepository.findAllById(aptIds).stream()
                        .filter(a -> a.getDeletedAt() == null)
                        .map(Apartment::getApartmentCode)
                        .toList();

        long unpaidInvoices = aptIds.isEmpty() ? 0 : invoiceRepository.countUnpaidByApartmentIds(aptIds);
        BigDecimal totalDebt = aptIds.isEmpty() ? BigDecimal.ZERO : invoiceRepository.sumRemainingByApartmentIds(aptIds);
        long activeComplaints = aptIds.isEmpty() ? 0 : complaintRepository.countByApartmentIdsAndStatusIn(
                aptIds, List.of(ComplaintStatus.PENDING, ComplaintStatus.CONFIRMED,
                        ComplaintStatus.ASSIGNED, ComplaintStatus.IN_PROGRESS, ComplaintStatus.WAITING_RESIDENT));
        long unreadNotifs = notificationRepository.countByUserIdAndReadFalse(userId);

        return DashboardDtos.ResidentDashboardDto.builder()
                .apartmentCodes(aptCodes)
                .unpaidInvoicesCount(unpaidInvoices)
                .totalDebt(totalDebt)
                .activeComplaintsCount(activeComplaints)
                .unreadNotificationsCount(unreadNotifs)
                .build();
    }

    private List<DashboardDtos.MonthlyRevenueDto> getMonthlyRevenue() {
        return invoiceRepository.getMonthlyRevenueStats().stream()
                .map(row -> {
                    int year = ((Number) row[0]).intValue();
                    int month = ((Number) row[1]).intValue();
                    BigDecimal billed = (BigDecimal) row[2];
                    BigDecimal collected = (BigDecimal) row[3];
                    return DashboardDtos.MonthlyRevenueDto.builder()
                            .period(String.format("%02d/%d", month, year))
                            .year(year)
                            .month(month)
                            .billedAmount(billed)
                            .collectedAmount(collected)
                            .build();
                })
                .toList();
    }

    private List<DashboardDtos.TechnicianPerformanceDto> buildTechnicianPerformance() {
        Map<Long, DashboardDtos.TechnicianPerformanceDto> map = new LinkedHashMap<>();
        for (var tech : userRepository.findActiveByRole(RoleCode.TECHNICIAN)) {
            map.put(tech.getId(), DashboardDtos.TechnicianPerformanceDto.builder()
                    .technicianId(tech.getId())
                    .technicianName(tech.getFullName())
                    .assignedCount(0)
                    .inProgressCount(0)
                    .resolvedOrClosedCount(0)
                    .build());
        }

        for (ComplaintAssignment ca : assignmentRepository.findAllCurrentAssignments()) {
            DashboardDtos.TechnicianPerformanceDto dto = map.get(ca.getTechnician().getId());
            if (dto == null) {
                continue;
            }
            ComplaintStatus s = ca.getComplaint().getStatus();
            if (s == ComplaintStatus.ASSIGNED || s == ComplaintStatus.IN_PROGRESS || s == ComplaintStatus.WAITING_RESIDENT) {
                dto.setAssignedCount(dto.getAssignedCount() + 1);
            }
            if (s == ComplaintStatus.IN_PROGRESS || s == ComplaintStatus.WAITING_RESIDENT) {
                dto.setInProgressCount(dto.getInProgressCount() + 1);
            } else if (s == ComplaintStatus.RESOLVED || s == ComplaintStatus.CLOSED) {
                dto.setResolvedOrClosedCount(dto.getResolvedOrClosedCount() + 1);
            }
        }
        return new ArrayList<>(map.values());
    }
}
