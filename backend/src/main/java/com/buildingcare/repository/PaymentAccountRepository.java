package com.buildingcare.repository;

import com.buildingcare.entity.PaymentAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentAccountRepository extends JpaRepository<PaymentAccount, Long> {
    Optional<PaymentAccount> findFirstByActiveTrueOrderByIdAsc();
    List<PaymentAccount> findAllByOrderByActiveDescIdAsc();
}
