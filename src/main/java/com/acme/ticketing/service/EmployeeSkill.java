package com.acme.ticketing.service;

import jakarta.persistence.*;

@Entity
@Table(name = "employee_skills", uniqueConstraints = @UniqueConstraint(name = "uk_employee_category_skill", columnNames = {"employee_id", "category_id"}))
public class EmployeeSkill {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "employee_id", nullable = false) private EmployeeProfile employee;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "category_id", nullable = false) private ServiceCategory category;
    @Column(name = "skill_level", nullable = false) private int skillLevel;

    protected EmployeeSkill() {}
    public EmployeeSkill(EmployeeProfile employee, ServiceCategory category, int skillLevel) { this.employee = employee; this.category = category; this.skillLevel = skillLevel; }
    public Long getId() { return id; }
    public EmployeeProfile getEmployee() { return employee; }
    public ServiceCategory getCategory() { return category; }
    public int getSkillLevel() { return skillLevel; }
}
