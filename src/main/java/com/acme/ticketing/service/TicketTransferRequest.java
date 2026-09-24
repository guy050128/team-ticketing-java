package com.acme.ticketing.service;

import com.acme.ticketing.auth.User;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "ticket_transfer_requests", indexes = @Index(name = "idx_transfer_status_created", columnList = "status,created_at"))
public class TicketTransferRequest {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "ticket_id", nullable = false) private ServiceTicket ticket;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "requester_profile_id", nullable = false) private EmployeeProfile requester;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 16) private TransferStatus status = TransferStatus.REQUESTED;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "reviewer_id") private User reviewer;
    @Column(nullable = false, length = 1000) private String reason;
    @Column(name = "review_note", length = 1000) private String reviewNote;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "reviewed_at") private Instant reviewedAt;

    protected TicketTransferRequest() {}
    public TicketTransferRequest(ServiceTicket ticket, EmployeeProfile requester, String reason) {
        this.ticket = ticket; this.requester = requester; this.reason = reason; this.createdAt = Instant.now();
    }
    public Long getId() { return id; }
    public ServiceTicket getTicket() { return ticket; }
    public EmployeeProfile getRequester() { return requester; }
    public TransferStatus getStatus() { return status; }
    public User getReviewer() { return reviewer; }
    public String getReason() { return reason; }
    public String getReviewNote() { return reviewNote; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getReviewedAt() { return reviewedAt; }
    public void review(User reviewer, TransferStatus status, String note) {
        this.reviewer = reviewer; this.status = status; this.reviewNote = note; this.reviewedAt = Instant.now();
    }
}
