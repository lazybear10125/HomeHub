package com.buildingcare.repository;

import com.buildingcare.entity.Invoice;
import com.buildingcare.entity.enums.InvoiceStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {
    boolean existsByApartmentId(Long apartmentId);

    boolean existsByApartmentIdAndBillingYearAndBillingMonth(Long apartmentId, Integer billingYear, Integer billingMonth);

    boolean existsByApartmentIdAndBillingYearAndBillingMonthAndStatusNot(
            Long apartmentId, Integer billingYear, Integer billingMonth, InvoiceStatus status);

    Optional<Invoice> findByApartmentIdAndBillingYearAndBillingMonth(Long apartmentId, Integer billingYear, Integer billingMonth);

    Optional<Invoice> findFirstByApartmentIdAndBillingYearAndBillingMonthAndStatusNotOrderByIdDesc(
            Long apartmentId, Integer billingYear, Integer billingMonth, InvoiceStatus status);

    boolean existsByInvoiceCode(String invoiceCode);

    @Query("SELECT DISTINCT i FROM Invoice i JOIN FETCH i.apartment a LEFT JOIN FETCH i.items it WHERE i.id = :id")
    Optional<Invoice> findByIdWithDetails(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Invoice i JOIN FETCH i.apartment a WHERE i.id = :id")
    Optional<Invoice> findByIdForUpdate(@Param("id") Long id);

    default Page<Invoice> searchInvoices(String keyword,
                                         Long apartmentId,
                                         Integer billingMonth,
                                         Integer billingYear,
                                         InvoiceStatus status,
                                         Pageable pageable) {
        boolean hasKeyword = keyword != null && !keyword.isBlank();
        String pattern = hasKeyword ? "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%" : "%";
        return searchInvoicesByPattern(hasKeyword, pattern, apartmentId, billingMonth, billingYear, status, pageable);
    }

    @Query(value = """
            SELECT i FROM Invoice i JOIN FETCH i.apartment a
            WHERE (:hasKeyword = false OR LOWER(i.invoiceCode) LIKE :pattern
                   OR LOWER(a.apartmentCode) LIKE :pattern)
              AND (:apartmentId IS NULL OR a.id = :apartmentId)
              AND (:billingMonth IS NULL OR i.billingMonth = :billingMonth)
              AND (:billingYear IS NULL OR i.billingYear = :billingYear)
              AND (:status IS NULL OR i.status = :status)
            """,
            countQuery = """
            SELECT COUNT(i) FROM Invoice i JOIN i.apartment a
            WHERE (:hasKeyword = false OR LOWER(i.invoiceCode) LIKE :pattern
                   OR LOWER(a.apartmentCode) LIKE :pattern)
              AND (:apartmentId IS NULL OR a.id = :apartmentId)
              AND (:billingMonth IS NULL OR i.billingMonth = :billingMonth)
              AND (:billingYear IS NULL OR i.billingYear = :billingYear)
              AND (:status IS NULL OR i.status = :status)
            """)
    Page<Invoice> searchInvoicesByPattern(@Param("hasKeyword") boolean hasKeyword,
                                          @Param("pattern") String pattern,
                                          @Param("apartmentId") Long apartmentId,
                                          @Param("billingMonth") Integer billingMonth,
                                          @Param("billingYear") Integer billingYear,
                                          @Param("status") InvoiceStatus status,
                                          Pageable pageable);

    @Query("SELECT COALESCE(SUM(i.totalAmount), 0) FROM Invoice i WHERE i.status <> 'CANCELLED'")
    BigDecimal sumTotalAmount();

    @Query("SELECT COALESCE(SUM(i.paidAmount), 0) FROM Invoice i WHERE i.status <> 'CANCELLED'")
    BigDecimal sumPaidAmount();

    @Query("SELECT COALESCE(SUM(i.remainingAmount), 0) FROM Invoice i WHERE i.status <> 'CANCELLED'")
    BigDecimal sumRemainingAmount();

    long countByStatus(InvoiceStatus status);

    @Query("SELECT i.billingYear, i.billingMonth, COALESCE(SUM(i.totalAmount), 0), COALESCE(SUM(i.paidAmount), 0) FROM Invoice i WHERE i.status <> 'CANCELLED' GROUP BY i.billingYear, i.billingMonth ORDER BY i.billingYear ASC, i.billingMonth ASC")
    List<Object[]> getMonthlyRevenueStats();

    @Query("SELECT COALESCE(SUM(i.remainingAmount), 0) FROM Invoice i WHERE i.apartment.id IN :apartmentIds AND i.status <> 'CANCELLED'")
    BigDecimal sumRemainingByApartmentIds(@Param("apartmentIds") List<Long> apartmentIds);

    @Query("SELECT COUNT(i) FROM Invoice i WHERE i.apartment.id IN :apartmentIds AND i.status <> 'PAID' AND i.status <> 'CANCELLED'")
    long countUnpaidByApartmentIds(@Param("apartmentIds") List<Long> apartmentIds);

    @Query("SELECT i FROM Invoice i JOIN FETCH i.apartment a WHERE a.id IN :apartmentIds ORDER BY i.billingYear DESC, i.billingMonth DESC")
    List<Invoice> findByApartmentIds(@Param("apartmentIds") List<Long> apartmentIds);

    @Query("""
            SELECT DISTINCT i FROM Invoice i
            JOIN FETCH i.apartment a
            LEFT JOIN FETCH i.items it
            WHERE (:year IS NULL OR i.billingYear = :year)
              AND (:month IS NULL OR i.billingMonth = :month)
            ORDER BY i.billingYear DESC, i.billingMonth DESC, i.invoiceCode ASC
            """)
    List<Invoice> findWithItemsByPeriod(@Param("year") Integer year, @Param("month") Integer month);

    @Query("""
            SELECT i FROM Invoice i
            JOIN FETCH i.apartment a
            WHERE i.dueDate < :today
              AND i.status IN :statuses
            """)
    List<Invoice> findOverdueCandidates(@Param("today") java.time.LocalDate today,
                                        @Param("statuses") List<InvoiceStatus> statuses);
}
