package com.buildingcare.repository;

import com.buildingcare.entity.Payment;
import com.buildingcare.entity.enums.PaymentMethod;
import com.buildingcare.entity.enums.PaymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    boolean existsByTransactionReferenceIgnoreCase(String transactionReference);

    boolean existsByPaymentCode(String paymentCode);

    long countByStatus(PaymentStatus status);

    @Query("SELECT p FROM Payment p JOIN FETCH p.invoice i JOIN FETCH p.apartment a WHERE p.invoice.id = :invoiceId ORDER BY p.createdAt DESC")
    List<Payment> findByInvoiceIdOrderByCreatedAtDesc(@Param("invoiceId") Long invoiceId);

    @Query(value = """
            SELECT p FROM Payment p JOIN FETCH p.invoice i JOIN FETCH p.apartment a
            WHERE (:keyword IS NULL OR LOWER(p.paymentCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(i.invoiceCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(a.apartmentCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(p.transactionReference, '')) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:status IS NULL OR p.status = :status)
              AND (:method IS NULL OR p.paymentMethod = :method)
              AND (:apartmentId IS NULL OR a.id = :apartmentId)
            """,
            countQuery = """
            SELECT COUNT(p) FROM Payment p JOIN p.invoice i JOIN p.apartment a
            WHERE (:keyword IS NULL OR LOWER(p.paymentCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(i.invoiceCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(a.apartmentCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(p.transactionReference, '')) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:status IS NULL OR p.status = :status)
              AND (:method IS NULL OR p.paymentMethod = :method)
              AND (:apartmentId IS NULL OR a.id = :apartmentId)
            """)
    Page<Payment> searchPayments(@Param("keyword") String keyword,
                                 @Param("status") PaymentStatus status,
                                 @Param("method") PaymentMethod method,
                                 @Param("apartmentId") Long apartmentId,
                                 Pageable pageable);
}
