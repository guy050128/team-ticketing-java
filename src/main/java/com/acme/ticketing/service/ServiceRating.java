package com.acme.ticketing.service;

import com.acme.ticketing.auth.User;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "service_ratings", uniqueConstraints = @UniqueConstraint(name = "uk_service_rating_ticket", columnNames = "ticket_id"))
public class ServiceRating {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @OneToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "ticket_id", nullable = false) private ServiceTicket ticket;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "customer_id", nullable = false) private User customer;
    @Column(nullable = false) private int attitude;
    @Column(nullable = false) private int speed;
    @Column(nullable = false) private int result;
    @Column(length = 2000) private String comment;
    @Column(name = "created_at", insertable = false, updatable = false) private Instant createdAt;
    protected ServiceRating() {}
    public ServiceRating(ServiceTicket ticket, User customer, int attitude, int speed, int result, String comment) {
        this.ticket = ticket; this.customer = customer; this.attitude = attitude; this.speed = speed; this.result = result; this.comment = comment;
    }
}
