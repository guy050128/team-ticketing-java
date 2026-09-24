package com.acme.ticketing.service;

import com.acme.ticketing.auth.User;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "ticket_assignments", indexes = @Index(name = "idx_assignment_ticket_time", columnList = "ticket_id,assigned_at"))
public class TicketAssignment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "ticket_id", nullable = false) private ServiceTicket ticket;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "support_profile_id", nullable = false) private EmployeeProfile support;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "worker_profile_id", nullable = false) private EmployeeProfile worker;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "assigned_by", nullable = false) private User assignedBy;
    @Column(name = "recommendation_score", nullable = false) private int recommendationScore;
    @Column(name = "workload_units", nullable = false) private int workloadUnits;
    @Column(length = 500) private String reason;
    @Column(name = "assigned_at", nullable = false, updatable = false) private Instant assignedAt;

    protected TicketAssignment() {}
    public TicketAssignment(ServiceTicket ticket, EmployeeProfile support, EmployeeProfile worker, User assignedBy,
                            int recommendationScore, int workloadUnits, String reason) {
        this.ticket = ticket; this.support = support; this.worker = worker; this.assignedBy = assignedBy;
        this.recommendationScore = recommendationScore; this.workloadUnits = workloadUnits; this.reason = reason;
        this.assignedAt = Instant.now();
    }
    public Long getId() { return id; }
    public ServiceTicket getTicket() { return ticket; }
    public EmployeeProfile getSupport() { return support; }
    public EmployeeProfile getWorker() { return worker; }
    public User getAssignedBy() { return assignedBy; }
    public int getRecommendationScore() { return recommendationScore; }
    public int getWorkloadUnits() { return workloadUnits; }
    public String getReason() { return reason; }
    public Instant getAssignedAt() { return assignedAt; }
}
