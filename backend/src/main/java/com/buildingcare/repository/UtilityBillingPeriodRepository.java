package com.buildingcare.repository;

import com.buildingcare.entity.UtilityBillingPeriod;
import com.buildingcare.entity.enums.UtilityPeriodStatus;
import com.buildingcare.entity.enums.UtilityType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UtilityBillingPeriodRepository extends JpaRepository<UtilityBillingPeriod, Long> {

    @Query("""
            SELECT p FROM UtilityBillingPeriod p
            LEFT JOIN FETCH p.assignedUser
            LEFT JOIN FETCH p.createdBy
            WHERE p.utilityType = :utilityType
              AND p.billingYear = :year
              AND p.billingMonth = :month
            """)
    Optional<UtilityBillingPeriod> findByUtilityTypeAndBillingYearAndBillingMonth(
            @Param("utilityType") UtilityType utilityType,
            @Param("year") Integer year,
            @Param("month") Integer month);

    @Query("""
            SELECT p FROM UtilityBillingPeriod p
            LEFT JOIN FETCH p.assignedUser
            ORDER BY p.billingYear DESC, p.billingMonth DESC, p.utilityType ASC
            """)
    List<UtilityBillingPeriod> findAllWithAssigneeOrderByPeriodDesc();

    @Query("""
            SELECT p FROM UtilityBillingPeriod p
            LEFT JOIN FETCH p.assignedUser u
            WHERE u.id = :userId
              AND p.status IN :statuses
            ORDER BY p.billingYear DESC, p.billingMonth DESC
            """)
    List<UtilityBillingPeriod> findAssignedToUser(
            @Param("userId") Long userId,
            @Param("statuses") List<UtilityPeriodStatus> statuses);

    List<UtilityBillingPeriod> findByStatus(UtilityPeriodStatus status);
}
