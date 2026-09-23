package com.acme.ticketing.project;
import java.util.*; import org.springframework.data.jpa.repository.JpaRepository;
public interface ProjectRepository extends JpaRepository<Project,Long> { List<Project> findByTeam_IdOrderByIdDesc(Long teamId); Optional<Project> findByIdAndTeam_Id(Long id,Long teamId); }
