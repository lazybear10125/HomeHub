package com.buildingcare.repository;

import com.buildingcare.entity.TechnicianTeam;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TechnicianTeamRepository extends JpaRepository<TechnicianTeam, Long> {
    Optional<TechnicianTeam> findByCode(String code);
    List<TechnicianTeam> findByActiveTrueOrderByNameAsc();
}
