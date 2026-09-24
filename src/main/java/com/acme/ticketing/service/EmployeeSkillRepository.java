package com.acme.ticketing.service;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmployeeSkillRepository extends JpaRepository<EmployeeSkill, Long> {
    List<EmployeeSkill> findByEmployee_Id(Long employeeId);
    Optional<EmployeeSkill> findByEmployee_IdAndCategory_Id(Long employeeId, Long categoryId);
    void deleteByEmployee_Id(Long employeeId);
}
