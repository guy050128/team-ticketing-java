package com.acme.ticketing.service;

import jakarta.persistence.*;

@Entity
@Table(name = "service_categories")
public class ServiceCategory {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, unique = true, length = 40) private String code;
    @Column(nullable = false, length = 80) private String name;
    @Column(nullable = false) private boolean active = true;

    protected ServiceCategory() {}
    public ServiceCategory(String code, String name) { this.code = code; this.name = name; }
    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public boolean isActive() { return active; }
}
