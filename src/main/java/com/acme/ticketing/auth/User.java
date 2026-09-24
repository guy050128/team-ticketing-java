package com.acme.ticketing.auth;

import jakarta.persistence.*;
import java.time.Instant;

@Entity @Table(name="users")
public class User {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false,unique=true,length=190) private String email;
    @Column(name="password_hash",nullable=false,length=100) private String passwordHash;
    @Column(name="display_name",nullable=false,length=80) private String displayName;
    @Enumerated(EnumType.STRING) @Column(name="account_role",nullable=false,length=24) private AccountRole role = AccountRole.CUSTOMER;
    @Column(length=32) private String phone;
    @Column(name="created_at",insertable=false,updatable=false) private Instant createdAt;
    protected User() {}
    public User(String email,String passwordHash,String displayName){this.email=email;this.passwordHash=passwordHash;this.displayName=displayName;}
    public User(String email,String passwordHash,String displayName,AccountRole role,String phone){this(email,passwordHash,displayName);this.role=role;this.phone=phone;}
    public Long getId(){return id;} public String getEmail(){return email;} public String getPasswordHash(){return passwordHash;} public String getDisplayName(){return displayName;} public AccountRole getRole(){return role;} public String getPhone(){return phone;}
    public void setRole(AccountRole role){this.role=role;} public void setPhone(String phone){this.phone=phone;}
}
