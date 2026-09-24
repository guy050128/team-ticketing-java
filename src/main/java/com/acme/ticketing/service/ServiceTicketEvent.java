package com.acme.ticketing.service;

import com.acme.ticketing.auth.User;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "service_ticket_events", indexes = @Index(name = "idx_service_event_time", columnList = "ticket_id,created_at"))
public class ServiceTicketEvent {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "ticket_id", nullable = false) private ServiceTicket ticket;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "actor_id", nullable = false) private User actor;
    @Column(name = "event_type", nullable = false, length = 40) private String type;
    @Column(name = "old_value", length = 300) private String oldValue;
    @Column(name = "new_value", length = 1000) private String newValue;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    protected ServiceTicketEvent() {}
    public ServiceTicketEvent(ServiceTicket ticket, User actor, String type, String oldValue, String newValue) {
        this.ticket = ticket; this.actor = actor; this.type = type; this.oldValue = oldValue; this.newValue = newValue; this.createdAt = Instant.now();
    }
    public Long getId() { return id; }
    public ServiceTicket getTicket() { return ticket; }
    public User getActor() { return actor; }
    public String getType() { return type; }
    public String getOldValue() { return oldValue; }
    public String getNewValue() { return newValue; }
    public Instant getCreatedAt() { return createdAt; }
}
