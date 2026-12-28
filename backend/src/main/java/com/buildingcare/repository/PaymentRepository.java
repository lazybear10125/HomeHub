package com.buildingcare.repository;

import com.buildingcare.entity.Payment;
import com.buildingcare.entity.enums.PaymentMethod;
import com.buildingcare.entity.enums.PaymentStatus;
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

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    boolean existsByTransactionReferenceIgnoreCase(String transactionReference);

    boolean existsByTransactionReferenceIgnoreCaseAndStatusNot(String transactionReference, com.buildingcare.entity.enums.PaymentStatus status);

    boolean existsByPaymentCode(String paymentCode);

    long countByStatus(PaymentStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Payment p JOIN FETCH p.invoice i JOIN FETCH p.apartment a WHERE p.id = :id")
    Optional<Payment> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.invoice.id = :invoiceId AND p.status = com.buildingcare.entity.enums.PaymentStatus.PENDING")
    BigDecimal sumPendingAmountByInvoiceId(@Param("invoiceId") Long invoiceId);

    @Query("SELECT p FROM Payment p JOIN FETCH p.invoice i JOIN FETCH p.apartment a WHERE p.invoice.id = :invoiceId ORDER BY p.createdAt DESC")
    List<Payment> findByInvoiceIdOrderByCreatedAtDesc(@Param("invoiceId") Long invoiceId);

    default Page<Payment> searchPayments(String keyword,
                                         PaymentStatus status,
                                         PaymentMethod method,
                                         Long apartmentId,
                                         Pageable pageable) {
        boolean hasKeyword = keyword != null && !keyword.isBlank();
        String pattern = hasKeyword ? "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%" : "%";
        return searchPaymentsByPattern(hasKeyword, pattern, status, method, apartmentId, pageable);
    }

    @Query(value = """
            SELECT p FROM Payment p JOIN FETCH p.invoice i JOIN FETCH p.apartment a
            WHERE (:hasKeyword = false OR LOWER(p.paymentCode) LIKE :pattern
                   OR LOWER(i.invoiceCode) LIKE :pattern
                   OR LOWER(a.apartmentCode) LIKE :pattern
                   OR LOWER(COALESCE(p.transactionReference, '')) LIKE :pattern)
              AND (:status IS NULL OR p.status = :status)
              AND (:method IS NULL OR p.paymentMethod = :method)
              AND (:apartmentId IS NULL OR a.id = :apartmentId)
            """,
            countQuery = """
            SELECT COUNT(p) FROM Payment p JOIN p.invoice i JOIN p.apartment a
            WHERE (:hasKeyword = false OR LOWER(p.paymentCode) LIKE :pattern
                   OR LOWER(i.invoiceCode) LIKE :pattern
                   OR LOWER(a.apartmentCode) LIKE :pattern
                   OR LOWER(COALESCE(p.transactionReference, '')) LIKE :pattern)
              AND (:status IS NULL OR p.status = :status)
              AND (:method IS NULL OR p.paymentMethod = :method)
              AND (:apartmentId IS NULL OR a.id = :apartmentId)
            """)
    Page<Payment> searchPaymentsByPattern(@Param("hasKeyword") boolean hasKeyword,
                                          @Param("pattern") String pattern,
                                          @Param("status") PaymentStatus status,
                                          @Param("method") PaymentMethod method,
                                          @Param("apartmentId") Long apartmentId,
                                          Pageable pageable);
}
