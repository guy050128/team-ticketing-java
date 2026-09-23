package com.acme.ticketing.team;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
public interface TeamMemberRepository extends JpaRepository<TeamMember,TeamMemberId> { boolean existsByTeam_IdAndUser_Id(Long teamId,Long userId); Optional<TeamMember> findByTeam_IdAndUser_Id(Long teamId,Long userId); java.util.List<TeamMember> findByUser_Id(Long userId); java.util.List<TeamMember> findByTeam_IdOrderByUser_Id(Long teamId); }
