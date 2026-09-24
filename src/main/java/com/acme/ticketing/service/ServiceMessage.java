package com.acme.ticketing.service;

import com.acme.ticketing.auth.User;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "service_messages", indexes = @Index(name = "idx_service_message_ticket_time", columnList = "ticket_id,created_at"))
public class ServiceMessage {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "ticket_id", nullable = false) private ServiceTicket ticket;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "sender_id", nullable = false) private User sender;
    @Column(nullable = false, length = 4000) private String content;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    protected ServiceMessage() {}
    public ServiceMessage(ServiceTicket ticket, User sender, String content) {
        this.ticket = ticket; this.sender = sender; this.content = content; this.createdAt = Instant.now();
    }
    public Long getId() { return id; }
    public ServiceTicket getTicket() { return ticket; }
    public User getSender() { return sender; }
    public String getContent() { return content; }
    public Instant getCreatedAt() { return createdAt; }
}
