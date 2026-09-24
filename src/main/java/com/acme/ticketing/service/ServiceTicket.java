package com.acme.ticketing.service;

import com.acme.ticketing.auth.User;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "service_tickets", indexes = {
        @Index(name = "idx_service_customer_created", columnList = "customer_id,created_at"),
        @Index(name = "idx_service_worker_status", columnList = "worker_profile_id,status")
})
public class ServiceTicket {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "ticket_number", nullable = false, unique = true, length = 24) private String ticketNumber;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "customer_id", nullable = false) private User customer;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "category_id", nullable = false) private ServiceCategory category;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "support_profile_id") private EmployeeProfile support;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "worker_profile_id") private EmployeeProfile worker;
    @Column(nullable = false, length = 200) private String title;
    @Column(columnDefinition = "text") private String description;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 16) private TicketDifficulty difficulty;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 16) private TicketUrgency urgency;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 32) private ServiceTicketStatus status;
    @Column(columnDefinition = "text") private String resolution;
    @Column(name = "work_started_at") private Instant workStartedAt;
    @Column(name = "resolution_submitted_at") private Instant resolutionSubmittedAt;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private Long version;

    protected ServiceTicket() {}
    public ServiceTicket(String ticketNumber, User customer, ServiceCategory category, String title,
                         String description, TicketDifficulty difficulty, TicketUrgency urgency) {
        this.ticketNumber = ticketNumber; this.customer = customer; this.category = category;
        this.title = title; this.description = description; this.difficulty = difficulty;
        this.urgency = urgency; this.status = ServiceTicketStatus.NEW;
        this.createdAt = Instant.now(); this.updatedAt = this.createdAt;
    }
    public Long getId() { return id; }
    public String getTicketNumber() { return ticketNumber; }
    public User getCustomer() { return customer; }
    public ServiceCategory getCategory() { return category; }
    public EmployeeProfile getSupport() { return support; }
    public EmployeeProfile getWorker() { return worker; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public TicketDifficulty getDifficulty() { return difficulty; }
    public TicketUrgency getUrgency() { return urgency; }
    public ServiceTicketStatus getStatus() { return status; }
    public String getResolution() { return resolution; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getWorkStartedAt() { return workStartedAt; }
    public Instant getResolutionSubmittedAt() { return resolutionSubmittedAt; }
    public Long getVersion() { return version; }
    public void accept(EmployeeProfile support) { this.support = support; this.status = ServiceTicketStatus.ACCEPTED; touch(); }
    public void assign(EmployeeProfile support, EmployeeProfile worker) { this.support = support; this.worker = worker; this.status = ServiceTicketStatus.ASSIGNED; touch(); }
    public void startWork() { this.status = ServiceTicketStatus.IN_PROGRESS; this.workStartedAt = Instant.now(); touch(); }
    public void submitResolution(String resolution) { this.resolution = resolution; this.resolutionSubmittedAt = Instant.now(); this.status = ServiceTicketStatus.WAITING_ACCEPTANCE; touch(); }
    public void setStatus(ServiceTicketStatus status) { this.status = status; touch(); }
    public void setResolution(String resolution) { this.resolution = resolution; touch(); }
    private void touch() { this.updatedAt = Instant.now(); }
}
