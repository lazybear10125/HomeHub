package com.buildingcare.repository;

import com.buildingcare.entity.ContractHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ContractHistoryRepository extends JpaRepository<ContractHistory, Long> {
    @Query("SELECT h FROM ContractHistory h LEFT JOIN FETCH h.actor a WHERE h.contract.id = :contractId ORDER BY h.createdAt DESC, h.id DESC")
    List<ContractHistory> findByContractIdWithActorOrderByCreatedAtDesc(@Param("contractId") Long contractId);
}
