package com.acme.ticketing.service;

import com.acme.ticketing.auth.User;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "employee_profiles")
public class EmployeeProfile {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @OneToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id", nullable = false, unique = true) private User user;
    @Column(name = "employee_no", unique = true, length = 24) private String employeeNo;
    @Enumerated(EnumType.STRING) @Column(name = "employee_type", nullable = false, length = 16) private EmployeeType type;
    @Enumerated(EnumType.STRING) @Column(name = "work_status", nullable = false, length = 16) private WorkStatus workStatus = WorkStatus.ON_DUTY;
    @Column(name = "created_at", insertable = false, updatable = false) private Instant createdAt;

    protected EmployeeProfile() {}
    public EmployeeProfile(User user, EmployeeType type) { this.user = user; this.type = type; }
    public Long getId() { return id; }
    public User getUser() { return user; }
    public String getEmployeeNo() { return employeeNo; }
    public EmployeeType getType() { return type; }
    public WorkStatus getWorkStatus() { return workStatus; }
    public void setEmployeeNo(String employeeNo) { this.employeeNo = employeeNo; }
    public void setWorkStatus(WorkStatus workStatus) { this.workStatus = workStatus; }
}
