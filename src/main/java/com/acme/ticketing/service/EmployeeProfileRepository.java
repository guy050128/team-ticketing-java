package com.acme.ticketing.service;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmployeeProfileRepository extends JpaRepository<EmployeeProfile, Long> {
    Optional<EmployeeProfile> findByUser_Id(Long userId);
    List<EmployeeProfile> findByTypeAndWorkStatus(EmployeeType type, WorkStatus workStatus);
    List<EmployeeProfile> findByType(EmployeeType type);
}
