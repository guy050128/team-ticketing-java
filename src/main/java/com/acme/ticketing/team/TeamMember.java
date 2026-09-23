package com.acme.ticketing.team;
import com.acme.ticketing.auth.User;
import jakarta.persistence.*;
@Entity @Table(name="team_members")
public class TeamMember { @EmbeddedId private TeamMemberId id; @ManyToOne(fetch=FetchType.LAZY) @MapsId("teamId") @JoinColumn(name="team_id") private Team team; @ManyToOne(fetch=FetchType.LAZY) @MapsId("userId") @JoinColumn(name="user_id") private User user; @Column(nullable=false,length=24) private String role; protected TeamMember(){} public TeamMember(Team team,User user,String role){this.team=team;this.user=user;this.role=role;this.id=new TeamMemberId(team.getId(),user.getId());} public Team getTeam(){return team;} public User getUser(){return user;} public String getRole(){return role;} }
