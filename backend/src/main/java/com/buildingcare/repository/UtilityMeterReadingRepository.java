package com.buildingcare.repository;

import com.buildingcare.entity.UtilityMeterReading;
import com.buildingcare.entity.enums.UtilityReadingStatus;
import com.buildingcare.entity.enums.UtilityType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UtilityMeterReadingRepository extends JpaRepository<UtilityMeterReading, Long> {

    List<UtilityMeterReading> findByBilledInvoiceId(Long billedInvoiceId);

    @Query("""
            SELECT r FROM UtilityMeterReading r
            JOIN FETCH r.apartment a
            LEFT JOIN FETCH a.building b
            LEFT JOIN FETCH r.period p
            LEFT JOIN FETCH r.recordedBy u
            LEFT JOIN FETCH r.confirmedBy cu
            LEFT JOIN FETCH r.assignedTechnician tu
            WHERE r.billingYear = :year
              AND r.billingMonth = :month
              AND (:utilityType IS NULL OR r.utilityType = :utilityType)
            ORDER BY a.apartmentCode ASC
            """)
    List<UtilityMeterReading> findByPeriodWithApartment(
            @Param("year") int year,
            @Param("month") int month,
            @Param("utilityType") UtilityType utilityType);

    Optional<UtilityMeterReading> findByApartmentIdAndUtilityTypeAndBillingYearAndBillingMonth(
            Long apartmentId, UtilityType utilityType, int billingYear, int billingMonth);

    @Query("""
            SELECT r FROM UtilityMeterReading r
            JOIN FETCH r.apartment a
            LEFT JOIN FETCH a.building b
            LEFT JOIN FETCH r.period p
            LEFT JOIN FETCH r.recordedBy u
            LEFT JOIN FETCH r.confirmedBy cu
            LEFT JOIN FETCH r.assignedTechnician tu
            WHERE r.id = :id
            """)
    Optional<UtilityMeterReading> findByIdWithDetails(@Param("id") Long id);

    @Query("""
            SELECT r FROM UtilityMeterReading r
            WHERE r.apartment.id = :apartmentId
              AND r.utilityType = :utilityType
              AND r.currentIndex IS NOT NULL
              AND (r.billingYear < :year OR (r.billingYear = :year AND r.billingMonth < :month))
            ORDER BY r.billingYear DESC, r.billingMonth DESC
            """)
    List<UtilityMeterReading> findRecordedBefore(
            @Param("apartmentId") Long apartmentId,
            @Param("utilityType") UtilityType utilityType,
            @Param("year") int year,
            @Param("month") int month);

    Optional<UtilityMeterReading> findTopByApartmentIdAndUtilityTypeAndCurrentIndexIsNotNullOrderByBillingYearDescBillingMonthDesc(
            Long apartmentId, UtilityType utilityType);

    @Query("""
            SELECT r FROM UtilityMeterReading r
            JOIN FETCH r.apartment a
            LEFT JOIN FETCH a.building b
            WHERE a.id IN :apartmentIds
              AND r.currentIndex IS NOT NULL
            ORDER BY r.billingYear DESC, r.billingMonth DESC, a.apartmentCode ASC
            """)
    List<UtilityMeterReading> findByApartmentIdsOrderByPeriodDesc(@Param("apartmentIds") List<Long> apartmentIds);

    @Query("""
            SELECT r FROM UtilityMeterReading r
            JOIN FETCH r.apartment a
            LEFT JOIN FETCH a.building b
            LEFT JOIN FETCH r.period p
            LEFT JOIN FETCH r.recordedBy u
            LEFT JOIN FETCH r.confirmedBy cu
            LEFT JOIN FETCH r.assignedTechnician tu
            WHERE (p.assignedUser.id = :techId OR r.assignedTechnician.id = :techId)
              AND (:year IS NULL OR r.billingYear = :year)
              AND (:month IS NULL OR r.billingMonth = :month)
              AND (:utilityType IS NULL OR r.utilityType = :utilityType)
            ORDER BY r.billingYear DESC, r.billingMonth DESC, a.apartmentCode ASC
            """)
    List<UtilityMeterReading> findTechnicianTasks(
            @Param("techId") Long techId,
            @Param("year") Integer year,
            @Param("month") Integer month,
            @Param("utilityType") UtilityType utilityType);

    @Query("""
            SELECT r FROM UtilityMeterReading r
            JOIN FETCH r.apartment a
            LEFT JOIN FETCH a.building b
            WHERE r.billingYear = :year
              AND r.billingMonth = :month
              AND r.utilityType = :utilityType
              AND r.status IN :statuses
              AND r.billedInvoiceId IS NULL
              AND r.currentIndex IS NOT NULL
            ORDER BY a.apartmentCode ASC
            """)
    List<UtilityMeterReading> findBillableReadings(
            @Param("year") int year,
            @Param("month") int month,
            @Param("utilityType") UtilityType utilityType,
            @Param("statuses") Collection<UtilityReadingStatus> statuses);

    @Query("""
            SELECT r FROM UtilityMeterReading r
            JOIN FETCH r.apartment a
            WHERE (:utilityType IS NULL OR r.utilityType = :utilityType)
              AND r.currentIndex IS NOT NULL
              AND (r.billingYear > :fromYear OR (r.billingYear = :fromYear AND r.billingMonth >= :fromMonth))
            ORDER BY r.billingYear ASC, r.billingMonth ASC, a.apartmentCode ASC
            """)
    List<UtilityMeterReading> findSincePeriod(
            @Param("utilityType") UtilityType utilityType,
            @Param("fromYear") int fromYear,
            @Param("fromMonth") int fromMonth);

    @Query("""
            SELECT r FROM UtilityMeterReading r
            JOIN FETCH r.apartment a
            ORDER BY r.billingYear DESC, r.billingMonth DESC, a.apartmentCode ASC, r.utilityType ASC
            """)
    List<UtilityMeterReading> findAllWithApartmentOrderByPeriod();
}
