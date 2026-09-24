package com.acme.ticketing.service;

import com.acme.ticketing.auth.User;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "service_notifications", indexes = @Index(name = "idx_service_notification_user_read", columnList = "user_id,read_at"))
public class ServiceNotification {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id", nullable = false) private User user;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "ticket_id") private ServiceTicket ticket;
    @Column(nullable = false, length = 120) private String title;
    @Column(nullable = false, length = 1000) private String body;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "read_at") private Instant readAt;

    protected ServiceNotification() {}
    public ServiceNotification(User user, ServiceTicket ticket, String title, String body) {
        this.user = user; this.ticket = ticket; this.title = title; this.body = body; this.createdAt = Instant.now();
    }
    public Long getId() { return id; }
    public User getUser() { return user; }
    public ServiceTicket getTicket() { return ticket; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getReadAt() { return readAt; }
    public void markRead() { if (readAt == null) readAt = Instant.now(); }
}
