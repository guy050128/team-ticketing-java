package com.acme.ticketing.team;
import java.io.Serializable;
import jakarta.persistence.*;
@Embeddable public class TeamMemberId implements Serializable { @Column(name="team_id") private Long teamId; @Column(name="user_id") private Long userId; protected TeamMemberId(){} public TeamMemberId(Long teamId,Long userId){this.teamId=teamId;this.userId=userId;} @Override public boolean equals(Object o){return o instanceof TeamMemberId x && java.util.Objects.equals(teamId,x.teamId)&&java.util.Objects.equals(userId,x.userId);} @Override public int hashCode(){return java.util.Objects.hash(teamId,userId);} }
