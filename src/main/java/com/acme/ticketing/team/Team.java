package com.acme.ticketing.team;
import com.acme.ticketing.auth.User;
import jakarta.persistence.*;
@Entity @Table(name="teams")
public class Team { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id; @Column(nullable=false,length=120) private String name; @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="created_by",nullable=false) private User creator; protected Team(){} public Team(String name,User creator){this.name=name;this.creator=creator;} public Long getId(){return id;} public String getName(){return name;} }
