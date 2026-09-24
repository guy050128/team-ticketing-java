package com.acme.ticketing.service;

import com.acme.ticketing.auth.User;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "service_reply_templates", indexes = @Index(name = "idx_reply_template_active_name", columnList = "active,name"))
public class ServiceReplyTemplate {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, length = 100) private String name;
    @Column(nullable = false, length = 4000) private String content;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "category_id") private ServiceCategory category;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "created_by", nullable = false) private User createdBy;
    @Column(nullable = false) private boolean active = true;
    @Column(name = "created_at", insertable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", insertable = false, updatable = false) private Instant updatedAt;
    protected ServiceReplyTemplate() {}
    public ServiceReplyTemplate(String name, String content, ServiceCategory category, User createdBy) {
        this.name = name; this.content = content; this.category = category; this.createdBy = createdBy;
    }
    public Long getId() { return id; }
    public String getName() { return name; }
    public String getContent() { return content; }
    public ServiceCategory getCategory() { return category; }
    public User getCreatedBy() { return createdBy; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public void update(String name, String content, ServiceCategory category, boolean active) {
        this.name = name; this.content = content; this.category = category; this.active = active;
    }
    public void deactivate() { this.active = false; }
}
