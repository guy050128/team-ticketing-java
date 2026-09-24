package com.acme.ticketing.service;

import com.acme.ticketing.auth.User;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "service_external_deliveries", indexes = @Index(name = "idx_external_delivery_ticket", columnList = "ticket_id,created_at"))
public class ExternalDelivery {
    public enum Channel { EMAIL, SMS }
    public enum DeliveryStatus { NOT_CONFIGURED }
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id", nullable = false) private User user;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "ticket_id") private ServiceTicket ticket;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 12) private Channel channel;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 24) private DeliveryStatus status = DeliveryStatus.NOT_CONFIGURED;
    @Column(nullable = false, length = 1000) private String message;
    @Column(name = "created_at", insertable = false, updatable = false) private Instant createdAt;
    protected ExternalDelivery() {}
    public ExternalDelivery(User user, ServiceTicket ticket, Channel channel, String message) {
        this.user = user; this.ticket = ticket; this.channel = channel; this.message = message;
    }
    public Long getId() { return id; }
    public User getUser() { return user; }
    public ServiceTicket getTicket() { return ticket; }
    public Channel getChannel() { return channel; }
    public DeliveryStatus getStatus() { return status; }
    public String getMessage() { return message; }
    public Instant getCreatedAt() { return createdAt; }
}
